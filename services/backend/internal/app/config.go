package app

import (
	"context"
	"errors"
	"narto.studio/backend/internal/catalog"
	"narto.studio/backend/internal/source"
	"os"
	"strconv"
	"strings"
	"time"
)

type Runtime struct {
	Store *catalog.Store
	Sync  *source.Syncer
}

func Env(key, fallback string) string {
	if v := os.Getenv(key); v != "" {
		return v
	}
	return fallback
}
func Duration(key string, fallback time.Duration) (time.Duration, error) {
	v := os.Getenv(key)
	if v == "" {
		return fallback, nil
	}
	d, err := time.ParseDuration(v)
	if err != nil || d < time.Minute {
		return 0, errors.New(key + " must be a duration >= 1m")
	}
	return d, nil
}
func boundedInt(key string, fallback, max int) (int, error) {
	v := os.Getenv(key)
	if v == "" {
		return fallback, nil
	}
	n, err := strconv.Atoi(v)
	if err != nil || n < 1 || n > max {
		return 0, errors.New(key + " outside allowed range")
	}
	return n, nil
}
func Open(ctx context.Context) (*Runtime, error) {
	dsn := os.Getenv("DATABASE_URL")
	if dsn == "" {
		return nil, errors.New("DATABASE_URL is required")
	}
	pages, err := boundedInt("SYNC_MAX_PAGES", 10, 100)
	if err != nil {
		return nil, err
	}
	titles, err := boundedInt("SYNC_MAX_TITLES", 100, 2000)
	if err != nil {
		return nil, err
	}
	ttl, err := Duration("CATALOG_TTL", 6*time.Hour)
	if err != nil {
		return nil, err
	}
	client := source.New()
	if v := os.Getenv("MEDIA_HOSTS"); v != "" {
		client.MediaHosts = strings.Split(v, ",")
	}
	store, err := catalog.Open(ctx, dsn)
	if err != nil {
		return nil, err
	}
	return &Runtime{Store: store, Sync: &source.Syncer{Store: store, Client: client, MaxPages: pages, MaxTitles: titles, TTL: ttl}}, nil
}
