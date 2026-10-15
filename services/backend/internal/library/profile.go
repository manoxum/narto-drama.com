package library

import (
	"context"
	"crypto/rand"
	"encoding/hex"
	"narto.studio/backend/internal/catalog"
)

type Store struct{ Catalog *catalog.Store }

func Token() (string, error) {
	b := make([]byte, 32)
	_, err := rand.Read(b)
	return hex.EncodeToString(b), err
}

func (s *Store) Profile(ctx context.Context, token string) (int64, error) {
	var id int64
	err := s.Catalog.Pool.QueryRow(ctx, `INSERT INTO profiles(sid) VALUES($1) ON CONFLICT(sid) DO UPDATE SET expires_at=GREATEST(profiles.expires_at,now()+interval '90 days') RETURNING id`, token).Scan(&id)
	return id, err
}

func (s *Store) Cleanup(ctx context.Context) error {
	_, err := s.Catalog.Pool.Exec(ctx, `DELETE FROM profiles WHERE expires_at<now()`)
	return err
}
