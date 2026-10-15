package httpapi

import (
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
)

func TestMutationOriginAndJSON(t *testing.T) {
	h := security(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) { w.WriteHeader(204) }))
	for _, v := range []struct {
		origin, kind string
		status       int
	}{{"https://evil.test", "application/json", 403}, {"", "text/plain", 403}, {"http://app.test", "application/json", 204}} {
		r := httptest.NewRequest("PUT", "http://app.test/api/library/a", strings.NewReader(`{}`))
		r.Header.Set("Origin", v.origin)
		r.Header.Set("Content-Type", v.kind)
		w := httptest.NewRecorder()
		h.ServeHTTP(w, r)
		if w.Code != v.status {
			t.Fatalf("got %d expected %d", w.Code, v.status)
		}
	}
}
func TestDecoderRejectsExtraFieldsAndTrailingValues(t *testing.T) {
	for _, v := range []string{`{"other":1}`, `{"ok":true} {}`, strings.Repeat("x", 5000)} {
		r := httptest.NewRequest("PUT", "/", strings.NewReader(v))
		var body struct {
			OK bool `json:"ok"`
		}
		if decode(httptest.NewRecorder(), r, &body) == nil {
			t.Fatal("invalid body accepted")
		}
	}
}

func TestAdvancedFiltersRejectInvalidValuesBeforeCatalogWork(t *testing.T) {
	api := (&API{}).Handler()
	for _, query := range []string{"sort=title%3BDROP", "year=NaN", "year=1800", "audio=maybe", "status=maybe", "page=100001", "genre="} {
		r := httptest.NewRequest("GET", "/api/catalog?"+query, nil)
		w := httptest.NewRecorder()
		api.ServeHTTP(w, r)
		if w.Code != 400 {
			t.Fatalf("%s: %d", query, w.Code)
		}
	}
}
