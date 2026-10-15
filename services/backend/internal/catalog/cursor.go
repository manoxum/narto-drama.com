package catalog

import (
	"context"
	"errors"
	"github.com/jackc/pgx/v5"
)

func (s *Store) Cursor(ctx context.Context, fallback string) (string, error) {
	var next string
	err := s.db().QueryRow(ctx, "SELECT next_url FROM source_cursors WHERE sid='narto:pt-PT'").Scan(&next)
	if errors.Is(err, pgx.ErrNoRows) {
		return fallback, nil
	}
	return next, err
}
func (s *Store) SaveCursor(ctx context.Context, next string) error {
	_, err := s.db().Exec(ctx, `INSERT INTO source_cursors(sid,next_url) VALUES('narto:pt-PT',$1) ON CONFLICT(sid) DO UPDATE SET next_url=excluded.next_url`, next)
	return err
}
