package source

import (
	"context"
	"fmt"
	"github.com/jackc/pgx/v5/pgxpool"
	"io"
	"narto.studio/backend/internal/catalog"
	"net/http"
	"os"
	"strings"
	"sync"
	"sync/atomic"
	"testing"
	"time"
)

type syncTransport struct {
	catalog string
	detail  string
	details atomic.Int32
}

func (r *syncTransport) RoundTrip(req *http.Request) (*http.Response, error) {
	body := r.catalog
	if strings.Contains(req.URL.Path, "/detail/watch/") {
		body = r.detail
		r.details.Add(1)
	}
	return &http.Response{StatusCode: 200, Body: io.NopCloser(strings.NewReader(body)), Header: make(http.Header), Request: req}, nil
}
func TestPostgreSQLRefreshCoalescesWithoutPoolStarvation(t *testing.T) {
	dsn := os.Getenv("TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("TEST_DATABASE_URL required")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 15*time.Second)
	defer cancel()
	config, err := pgxpool.ParseConfig(dsn)
	if err != nil {
		t.Fatal(err)
	}
	config.MaxConns = 2
	pool, err := pgxpool.NewWithConfig(ctx, config)
	if err != nil {
		t.Fatal(err)
	}
	defer pool.Close()
	store := &catalog.Store{Pool: pool}
	if err = store.Migrate(ctx); err != nil {
		t.Fatal(err)
	}
	slug := fmt.Sprintf("concurrent-%d", time.Now().UnixNano())
	series := catalog.Series{SID: "series:" + slug, Slug: slug, Title: "Concurrent", Tags: []string{}, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug}
	if err = store.Discover(ctx, []catalog.Series{series}); err != nil {
		t.Fatal(err)
	}
	defer pool.Exec(context.Background(), "DELETE FROM series WHERE slug=$1", slug)
	transport := &syncTransport{detail: fixture(t, "detail")}
	client := New()
	client.Interval = 0
	client.HTTP.Transport = transport
	syncer := &Syncer{Store: store, Client: client}
	var wg sync.WaitGroup
	failures := make(chan error, 12)
	for i := 0; i < 12; i++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			if err := syncer.Refresh(ctx, series.SID, time.Hour); err != nil {
				failures <- err
			}
		}()
	}
	wg.Wait()
	close(failures)
	for err = range failures {
		t.Fatal(err)
	}
	if transport.details.Load() != 1 {
		t.Fatalf("expected coalesced refresh; got %d requests", transport.details.Load())
	}
	d, err := store.Detail(ctx, series.SID)
	if err != nil || len(d.Episodes) != 2 {
		t.Fatal("detail not persisted", err)
	}
}
func TestPostgreSQLCursorPersistsAcrossRuns(t *testing.T) {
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
	next := "https://edge.narto-drama.com/?lang=pt-PT&page=37"
	if err = store.SaveCursor(ctx, next); err != nil {
		t.Fatal(err)
	}
	other, err := catalog.Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer other.Pool.Close()
	got, err := other.Cursor(ctx, "fallback")
	if err != nil || got != next {
		t.Fatal("discovery cursor not durable", got, err)
	}
}

func TestPostgreSQLExplicitEmptyDetailRefreshPreservesEpisodes(t *testing.T) {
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
	slug := fmt.Sprintf("empty-%d", time.Now().UnixNano())
	series := catalog.Series{SID: "series:" + slug, Slug: slug, Title: "Empty", Tags: []string{}, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug}
	if err = store.Discover(ctx, []catalog.Series{series}); err != nil {
		t.Fatal(err)
	}
	defer store.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", slug)
	transport := &syncTransport{detail: fixture(t, "detail")}
	client := New()
	client.Interval = 0
	client.HTTP.Transport = transport
	syncer := &Syncer{Store: store, Client: client}
	if err = syncer.Refresh(ctx, series.SID, 0); err != nil {
		t.Fatal(err)
	}
	before, err := store.Detail(ctx, series.SID)
	if err != nil {
		t.Fatal(err)
	}
	transport.detail = fixture(t, "empty-detail")
	if err = syncer.Refresh(ctx, series.SID, 0); err != nil {
		t.Fatal("explicit empty upstream detail must complete its refresh", err)
	}
	after, err := store.Detail(ctx, series.SID)
	if err != nil || after.RefreshedAt == nil || after.MetadataVersion != 1 || len(after.Episodes) != len(before.Episodes) || after.Episodes[0].UID != before.Episodes[0].UID {
		t.Fatal("metadata refresh must preserve cached episode identities", err)
	}
}
