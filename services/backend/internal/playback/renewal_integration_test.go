package playback

import (
	"context"
	"fmt"
	"io"
	"narto.studio/backend/internal/catalog"
	"narto.studio/backend/internal/source"
	"net/http"
	"os"
	"slices"
	"strings"
	"sync/atomic"
	"testing"
	"time"
)

type renewalTransport struct {
	calls atomic.Int32
	host  string
	fail  bool
}

func (r *renewalTransport) RoundTrip(req *http.Request) (*http.Response, error) {
	r.calls.Add(1)
	if r.fail {
		return nil, io.EOF
	}
	if !strings.HasSuffix(req.URL.Path, "/1/refresh-source") || req.Header.Get("Accept") != "application/json" || req.Header.Get("X-Requested-With") != "XMLHttpRequest" {
		return nil, fmt.Errorf("unexpected renewal contract")
	}
	if r.host == "hls-variants" {
		body, err := os.ReadFile("../source/testdata/patrimonio-renewal.json")
		if err != nil {
			return nil, err
		}
		return &http.Response{StatusCode: 200, Body: io.NopCloser(strings.NewReader(string(body))), Header: make(http.Header)}, nil
	}
	return &http.Response{StatusCode: 200, Body: io.NopCloser(strings.NewReader(fmt.Sprintf(`{"ok":true,"episode_number":1,"direct_play_url":"https://%s/hd/video.mp4","direct_play_is_hls":false,"direct_subtitle_url":"/e/s/public-portuguese"}`, r.host))), Header: make(http.Header)}, nil
}
func TestPostgreSQLEpisodeRenewalCachesAndPreservesIdentity(t *testing.T) {
	for _, host := range []string{"moviebox-edge.narto-drama.com", "melolo2.narto-drama.com", "hls-variants"} {
		t.Run(host, func(t *testing.T) { testRenewalCache(t, host) })
	}
}
func testRenewalCache(t *testing.T, host string) {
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
	slug := fmt.Sprintf("renew-%d", time.Now().UnixNano())
	series := catalog.Series{SID: "series:" + slug, Slug: slug, Title: "Renew", Tags: []string{}, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug}
	if err = store.Discover(ctx, []catalog.Series{series}); err != nil {
		t.Fatal(err)
	}
	defer store.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", slug)
	id, err := store.ResolveSeries(ctx, series.SID)
	if err != nil {
		t.Fatal(err)
	}
	ep := catalog.Episode{SID: "episode:" + slug + ":1", Number: 1, Title: "One", SourceURL: series.SourceURL + "/1", Playable: true, MediaURL: "https://stream-e1.narto-drama.com/e/p/stale"}
	if err = store.SaveDetail(ctx, id, catalog.Detail{Series: series, Episodes: []catalog.Episode{ep}}); err != nil {
		t.Fatal(err)
	}
	before, err := store.Detail(ctx, series.SID)
	if err != nil {
		t.Fatal(err)
	}
	// A previous deployment has just cached this host as unavailable. A fresh
	// timestamp must not hide newly reviewed media or replace the episode UID.
	oldHosts := slices.DeleteFunc(source.New().MediaHosts, func(v string) bool { return v == host || v == "narto-drama.com" })
	if _, err = store.Pool.Exec(ctx, "UPDATE episodes SET playable=false,stream_refreshed_at=now(),stream_policy=$2 WHERE sid=$1", ep.SID, source.MediaPolicy(oldHosts)); err != nil {
		t.Fatal(err)
	}
	transport := &renewalTransport{host: host}
	client := source.New()
	client.Interval = 0
	client.HTTP.Transport = transport
	svc := &Service{Store: store, Sync: &source.Syncer{Store: store, Client: client}, TTL: 20 * time.Minute}
	wantURL, wantHLS, wantSubtitle := "https://"+host+"/hd/video.mp4", false, "https://edge.narto-drama.com/e/s/public-portuguese"
	if host == "hls-variants" {
		wantURL, wantHLS, wantSubtitle = "https://stream.narto-drama.com/e/m/public-720", true, ""
		if _, err = store.Pool.Exec(ctx, "UPDATE episodes SET stream_policy='pre-hls-variants' WHERE sid=$1", ep.SID); err != nil {
			t.Fatal(err)
		}
	}
	for _, key := range []string{ep.SID, before.Episodes[0].UID} {
		stream, err := svc.Resolve(ctx, key, false)
		if err != nil || stream.URL != wantURL || stream.HLS != wantHLS || stream.Subtitle != wantSubtitle {
			t.Fatal("fresh episode", err)
		}
	}
	if transport.calls.Load() != 1 {
		t.Fatal("cache repeated renewal")
	}
	if _, err = svc.Resolve(ctx, ep.SID, true); err != nil || transport.calls.Load() != 1 {
		t.Fatal("one-minute renewal guard", err)
	}
	if _, err = store.Pool.Exec(ctx, "UPDATE episodes SET stream_refreshed_at=now()-interval '2 minutes' WHERE sid=$1", ep.SID); err != nil {
		t.Fatal(err)
	}
	if _, err = svc.Resolve(ctx, ep.SID, true); err != nil || transport.calls.Load() != 2 {
		t.Fatal("explicit renewal did not refresh", err)
	}
	after, err := store.Detail(ctx, series.SID)
	if err != nil || after.Episodes[0].UID != before.Episodes[0].UID {
		t.Fatal("renewal replaced episode identity", err)
	}
	transport.fail = true
	if _, err = store.Pool.Exec(ctx, `UPDATE episodes SET media_url=$2,hls=false,
 stream_refreshed_at=now()-interval '1 hour' WHERE sid=$1`, ep.SID, "https://stream-e1.narto-drama.com/e/m/public-manifest"); err != nil {
		t.Fatal(err)
	}
	stream, err := svc.Resolve(ctx, ep.SID, false)
	if err != nil || !stream.HLS {
		t.Fatal("renewal outage reused a source manifest as native MP4", err)
	}
}
