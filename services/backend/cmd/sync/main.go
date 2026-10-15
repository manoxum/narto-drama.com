package main

import (
	"log/slog"
	"narto.studio/backend/internal/app"
	"os"
)

func main() {
	if err := app.SyncOnce(); err != nil {
		slog.Error("sync incomplete", "reason", "source/database unavailable; cached data retained")
		os.Exit(1)
	}
}
