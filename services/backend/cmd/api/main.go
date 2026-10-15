package main

import (
	"log/slog"
	"narto.studio/backend/internal/app"
	"os"
)

func main() {
	if err := app.Serve(); err != nil {
		slog.Error("API stopped", "error", err)
		os.Exit(1)
	}
}
