package archivepg

import (
	"context"
	"errors"
	"fmt"
	"github.com/jackc/pgx/v5"
	"narto.studio/backend/internal/archive"
	"narto.studio/backend/internal/catalog"
	"os"
	"testing"
	"time"
)

func TestPostgreSQLArchiveCoalescingIdentityAndRetention(t *testing.T) {
	dsn := os.Getenv("TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("TEST_DATABASE_URL required")
	}
	ctx := context.Background()
	cat, err := catalog.Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer cat.Pool.Close()
	s := &Store{cat.Pool}
	if err = s.Migrate(ctx); err != nil {
		t.Fatal(err)
	}
	if err = s.Migrate(ctx); err != nil {
		t.Fatal(err)
	}
	slug := fmt.Sprintf("archive-test-%d", time.Now().UnixNano())
	series := catalog.Series{SID: "series:" + slug, Slug: slug, Title: "Archive", Tags: []string{}, EpisodeCount: 1, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug}
	if err = cat.Discover(ctx, []catalog.Series{series}); err != nil {
		t.Fatal(err)
	}
	id, err := cat.ResolveSeries(ctx, series.SID)
	if err != nil {
		t.Fatal(err)
	}
	defer cat.Pool.Exec(ctx, "DELETE FROM series WHERE id=$1", id)
	key := "episode:" + slug + ":1"
	episode := catalog.Episode{SID: key, Number: 1, Title: "One", SourceURL: series.SourceURL + "/1", Playable: true, MediaURL: "https://stream.narto-drama.com/video.mp4"}
	if err = cat.SaveDetail(ctx, id, catalog.Detail{Series: series, Episodes: []catalog.Episode{episode}}); err != nil {
		t.Fatal(err)
	}
	defer cat.Pool.Exec(ctx, "DELETE FROM media_archives WHERE episode_id IN(SELECT id FROM episodes WHERE series_id=$1)", id)
	a, err := s.Request(ctx, key)
	if err != nil {
		t.Fatal(err)
	}
	again, err := s.Request(ctx, key)
	if err != nil || again.UID != a.UID {
		t.Fatal("request changed cache identity")
	}
	claimed, err := s.Claim(ctx)
	if err != nil || claimed.UID != a.UID {
		t.Fatal("queued episode not claimed")
	}
	if _, err = s.Claim(ctx); !errors.Is(err, pgx.ErrNoRows) {
		t.Fatal("same job claimed twice")
	}
	claimed.Main = "video.mp4"
	claimed.Bytes = 10
	claimed.Parts = []archive.Part{{Name: "video.mp4", MIME: "video/mp4", Size: 10}}
	if err = s.Finish(ctx, claimed); err != nil {
		t.Fatal(err)
	}
	ready, err := s.Lookup(ctx, key, false)
	if err != nil || !ready.Ready(time.Now()) {
		t.Fatal("completed media unavailable")
	}
	if ready.ExpiresAt == nil || time.Until(*ready.ExpiresAt) > 60*24*time.Hour {
		t.Fatal("retention exceeds 60 days")
	}
	before := *ready.ExpiresAt
	shared, err := s.Request(ctx, key)
	if err != nil || shared.UID != a.UID || !shared.ExpiresAt.Equal(before) {
		t.Fatal("read/request extended retention or created a duplicate")
	}
	if _, err = cat.Pool.Exec(ctx, "UPDATE media_archives SET sid='changed' WHERE uid::text=$1", a.UID); err == nil {
		t.Fatal("mutable archive identity")
	}
	if _, err = cat.Pool.Exec(ctx, "UPDATE media_archives SET expires_at=now()+interval '61 days' WHERE uid::text=$1", a.UID); err == nil {
		t.Fatal("retention guard missing")
	}
	if _, err = cat.Pool.Exec(ctx, "UPDATE media_archives SET completed_at=now()-interval '61 days',expires_at=now()-interval '1 day' WHERE uid::text=$1", a.UID); err != nil {
		t.Fatal(err)
	}
	expired, err := s.Lookup(ctx, key, false)
	if err != nil || expired.Ready(time.Now()) {
		t.Fatal("expired media still eligible")
	}
	if err = s.Expire(ctx, a.UID); err != nil {
		t.Fatal(err)
	}
	renewed, err := s.Request(ctx, key)
	if err != nil || renewed.State != "queued" || renewed.UID != a.UID {
		t.Fatal("expired archive cannot be rebuilt with stable identity")
	}
}
