package httpapi

import (
	"errors"
	"narto.studio/backend/internal/archive"
	"net/http"
	"time"
)

func (a *API) registerArchive(mux *http.ServeMux) {
	mux.HandleFunc("POST /api/episodes/{key}/download", a.download)
	mux.HandleFunc("GET /api/episodes/{key}/download", a.downloadStatus)
	mux.HandleFunc("GET /api/media/{uid}/{part}", a.media)
	mux.HandleFunc("HEAD /api/media/{uid}/{part}", a.media)
}
func (a *API) download(w http.ResponseWriter, r *http.Request) {
	if a.Archive == nil {
		write(w, 503, map[string]string{"error": "Armazenamento de vídeos indisponível"})
		return
	}
	var body struct{}
	if decode(w, r, &body) != nil {
		write(w, 400, map[string]string{"error": "Pedido inválido"})
		return
	}
	asset, err := a.Archive.Request(r.Context(), r.PathValue("key"))
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 202, asset)
}
func (a *API) downloadStatus(w http.ResponseWriter, r *http.Request) {
	if a.Archive == nil {
		write(w, 503, map[string]string{"error": "Armazenamento de vídeos indisponível"})
		return
	}
	asset, err := a.Archive.Status(r.Context(), r.PathValue("key"))
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, asset)
}
func (a *API) media(w http.ResponseWriter, r *http.Request) {
	if a.Archive == nil || r.Header.Get("Sec-Fetch-Site") == "cross-site" {
		http.NotFound(w, r)
		return
	}
	asset, part, reader, err := a.Archive.Open(r.Context(), r.PathValue("uid"), r.PathValue("part"))
	if err != nil {
		if errors.Is(err, archive.ErrMissing) {
			http.NotFound(w, r)
		} else {
			failure(w, err)
		}
		return
	}
	defer reader.Close()
	_ = http.NewResponseController(w).SetWriteDeadline(time.Now().Add(5 * time.Minute))
	w.Header().Set("Content-Type", part.MIME)
	w.Header().Set("Cache-Control", "private, max-age=3600")
	w.Header().Set("Cross-Origin-Resource-Policy", "same-origin")
	w.Header().Set("ETag", `"`+asset.UID+"-"+part.Name+"-"+asset.ExpiresAt.UTC().Format("20060102150405")+`"`)
	http.ServeContent(w, r, part.Name, time.Time{}, reader)
}
