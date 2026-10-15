package httpapi

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"net/http/httptest"
	"os"
	"strings"
	"testing"
	"time"

	"narto.studio/backend/internal/catalog"
	"narto.studio/backend/internal/playback"
	"narto.studio/backend/internal/source"
)

type detailTransport struct{ calls int }

func (d *detailTransport) RoundTrip(*http.Request) (*http.Response, error) {
	d.calls++
	body := `<script>const episodeItemsRaw = [{"route_episode_number":1,"is_playable":true,"play_url":"https://stream.narto-drama.com/public.m3u8","direct_play_is_hls":true}];</script>`
	return &http.Response{StatusCode: 200, Body: io.NopCloser(strings.NewReader(body)), Header: make(http.Header)}, nil
}

func TestPostgreSQLDetailRefreshesOldRejectedPolicyOnce(t *testing.T) {
	dsn := os.Getenv("TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("TEST_DATABASE_URL required")
	}
	ctx := context.Background()
	store, err := catalog.Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer store.Pool.Close()
	slug := fmt.Sprintf("detail-policy-%d", time.Now().UnixNano())
	series := catalog.Series{SID: "series:" + slug, Slug: slug, Title: "Reported title", Tags: []string{}}
	if err = store.Discover(ctx, []catalog.Series{series}); err != nil {
		t.Fatal(err)
	}
	defer store.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", slug)
	id, err := store.ResolveSeries(ctx, series.SID)
	if err != nil {
		t.Fatal(err)
	}
	episode := catalog.Episode{SID: "episode:" + slug + ":1", Number: 1, Playable: false}
	if err = store.SaveDetail(ctx, id, catalog.Detail{Series: series, Episodes: []catalog.Episode{episode}, MediaPolicy: "previous-hosts"}); err != nil {
		t.Fatal(err)
	}
	before, err := store.Detail(ctx, series.SID)
	if err != nil {
		t.Fatal(err)
	}
	if before.MediaPolicy != "previous-hosts" {
		t.Fatal("detail omitted its stored media policy")
	}
	transport := &detailTransport{}
	client := source.New()
	client.Interval, client.HTTP.Transport = 0, transport
	syncer := &source.Syncer{Store: store, Client: client}
	api := &API{Catalog: store, Sync: syncer, Playback: &playback.Service{TTL: 20 * time.Minute}}
	for range 2 {
		request := httptest.NewRequest("GET", "/api/series/"+series.SID, nil)
		response := httptest.NewRecorder()
		api.Handler().ServeHTTP(response, request)
		var detail catalog.Detail
		if response.Code != 200 || json.Unmarshal(response.Body.Bytes(), &detail) != nil || len(detail.Episodes) != 1 || !detail.Episodes[0].Playable {
			t.Fatal("opening cached detail kept the old unavailable state", response.Code)
		}
		if detail.Episodes[0].UID != before.Episodes[0].UID {
			t.Fatal("policy refresh replaced episode identity")
		}
	}
	if transport.calls != 1 {
		t.Fatal("updated detail was refreshed repeatedly", transport.calls)
	}
}
