package httpapi

import (
	"bytes"
	"context"
	"io"
	"narto.studio/backend/internal/archive"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"
)

type archiveRecord struct{ asset archive.Asset }

func (r *archiveRecord) Lookup(context.Context, string, bool) (archive.Asset, error) {
	return r.asset, nil
}
func (r *archiveRecord) Request(context.Context, string) (archive.Asset, error) { return r.asset, nil }
func (r *archiveRecord) Claim(context.Context) (archive.Asset, error) {
	return r.asset, archive.ErrMissing
}
func (r *archiveRecord) Finish(context.Context, archive.Asset) error      { return nil }
func (r *archiveRecord) Fail(context.Context, string) error               { return nil }
func (r *archiveRecord) Expired(context.Context) ([]archive.Asset, error) { return nil, nil }
func (r *archiveRecord) Expire(context.Context, string) error             { return nil }

type mediaReader struct{ *bytes.Reader }

func (mediaReader) Close() error { return nil }

type archiveObjects struct {
	body  []byte
	opens int
}

func (o *archiveObjects) Put(context.Context, string, io.Reader, int64, string) error { return nil }
func (o *archiveObjects) Delete(context.Context, string) error                        { return nil }
func (o *archiveObjects) Open(context.Context, string) (archive.Reader, error) {
	o.opens++
	return mediaReader{bytes.NewReader(o.body)}, nil
}
func TestArchiveStreamReusesServerObjectsWithoutSourceAccess(t *testing.T) {
	expires := time.Now().Add(time.Hour)
	record := &archiveRecord{archive.Asset{UID: "00000000-0000-4000-8000-000000000001", Episode: "episode:one:1", State: "ready", Main: "video.mp4", ExpiresAt: &expires,
		Parts: []archive.Part{{Name: "video.mp4", MIME: "video/mp4", Size: 10}}}}
	objects := &archiveObjects{body: []byte("0123456789")}
	api := &API{Archive: &archive.Service{Store: record, Objects: objects}}
	// Playback is intentionally absent: a ready shared file must never resolve the source.
	for range 2 {
		response := httptest.NewRecorder()
		api.Handler().ServeHTTP(response, httptest.NewRequest("GET", "/api/episodes/episode:one:1/stream", nil))
		if response.Code != 200 || !strings.Contains(response.Body.String(), "/api/media/") {
			t.Fatal("cached stream bypassed archive")
		}
	}
	path := "/api/media/" + record.asset.UID + "/video.mp4"
	request := httptest.NewRequest("GET", path, nil)
	request.Header.Set("Range", "bytes=2-5")
	response := httptest.NewRecorder()
	api.Handler().ServeHTTP(response, request)
	if response.Code != 206 || response.Body.String() != "2345" || response.Header().Get("Content-Range") != "bytes 2-5/10" {
		t.Fatalf("range failed: %d %s", response.Code, response.Body.String())
	}
	request = httptest.NewRequest("HEAD", path, nil)
	response = httptest.NewRecorder()
	api.Handler().ServeHTTP(response, request)
	if response.Code != 200 || response.Body.Len() != 0 || response.Header().Get("Content-Length") != "10" {
		t.Fatal("HEAD missing media metadata")
	}
	before := objects.opens
	for _, tail := range []string{"unknown.mp4", ".."} {
		response = httptest.NewRecorder()
		api.Handler().ServeHTTP(response, httptest.NewRequest("GET", "/api/media/"+record.asset.UID+"/"+tail, nil))
		if response.Code == 200 || objects.opens != before {
			t.Fatal("inventoried object restriction missing")
		}
	}
	past := time.Now().Add(-time.Second)
	record.asset.ExpiresAt = &past
	response = httptest.NewRecorder()
	api.Handler().ServeHTTP(response, httptest.NewRequest("GET", path, nil))
	if response.Code != http.StatusNotFound || objects.opens != before {
		t.Fatal("expired object served")
	}
}
