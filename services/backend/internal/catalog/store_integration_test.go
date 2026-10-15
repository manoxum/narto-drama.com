package catalog

import (
	"context"
	"fmt"
	"os"
	"testing"
	"time"
)

func TestPostgreSQLMigrationAndStableIdentity(t *testing.T) {
	dsn := os.Getenv("TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("TEST_DATABASE_URL required")
	}
	ctx := context.Background()
	s, err := Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer s.Pool.Close()
	if err = s.Migrate(ctx); err != nil {
		t.Fatal("repeat migration", err)
	}
	rows, err := s.Pool.Query(ctx, `SELECT table_name FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE'`)
	if err != nil {
		t.Fatal(err)
	}
	tables := []string{}
	for rows.Next() {
		var name string
		if err = rows.Scan(&name); err != nil {
			t.Fatal(err)
		}
		tables = append(tables, name)
	}
	rows.Close()
	if len(tables) < 8 {
		t.Fatalf("missing tables: %v", tables)
	}
	for _, name := range tables {
		var count int
		err = s.Pool.QueryRow(ctx, `SELECT count(*) FROM information_schema.columns WHERE table_schema='public' AND table_name=$1 AND
  ((column_name='id' AND data_type='bigint' AND is_identity='YES') OR (column_name='sid' AND data_type='text' AND is_nullable='NO') OR (column_name='uid' AND data_type='uuid' AND is_nullable='NO'))`, name).Scan(&count)
		if err != nil || count != 3 {
			t.Fatalf("identity schema %s: %d %v", name, count, err)
		}
	}
	slug := fmt.Sprintf("integration-%d", time.Now().UnixNano())
	v := Series{SID: "series:" + slug, Slug: slug, Title: "Test", Tags: []string{"Romance"}, EpisodeCount: 1, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug}
	defer s.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", slug)
	if err = s.Discover(ctx, []Series{v}); err != nil {
		t.Fatal(err)
	}
	id, err := s.ResolveSeries(ctx, v.SID)
	if err != nil {
		t.Fatal(err)
	}
	var uid string
	if err = s.Pool.QueryRow(ctx, "SELECT uid::text FROM series WHERE id=$1", id).Scan(&uid); err != nil {
		t.Fatal(err)
	}
	v.Title = "Updated"
	if err = s.Discover(ctx, []Series{v}); err != nil {
		t.Fatal(err)
	}
	if resolved, err := s.ResolveSeries(ctx, uid); err != nil || resolved != id {
		t.Fatal("upsert reassigned identity", err)
	}
	if _, err = s.Pool.Exec(ctx, "UPDATE series SET sid='new-identity' WHERE id=$1", id); err == nil {
		t.Fatal("immutable SID updated")
	}
	if _, err = s.ResolveSeries(ctx, fmt.Sprint(id)); err == nil {
		t.Fatal("numeric API identity accepted")
	}
	d := Detail{Series: v, Episodes: []Episode{{SID: "episode:" + slug + ":1", Number: 1, Title: "One", SourceURL: v.SourceURL + "/1", Playable: true, MediaURL: "https://bsyvideo.wolftv.online/test.m3u8"}}}
	if err = s.SaveDetail(ctx, id, d); err != nil {
		t.Fatal(err)
	}
	got, err := s.Detail(ctx, uid)
	if err != nil || len(got.Episodes) != 1 || got.Title != "Updated" {
		t.Fatalf("persisted detail: %+v %v", got, err)
	}
	if err = s.SaveDetail(ctx, id, d); err != nil {
		t.Fatal(err)
	}
}
