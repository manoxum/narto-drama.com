package library

import (
	"context"
	"fmt"
	"narto.studio/backend/internal/catalog"
	"os"
	"testing"
	"time"
)

func TestPostgreSQLProfileIsolationAndResume(t *testing.T) {
	dsn := os.Getenv("TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("TEST_DATABASE_URL required")
	}
	ctx := context.Background()
	db, err := catalog.Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Pool.Close()
	s := &Store{Catalog: db}
	token, _ := Token()
	otherToken, _ := Token()
	p, err := s.Profile(ctx, token)
	if err != nil {
		t.Fatal(err)
	}
	other, err := s.Profile(ctx, otherToken)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Pool.Exec(ctx, "DELETE FROM profiles WHERE id=ANY($1)", []int64{p, other})
	slug := fmt.Sprintf("library-%d", time.Now().UnixNano())
	v := catalog.Series{SID: "series:" + slug, Slug: slug, Title: "Personal title", Tags: []string{}, EpisodeCount: 1, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug}
	if err = db.Discover(ctx, []catalog.Series{v}); err != nil {
		t.Fatal(err)
	}
	defer db.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", slug)
	id, err := db.ResolveSeries(ctx, v.SID)
	if err != nil {
		t.Fatal(err)
	}
	ep := catalog.Episode{SID: "episode:" + slug + ":1", Number: 1, Title: "One", SourceURL: v.SourceURL + "/1"}
	if err = db.SaveDetail(ctx, id, catalog.Detail{Series: v, Episodes: []catalog.Episode{ep}}); err != nil {
		t.Fatal(err)
	}
	if err = s.Follow(ctx, p, v.SID, true); err != nil {
		t.Fatal(err)
	}
	if err = s.SaveProgress(ctx, p, ep.SID, Progress{Position: 20, Duration: 100}); err != nil {
		t.Fatal(err)
	}
	items, err := s.List(ctx, p)
	if err != nil || len(items) != 1 || items[0].Position != 20 || !items[0].Followed {
		t.Fatalf("resume: %+v %v", items, err)
	}
	items, err = s.List(ctx, other)
	if err != nil || len(items) != 0 {
		t.Fatal("profile data leaked", err)
	}
	if err = s.Follow(ctx, p, v.SID, false); err != nil {
		t.Fatal(err)
	}
	if err = s.SaveProgress(ctx, p, ep.SID, Progress{Position: 98, Duration: 100}); err != nil {
		t.Fatal(err)
	}
	items, err = s.List(ctx, p)
	if err != nil || !items[0].Completed || items[0].Followed {
		t.Fatal("completion or unfollow not persisted", err)
	}
	if err = s.SaveProgress(ctx, p, ep.SID, Progress{Position: 3, Duration: 100, ObservedAt: time.Now().Add(-time.Hour)}); err != nil {
		t.Fatal(err)
	}
	items, err = s.List(ctx, p)
	if err != nil || items[0].Position != 98 {
		t.Fatal("stale progress overwrote newer state", err)
	}

	matches, err := s.Query(ctx, p, "title personal")
	if err != nil || len(matches) != 1 || matches[0].Series.MatchScore == nil {
		t.Fatal("personal search must rank reordered tokens", err)
	}
	matches, err = s.Query(ctx, other, "personal title")
	if err != nil || len(matches) != 0 {
		t.Fatal("ranked personal search leaked another profile", err)
	}

}
