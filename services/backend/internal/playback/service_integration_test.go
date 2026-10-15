package playback

import (
	"context"
	"fmt"
	"narto.studio/backend/internal/catalog"
	"narto.studio/backend/internal/source"
	"os"
	"testing"
	"time"
)

func TestPostgreSQLCachedPlaybackAndPublicIdentity(t *testing.T) {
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
	slug := fmt.Sprintf("player-%d", time.Now().UnixNano())
	series := catalog.Series{SID: "series:" + slug, Slug: slug, Title: "Play", Tags: []string{}, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug}
	if err = store.Discover(ctx, []catalog.Series{series}); err != nil {
		t.Fatal(err)
	}
	defer store.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", slug)
	id, err := store.ResolveSeries(ctx, series.SID)
	if err != nil {
		t.Fatal(err)
	}
	ep := catalog.Episode{SID: "episode:" + slug + ":1", Number: 1, Title: "One", SourceURL: series.SourceURL + "/1", MediaURL: "https://bsyvideo.wolftv.online/test.m3u8", HLS: true, Playable: true}
	if err = store.SaveDetail(ctx, id, catalog.Detail{Series: series, Episodes: []catalog.Episode{ep}, MediaPolicy: source.MediaPolicy(source.New().MediaHosts)}); err != nil {
		t.Fatal(err)
	}
	if _, err = store.Pool.Exec(ctx, "UPDATE episodes SET stream_refreshed_at=now(),stream_policy=$2 WHERE sid=$1", ep.SID, source.MediaPolicy(source.New().MediaHosts)); err != nil {
		t.Fatal(err)
	}
	svc := &Service{Store: store, Sync: &source.Syncer{Store: store, Client: source.New()}, TTL: 20 * time.Minute}
	stream, err := svc.Resolve(ctx, ep.SID, false)
	if err != nil || stream.URL != ep.MediaURL || !stream.HLS {
		t.Fatal("cached stream resolution", err)
	}
	detail, err := store.Detail(ctx, series.SID)
	if err != nil {
		t.Fatal(err)
	}
	if _, err = svc.Resolve(ctx, detail.Episodes[0].UID, false); err != nil {
		t.Fatal("UID playback", err)
	}
	ep.Playable = false
	if err = store.SaveDetail(ctx, id, catalog.Detail{Series: series, Episodes: []catalog.Episode{ep}, MediaPolicy: source.MediaPolicy(source.New().MediaHosts)}); err != nil {
		t.Fatal(err)
	}
	if _, err = store.Pool.Exec(ctx, "UPDATE episodes SET stream_refreshed_at=now(),stream_policy=$2 WHERE sid=$1", ep.SID, source.MediaPolicy(source.New().MediaHosts)); err != nil {
		t.Fatal(err)
	}
	if _, err = svc.Resolve(ctx, ep.SID, false); err != ErrUnavailable {
		t.Fatal("unsupported stream must fail clearly", err)
	}
}
