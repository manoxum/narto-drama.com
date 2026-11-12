package httpapi

import (
	"context"
	"encoding/json"
	"errors"
	"github.com/jackc/pgx/v5"
	"narto.studio/backend/internal/archive"
	"narto.studio/backend/internal/catalog"
	"narto.studio/backend/internal/exchange"
	"narto.studio/backend/internal/library"
	"narto.studio/backend/internal/pairing"
	"narto.studio/backend/internal/playback"
	"narto.studio/backend/internal/search"
	"narto.studio/backend/internal/source"
	"net/http"
	"strconv"
	"time"
)

type API struct {
	Archive       *archive.Service
	Pairing       *pairing.Store
	Exchange      *exchange.Store
	PublicOrigin  string
	PublicAddress string
	Search        *search.Service
	Catalog       *catalog.Store
	Library       *library.Store
	Playback      *playback.Service
	Sync          *source.Syncer
	SecureCookies bool
}

func (a *API) Handler() http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /api/health", a.health)
	mux.HandleFunc("GET /api/catalog", a.catalog)
	mux.HandleFunc("GET /api/tags", a.tags)
	mux.HandleFunc("GET /api/facets", a.facets)
	mux.HandleFunc("GET /api/series/{key}", a.detail)
	mux.HandleFunc("GET /api/sync/status", a.status)
	mux.HandleFunc("GET /api/episodes/{key}/stream", a.stream)
	mux.HandleFunc("GET /api/episodes/{key}/subtitles", a.subtitles)
	mux.HandleFunc("GET /api/library", a.personal)
	mux.HandleFunc("PUT /api/library/{key}", a.follow)
	mux.HandleFunc("PUT /api/progress/{key}", a.progress)
	a.registerPairing(mux)
	a.registerArchive(mux)
	return security(mux)
}

func write(w http.ResponseWriter, status int, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}

func failure(w http.ResponseWriter, err error) {
	if errors.Is(err, pgx.ErrNoRows) {
		write(w, 404, map[string]string{"error": "Registro não encontrado"})
		return
	}
	write(w, 503, map[string]string{"error": "Serviço temporariamente indisponível"})
}

func (a *API) health(w http.ResponseWriter, r *http.Request) {
	ctx, cancel := context.WithTimeout(r.Context(), 2*time.Second)
	defer cancel()
	if err := a.Catalog.Pool.Ping(ctx); err != nil {
		failure(w, err)
		return
	}
	write(w, 200, map[string]string{"status": "ok"})
}

func (a *API) catalog(w http.ResponseWriter, r *http.Request) {
	q := r.URL.Query()
	page, _ := strconv.Atoi(q.Get("page"))
	size, _ := strconv.Atoi(q.Get("size"))
	year, yearErr := strconv.Atoi(q.Get("year"))
	if q.Get("year") == "" {
		yearErr = nil
	}
	f := catalog.Filter{Query: q.Get("q"), Tag: q.Get("tag"), Genres: q["genre"], Audio: q.Get("audio"), Year: year, Status: q.Get("status"), Sort: q.Get("sort"), Page: page, Size: size}
	if yearErr != nil || f.Validate() != nil {
		write(w, 400, map[string]string{"error": "Filtro inválido"})
		return
	}
	ctx, cancel := context.WithTimeout(r.Context(), 15*time.Second)
	defer cancel()
	v, err := a.Search.List(ctx, f)
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, v)
}

func (a *API) tags(w http.ResponseWriter, r *http.Request) {
	v, err := a.Catalog.Tags(r.Context())
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, v)
}

func (a *API) detail(w http.ResponseWriter, r *http.Request) {
	ctx, cancel := context.WithTimeout(r.Context(), 40*time.Second)
	defer cancel()
	key := r.PathValue("key")
	v, err := a.Catalog.Detail(ctx, key)
	if err == nil && (len(v.Episodes) == 0 || v.RefreshedAt == nil || v.MetadataVersion < 1 || v.MediaPolicy != source.MediaPolicy(a.Sync.Client.MediaHosts)) {
		if refreshErr := a.Sync.Refresh(ctx, key, a.Playback.TTL); refreshErr == nil {
			v, err = a.Catalog.Detail(ctx, key)
		}
	}
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, v)
}

func (a *API) status(w http.ResponseWriter, r *http.Request) {
	v, err := a.Sync.Status(r.Context())
	if errors.Is(err, pgx.ErrNoRows) {
		write(w, 200, source.Status{State: "waiting", Message: "A primeira sincronização está a iniciar"})
		return
	}
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, v)
}

func (a *API) stream(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Cache-Control", "no-store")
	ctx, cancel := context.WithTimeout(r.Context(), 40*time.Second)
	defer cancel()
	if a.Archive != nil {
		if cached, err := a.Archive.Cached(ctx, r.PathValue("key")); err == nil {
			write(w, 200, cached.Stream())
			return
		}
	}
	v, err := a.Playback.Resolve(ctx, r.PathValue("key"), r.URL.Query().Get("refresh") == "1")
	if err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			failure(w, err)
			return
		}
		write(w, 502, map[string]string{"error": err.Error()})
		return
	}
	if a.Archive != nil {
		_, _ = a.Archive.Request(ctx, r.PathValue("key"))
	}
	write(w, 200, v)
}

func (a *API) facets(w http.ResponseWriter, r *http.Request) {
	v, err := a.Catalog.Facets(r.Context())
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, v)
}
