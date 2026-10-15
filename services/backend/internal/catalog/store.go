package catalog

import (
	"context"
	_ "embed"
	"errors"
	"fmt"
	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
)

//go:embed schema.sql
var schema string

//go:embed search.sql
var searchSchema string

type Store struct {
	Pool       *pgxpool.Pool
	connection database
}

func Open(ctx context.Context, dsn string) (*Store, error) {
	config, err := pgxpool.ParseConfig(dsn)
	if err != nil {
		return nil, errors.New("invalid DATABASE_URL")
	}
	config.MaxConns = 10
	pool, err := pgxpool.NewWithConfig(ctx, config)
	if err != nil {
		return nil, errors.New("cannot open PostgreSQL")
	}
	if err = pool.Ping(ctx); err != nil {
		pool.Close()
		return nil, errors.New("PostgreSQL unavailable; check DATABASE_URL")
	}
	store := &Store{Pool: pool}
	if err = store.Migrate(ctx); err != nil {
		pool.Close()
		return nil, err
	}
	return store, nil
}

func (s *Store) Migrate(ctx context.Context) error {
	tx, err := s.db().Begin(ctx)
	if err != nil {
		return err
	}
	defer tx.Rollback(ctx) //nolint:errcheck
	if _, err = tx.Exec(ctx, "SELECT pg_advisory_xact_lock(782301)"); err != nil {
		return err
	}
	var initialized bool
	if err = tx.QueryRow(ctx, "SELECT to_regclass('schema_migrations') IS NOT NULL").Scan(&initialized); err != nil {
		return err
	}
	if initialized {
		var current bool
		if err = tx.QueryRow(ctx, "SELECT EXISTS(SELECT 1 FROM schema_migrations WHERE sid='schema:v7-metadata-cache')").Scan(&current); err != nil {
			return err
		}
		if current {
			return tx.Commit(ctx)
		}
	}
	if _, err = tx.Exec(ctx, schema); err != nil {
		return fmt.Errorf("catalog migration: %w", err)
	}
	if _, err = tx.Exec(ctx, searchSchema); err != nil {
		return fmt.Errorf("search migration: %w", err)
	}
	return tx.Commit(ctx)
}

func (s *Store) ResolveSeries(ctx context.Context, key string) (int64, error) {
	return resolve(ctx, s.db(), "series", key)
}
func (s *Store) ResolveEpisode(ctx context.Context, key string) (int64, error) {
	return resolve(ctx, s.db(), "episodes", key)
}
func resolve(ctx context.Context, db database, kind, key string) (int64, error) {
	rows, err := db.Query(ctx, "SELECT id FROM "+kind+" WHERE sid=$1 OR uid::text=$1", key)
	if err != nil {
		return 0, err
	}
	defer rows.Close()
	var id int64
	count := 0
	for rows.Next() {
		if err = rows.Scan(&id); err != nil {
			return 0, err
		}
		count++
	}
	if err = rows.Err(); err != nil {
		return 0, err
	}
	if count != 1 {
		return 0, pgx.ErrNoRows
	}
	return id, nil
}
