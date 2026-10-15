package app

import (
	"context"
	"errors"
	"log/slog"
	"narto.studio/backend/internal/exchange"
	"narto.studio/backend/internal/httpapi"
	"narto.studio/backend/internal/library"
	"narto.studio/backend/internal/pairing"
	"narto.studio/backend/internal/playback"
	"narto.studio/backend/internal/search"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"
)

func Serve() error {
	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()
	interval, err := Duration("SYNC_INTERVAL", 30*time.Minute)
	if err != nil {
		return err
	}
	mediaTTL, err := Duration("MEDIA_TTL", 20*time.Minute)
	if err != nil {
		return err
	}
	startup, cancel := context.WithTimeout(ctx, 20*time.Second)
	runtime, err := Open(startup)
	cancel()
	if err != nil {
		return err
	}
	defer runtime.Store.Pool.Close()
	devices := &pairing.Store{Pool: runtime.Store.Pool}
	if err = devices.Migrate(ctx); err != nil {
		return err
	}
	lib := &library.Store{Catalog: runtime.Store}
	api := &httpapi.API{Pairing: devices, Exchange: &exchange.Store{Pool: runtime.Store.Pool}, PublicOrigin: Env("PUBLIC_ORIGIN", "https://narto.local.com"), PublicAddress: Env("PUBLIC_LAN_ADDRESS", ""), Search: &search.Service{Catalog: runtime.Store, Source: runtime.Sync.Client, TTL: 15 * time.Minute}, Catalog: runtime.Store, Library: lib, Sync: runtime.Sync,
		Playback: &playback.Service{Store: runtime.Store, Sync: runtime.Sync, TTL: mediaTTL}, SecureCookies: Env("SECURE_COOKIES", "false") == "true"}
	api.Archive, err = openArchive(ctx, runtime, api.Playback)
	if err != nil {
		return err
	}
	archiveDone := make(chan struct{})
	go func() {
		defer close(archiveDone)
		if api.Archive != nil {
			api.Archive.Run(ctx)
		}
	}()
	retentionDone := make(chan struct{})
	go func() { defer close(retentionDone); retain(ctx, runtime, lib) }()
	workerDone := make(chan struct{})
	go func() {
		defer close(workerDone)
		if Env("SYNC_ENABLED", "true") == "true" {
			runtime.Sync.Schedule(ctx, interval)
		}
	}()
	server := &http.Server{Addr: Env("HTTP_ADDR", "127.0.0.1:8080"), Handler: api.Handler(), ReadHeaderTimeout: 5 * time.Second, ReadTimeout: 10 * time.Second, WriteTimeout: 50 * time.Second, IdleTimeout: 60 * time.Second}
	result := make(chan error, 1)
	go func() { slog.Info("Narto Studio API ready", "address", server.Addr); result <- server.ListenAndServe() }()
	select {
	case <-ctx.Done():
	case err = <-result:
		stop()
	}
	shutdown, closeCtx := context.WithTimeout(context.Background(), 10*time.Second)
	defer closeCtx()
	_ = server.Shutdown(shutdown)
	<-workerDone
	<-retentionDone
	<-archiveDone
	if errors.Is(err, http.ErrServerClosed) {
		return nil
	}
	return err
}

func SyncOnce() error {
	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()
	ctx, cancel := context.WithTimeout(ctx, 45*time.Minute)
	defer cancel()
	runtime, err := Open(ctx)
	if err != nil {
		return err
	}
	defer runtime.Store.Pool.Close()
	if err = runtime.Sync.Run(ctx); err != nil {
		return err
	}
	slog.Info("source sync completed")
	return nil
}
