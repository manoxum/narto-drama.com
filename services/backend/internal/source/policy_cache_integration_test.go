package source

import (
	"context"
	"fmt"
	"narto.studio/backend/internal/catalog"
	"os"
	"testing"
	"time"
)

func TestPostgreSQLOldMediaPolicyCacheIsRefreshed(t *testing.T) {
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
	slug := fmt.Sprintf("policy-%d", time.Now().UnixNano())
	series := catalog.Series{SID: "series:" + slug, Slug: slug, Title: "Old cached rejection", Tags: []string{}, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug}
	if err = store.Discover(ctx, []catalog.Series{series}); err != nil {
		t.Fatal(err)
	}
	defer store.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", slug)
	id, err := store.ResolveSeries(ctx, series.SID)
	if err != nil {
		t.Fatal(err)
	}
	old := catalog.Detail{Series: series, Episodes: []catalog.Episode{{SID: "episode:" + slug + ":1", Number: 1, Title: "One", SourceURL: series.SourceURL + "/1", Playable: false}}}
	if err = store.SaveDetail(ctx, id, old); err != nil {
		t.Fatal(err)
	}
	before, err := store.Detail(ctx, series.SID)
	if err != nil {
		t.Fatal(err)
	}
	transport := &syncTransport{detail: fixture(t, "detail")}
	client := New()
	client.Interval = 0
	client.HTTP.Transport = transport
	syncer := &Syncer{Store: store, Client: client}
	if err = syncer.Refresh(ctx, series.SID, time.Hour); err != nil {
		t.Fatal(err)
	}
	after, err := store.Detail(ctx, series.SID)
	if err != nil || transport.details.Load() != 1 || !after.Episodes[0].Playable {
		t.Fatal("fresh TTL kept rejection from the old policy", err, transport.details.Load())
	}
	if before.Episodes[0].UID != after.Episodes[0].UID {
		t.Fatal("refresh replaced persisted episode identity")
	}
	if err = syncer.Refresh(ctx, series.SID, time.Hour); err != nil || transport.details.Load() != 1 {
		t.Fatal("updated policy did not retain its cache", err)
	}
	// A parser upgrade enriches old detail metadata even while its media TTL is fresh.
	transport.detail = "<h1 class=movie-title>Story (2025)</h1>" + fixture(t, "detail")
	if _, err = store.Pool.Exec(ctx, "UPDATE series SET metadata_version=0 WHERE id=$1", id); err != nil {
		t.Fatal(err)
	}
	if err = syncer.Refresh(ctx, series.SID, time.Hour); err != nil {
		t.Fatal(err)
	}
	enriched, err := store.Detail(ctx, series.SID)
	if err != nil || transport.details.Load() != 2 || enriched.Year == nil || *enriched.Year != 2025 || enriched.MetadataVersion != 1 || enriched.Episodes[0].UID != before.Episodes[0].UID {
		t.Fatal("metadata upgrade did not preserve/enrich cached detail", err)
	}
	if err = syncer.Refresh(ctx, series.SID, time.Hour); err != nil || transport.details.Load() != 2 {
		t.Fatal("unknown state caused repeated refresh", err)
	}

}
