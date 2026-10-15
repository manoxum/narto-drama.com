package httpapi

import (
	"context"
	"encoding/json"
	"errors"
	"io"
	"narto.studio/backend/internal/exchange"
	"narto.studio/backend/internal/pairing"
	"net/http"
	"strings"
	"time"
)

func (a *API) exchangeHistory(w http.ResponseWriter, r *http.Request) {
	ctx, cancel := context.WithTimeout(r.Context(), 20*time.Second)
	defer cancel()
	token := strings.TrimPrefix(r.Header.Get("Authorization"), "Bearer ")
	profile, err := a.Pairing.Authenticate(ctx, token)
	if errors.Is(err, pairing.ErrDenied) {
		write(w, 401, map[string]string{"error": "Dispositivo não autorizado; confirme o código na web"})
		return
	}
	if err != nil {
		failure(w, err)
		return
	}
	r.Body = http.MaxBytesReader(w, r.Body, 1024*1024)
	decoder := json.NewDecoder(r.Body)
	decoder.DisallowUnknownFields()
	var input exchange.Snapshot
	if decoder.Decode(&input) != nil || decoder.Decode(new(any)) != io.EOF || !exchange.Valid(input) {
		write(w, 400, map[string]string{"error": "Histórico inválido ou demasiado grande"})
		return
	}
	output, err := a.Exchange.Merge(ctx, profile, input)
	if errors.Is(err, exchange.ErrInvalid) {
		write(w, 422, map[string]string{"error": "Limite de histórico excedido"})
		return
	}
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, output)
}
