package app

import (
	"context"
	"errors"
	"narto.studio/backend/internal/archive"
	"narto.studio/backend/internal/archivepg"
	"narto.studio/backend/internal/mediafetch"
	"narto.studio/backend/internal/playback"
	"narto.studio/backend/internal/silo"
)

func openArchive(ctx context.Context, runtime *Runtime, resolver *playback.Service) (*archive.Service, error) {
	endpoint := Env("SILO_ENDPOINT", "")
	if endpoint == "" {
		return nil, nil
	}
	objects, err := silo.Open(ctx, endpoint, Env("SILO_ROOT_USER", ""), Env("SILO_ROOT_PASSWORD", ""), Env("SILO_BUCKET", "narto-media"), Env("SILO_TLS", "false") == "true")
	if err != nil {
		return nil, errors.New("media object storage unavailable")
	}
	store := &archivepg.Store{Pool: runtime.Store.Pool}
	if err = store.Migrate(ctx); err != nil {
		return nil, err
	}
	return &archive.Service{Store: store, Objects: objects, Resolver: resolver, Fetch: mediafetch.New(runtime.Sync.Client.MediaHosts)}, nil
}
