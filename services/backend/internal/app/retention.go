package app

import (
	"context"
	"narto.studio/backend/internal/library"
	"time"
)

func retain(ctx context.Context, runtime *Runtime, lib *library.Store) {
	for {
		runCtx, cancel := context.WithTimeout(ctx, 10*time.Second)
		_ = lib.Cleanup(runCtx)
		_, _ = runtime.Store.Pool.Exec(runCtx, `DELETE FROM pairing_tickets WHERE expires_at<now(); DELETE FROM paired_devices WHERE expires_at<now() OR revoked_at<now()-interval '7 days'; DELETE FROM sync_runs WHERE started_at<now()-interval '15 days'; DELETE FROM search_queries WHERE checked_at<now()-interval '15 days'`)
		cancel()
		timer := time.NewTimer(time.Hour)
		select {
		case <-ctx.Done():
			timer.Stop()
			return
		case <-timer.C:
		}
	}
}
