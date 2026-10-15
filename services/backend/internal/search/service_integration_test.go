package search

import (
	"context"
	"errors"
	"fmt"
	"narto.studio/backend/internal/catalog"
	"os"
	"sync"
	"sync/atomic"
	"testing"
	"time"
)

type fakeSource struct {
	items []catalog.Series
	calls atomic.Int32
	err   error
}

func (s *fakeSource) Search(context.Context, string) ([]catalog.Series, error) {
	s.calls.Add(1)
	return s.items, s.err
}

func TestPostgreSQLSearchDiscoversMissingTitlesAndCachesAcrossRequests(t *testing.T) {
	dsn := os.Getenv("TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("TEST_DATABASE_URL required")
	}
	ctx := context.Background()
	db, err := catalog.Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Pool.Close()
	slug := fmt.Sprintf("discovery-%d", time.Now().UnixNano())
	query := "rejeitando as cindo destinadas " + slug
	target := catalog.Series{SID: "series:" + slug, Slug: slug, Title: "Rejeitando as Cinco Destinadas", Synopsis: "Rael encontra seu destino", Tags: []string{slug}, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug}
	source := &fakeSource{items: []catalog.Series{target}}
	service := &Service{Catalog: db, Source: source, TTL: 15 * time.Minute}
	defer db.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", slug)
	defer db.Pool.Exec(ctx, "DELETE FROM search_queries WHERE query=normalize_search($1)", query)
	var wg sync.WaitGroup
	for i := 0; i < 6; i++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			page, err := service.List(ctx, catalog.Filter{Query: query, Tag: slug})
			if err != nil || len(page.Items) != 1 {
				t.Errorf("missing source result: %+v %v", page, err)
			}
		}()
	}
	wg.Wait()
	if source.calls.Load() != 1 {
		t.Fatalf("source queried %d times; wanted one", source.calls.Load())
	}
	other := &Service{Catalog: db, Source: &fakeSource{err: errors.New("offline")}, TTL: 15 * time.Minute}
	page, err := other.List(ctx, catalog.Filter{Query: query, Tag: slug})
	if err != nil || len(page.Items) != 1 || page.SourceSearch != "cached" || page.Items[0].MatchScore == nil {
		t.Fatal("durable search cache/relevance failed", err)
	}
}
func TestPostgreSQLSearchFailureKeepsCachedCatalog(t *testing.T) {
	dsn := os.Getenv("TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("TEST_DATABASE_URL required")
	}
	ctx := context.Background()
	db, err := catalog.Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Pool.Close()
	key := fmt.Sprintf("offline-%d", time.Now().UnixNano())
	item := catalog.Series{SID: "series:" + key, Slug: key, Title: key, Tags: []string{}, SourceURL: "https://edge.narto-drama.com/detail/watch/" + key}
	if err = db.Discover(ctx, []catalog.Series{item}); err != nil {
		t.Fatal(err)
	}
	defer db.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", key)
	defer db.Pool.Exec(ctx, "DELETE FROM search_queries WHERE query=normalize_search($1)", key)
	service := &Service{Catalog: db, Source: &fakeSource{err: errors.New("offline")}, TTL: 15 * time.Minute}
	page, err := service.List(ctx, catalog.Filter{Query: key})
	if err != nil || page.Total != 1 || page.SourceSearch != "unavailable" {
		t.Fatal("source failure erased cached matches", err)
	}
}
