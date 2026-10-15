package httpapi

import (
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"net/url"
	"strings"
	"time"
)

func security(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("X-Content-Type-Options", "nosniff")
		w.Header().Set("Referrer-Policy", "no-referrer")
		w.Header().Set("Cache-Control", "no-store")
		if r.Method != "GET" && r.Method != "HEAD" {
			origin := r.Header.Get("Origin")
			if origin != "" {
				u, err := url.Parse(origin)
				if err != nil || u.Host != r.Host {
					write(w, 403, map[string]string{"error": "Origem não permitida"})
					return
				}
			}
			if r.Header.Get("Sec-Fetch-Site") == "cross-site" || !strings.HasPrefix(r.Header.Get("Content-Type"), "application/json") {
				write(w, 403, map[string]string{"error": "Pedido não permitido"})
				return
			}
		}
		next.ServeHTTP(w, r)
	})
}

func decode(w http.ResponseWriter, r *http.Request, v any) error {
	r.Body = http.MaxBytesReader(w, r.Body, 4096)
	d := json.NewDecoder(r.Body)
	d.DisallowUnknownFields()
	if err := d.Decode(v); err != nil {
		return err
	}
	if err := d.Decode(new(any)); err != io.EOF {
		return errors.New("unexpected trailing JSON")
	}
	return nil
}

func (a *API) profile(w http.ResponseWriter, r *http.Request) (int64, error) {
	token := ""
	if cookie, err := r.Cookie("narto_device"); err == nil && len(cookie.Value) == 64 && strings.Trim(cookie.Value, "0123456789abcdef") == "" {
		token = cookie.Value
	}
	if token == "" {
		var err error
		token, err = a.LibraryToken()
		if err != nil {
			return 0, err
		}
	}
	id, err := a.Library.Profile(r.Context(), token)
	if err != nil {
		return 0, err
	}
	http.SetCookie(w, &http.Cookie{Name: "narto_device", Value: token, Path: "/", HttpOnly: true, Secure: a.SecureCookies, SameSite: http.SameSiteLaxMode, MaxAge: 90 * 86400, Expires: time.Now().Add(90 * 24 * time.Hour)})
	return id, nil
}
