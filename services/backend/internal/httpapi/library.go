package httpapi

import (
	"narto.studio/backend/internal/library"
	"net/http"
)

func (a *API) LibraryToken() (string, error) { return library.Token() }

func (a *API) personal(w http.ResponseWriter, r *http.Request) {
	query := r.URL.Query().Get("q")
	if len(query) > 200 {
		write(w, 400, map[string]string{"error": "Pesquisa inválida"})
		return
	}
	id, err := a.profile(w, r)
	if err != nil {
		failure(w, err)
		return
	}
	items, err := a.Library.Query(r.Context(), id, query)
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, items)
}

func (a *API) follow(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Followed *bool `json:"followed"`
	}
	if decode(w, r, &body) != nil || body.Followed == nil {
		write(w, 400, map[string]string{"error": "Informe followed como booleano"})
		return
	}
	id, err := a.profile(w, r)
	if err != nil {
		failure(w, err)
		return
	}
	if err = a.Library.Follow(r.Context(), id, r.PathValue("key"), *body.Followed); err != nil {
		failure(w, err)
		return
	}
	write(w, 200, map[string]bool{"followed": *body.Followed})
}

func (a *API) progress(w http.ResponseWriter, r *http.Request) {
	var body library.Progress
	if decode(w, r, &body) != nil || !library.ValidProgress(body) {
		write(w, 400, map[string]string{"error": "Progresso inválido"})
		return
	}
	id, err := a.profile(w, r)
	if err != nil {
		failure(w, err)
		return
	}
	if err = a.Library.SaveProgress(r.Context(), id, r.PathValue("key"), body); err != nil {
		failure(w, err)
		return
	}
	write(w, 200, map[string]bool{"saved": true})
}
