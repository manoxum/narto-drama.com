package search

import (
	"context"
	"narto.studio/backend/internal/catalog"
	"time"
	"unicode/utf8"
)

type Discoverer interface {
	Search(context.Context, string) ([]catalog.Series, error)
}
type Service struct {
	Catalog *catalog.Store
	Source  Discoverer
	TTL     time.Duration
}

func (s *Service) List(ctx context.Context, f catalog.Filter) (catalog.Page, error) {
	query, err := s.Catalog.NormalizeQuery(ctx, f.Query)
	if err != nil {
		return catalog.Page{}, err
	}
	state := "local"
	if utf8.RuneCountInString(query) >= 3 && f.Page <= 1 {
		state = s.discover(ctx, query)
	}
	page, err := s.Catalog.List(ctx, f)
	if query != "" {
		page.SourceSearch = state
	}
	return page, err
}

func (s *Service) discover(ctx context.Context, query string) string {
	lookup, cancel := context.WithTimeout(ctx, 10*time.Second)
	defer cancel()
	conn, err := s.Catalog.Pool.Acquire(lookup)
	if err != nil {
		return "unavailable"
	}
	defer conn.Release()
	if _, err = conn.Exec(lookup, "SELECT pg_advisory_lock(hashtextextended('narto-search:'||$1,0))", query); err != nil {
		return "unavailable"
	}
	defer conn.Exec(context.Background(), "SELECT pg_advisory_unlock(hashtextextended('narto-search:'||$1,0))", query) //nolint:errcheck
	store := s.Catalog.OnConnection(conn)
	state, fresh, err := store.SearchCached(lookup, query)
	if err != nil {
		return "unavailable"
	}
	if fresh {
		if state == "success" {
			return "cached"
		}
		return state
	}
	items, sourceErr := s.Source.Search(lookup, query)
	if len(items) > 0 {
		if err := store.Discover(lookup, items); err != nil {
			sourceErr = err
			items = nil
		}
	}
	state = "success"
	ttl := s.TTL
	if sourceErr != nil {
		state, ttl = "unavailable", 2*time.Minute
		if len(items) > 0 {
			state = "partial"
		}
	}
	saveCtx, saveCancel := context.WithTimeout(context.Background(), 2*time.Second)
	defer saveCancel()
	if store.SaveSearchCache(saveCtx, query, state, ttl) != nil {
		return "unavailable"
	}
	if state == "success" {
		return "updated"
	}
	return state
}
