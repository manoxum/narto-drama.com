package catalog

import (
	"context"
	"crypto/sha256"
	"errors"
	"fmt"
	"github.com/jackc/pgx/v5"
	"time"
)

func (s *Store) SearchCached(ctx context.Context, query string) (string, bool, error) {
	var state string
	var fresh bool
	err := s.db().QueryRow(ctx, "SELECT state,retry_at>now() FROM search_queries WHERE query=$1", query).Scan(&state, &fresh)
	if errors.Is(err, pgx.ErrNoRows) {
		return "", false, nil
	}
	return state, fresh, err
}
func (s *Store) SaveSearchCache(ctx context.Context, query, state string, ttl time.Duration) error {
	sid := fmt.Sprintf("search:%x", sha256.Sum256([]byte(query)))
	_, err := s.db().Exec(ctx, `INSERT INTO search_queries(sid,query,state,retry_at) VALUES($1,$2,$3,$4)
 ON CONFLICT(query) DO UPDATE SET state=excluded.state,checked_at=now(),retry_at=excluded.retry_at`, sid, query, state, time.Now().Add(ttl))
	return err
}
