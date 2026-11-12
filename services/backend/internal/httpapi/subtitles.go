package httpapi

import (
	"context"
	"net/http"
	"time"
)

// A caption lookup enriches old cached video without changing its media resource.
func (a *API) subtitles(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Cache-Control", "no-store")
	ctx, cancel := context.WithTimeout(r.Context(), 12*time.Second)
	defer cancel()
	stream, err := a.Playback.Resolve(ctx, r.PathValue("key"), false)
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, map[string]string{"subtitle": stream.Subtitle})
}
