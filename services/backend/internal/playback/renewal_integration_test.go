package playback

import (
	"context"
	"fmt"
	"io"
	"narto.studio/backend/internal/catalog"
	"narto.studio/backend/internal/source"
	"net/http"
	"os"
	"strings"
	"sync/atomic"
	"testing"
	"time"
)

type renewalTransport struct{ calls atomic.Int32 }

func (r *renewalTransport) RoundTrip(req *http.Request) (*http.Response, error) {
	r.calls.Add(1)
	if !strings.HasSuffix(req.URL.Path, "/1/refresh-source") || req.Header.Get("Accept") != "application/json" || req.Header.Get("X-Requested-With") != "XMLHttpRequest" {
		return nil, fmt.Errorf("unexpected renewal contract")
	}
	return &http.Response{StatusCode: 200, Body: io.NopCloser(strings.NewReader(`{"ok":true,"episode_number":1,"direct_play_url":"https://moviebox-edge.narto-drama.com/hd/video.mp4","direct_play_is_hls":false}`)), Header: make(http.Header)}, nil
}
func TestPostgreSQLEpisodeRenewalCachesAndPreservesIdentity(t *testing.T) {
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
	transport := &renewalTransport{}
	client := source.New()
	client.Interval = 0
	client.HTTP.Transport = transport
	svc := &Service{Store: store, Sync: &source.Syncer{Store: store, Client: client}, TTL: 20 * time.Minute}
	for _, key := range []string{ep.SID, before.Episodes[0].UID} {
		stream, err := svc.Resolve(ctx, key, false)
		if err != nil || stream.URL != "https://moviebox-edge.narto-drama.com/hd/video.mp4" || stream.HLS {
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
}
