package httpapi

import (
	"errors"
	"narto.studio/backend/internal/pairing"
	"net/http"
)

func (a *API) registerPairing(mux *http.ServeMux) {
	mux.HandleFunc("POST /api/pairing", a.createPairing)
	mux.HandleFunc("POST /api/pairing/claim", a.claimPairing)
	mux.HandleFunc("GET /api/pairing/devices", a.pairedDevices)
	mux.HandleFunc("POST /api/pairing/{key}/approve", a.approvePairing)
	mux.HandleFunc("DELETE /api/pairing/{key}", a.revokePairing)
	mux.HandleFunc("POST /api/devices/sync", a.exchangeHistory)
}
func (a *API) createPairing(w http.ResponseWriter, r *http.Request) {
	profile, err := a.profile(w, r)
	if err != nil {
		failure(w, err)
		return
	}
	ticket, err := a.Pairing.Create(r.Context(), profile)
	if errors.Is(err, pairing.ErrDenied) {
		write(w, 429, map[string]string{"error": "Revoga um dispositivo antes de emparelhar outro (máximo 10)"})
		return
	}
	if err != nil {
		failure(w, err)
		return
	}
	qr, err := pairing.QR(a.PublicOrigin, ticket.Token, a.PublicAddress)
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 201, map[string]any{"sid": ticket.SID, "qr": qr, "expires_at": ticket.ExpiresAt})
}
func (a *API) claimPairing(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Ticket string `json:"ticket"`
		Name   string `json:"name"`
	}
	if decode(w, r, &body) != nil {
		write(w, 400, map[string]string{"error": "Pedido inválido"})
		return
	}
	v, err := a.Pairing.Claim(r.Context(), body.Ticket, body.Name)
	if errors.Is(err, pairing.ErrDenied) {
		write(w, 401, map[string]string{"error": "QR inválido, utilizado ou expirado"})
		return
	}
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 201, v)
}
func (a *API) pairedDevices(w http.ResponseWriter, r *http.Request) {
	profile, err := a.profile(w, r)
	if err != nil {
		failure(w, err)
		return
	}
	v, err := a.Pairing.Devices(r.Context(), profile)
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, v)
}
func (a *API) approvePairing(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Code string `json:"code"`
	}
	if decode(w, r, &body) != nil {
		write(w, 400, map[string]string{"error": "Código inválido"})
		return
	}
	profile, err := a.profile(w, r)
	if err != nil {
		failure(w, err)
		return
	}
	err = a.Pairing.Approve(r.Context(), profile, r.PathValue("key"), body.Code)
	if errors.Is(err, pairing.ErrDenied) {
		write(w, 409, map[string]string{"error": "Emparelhamento expirado ou código inválido"})
		return
	}
	if err != nil {
		failure(w, err)
		return
	}
	write(w, 200, map[string]bool{"approved": true})
}
func (a *API) revokePairing(w http.ResponseWriter, r *http.Request) {
	profile, err := a.profile(w, r)
	if err != nil {
		failure(w, err)
		return
	}
	if err = a.Pairing.Revoke(r.Context(), profile, r.PathValue("key")); err != nil {
		failure(w, err)
		return
	}
	write(w, 200, map[string]bool{"revoked": true})
}
