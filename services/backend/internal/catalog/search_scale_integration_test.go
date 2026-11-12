package catalog

import (
	"context"
	"fmt"
	"os"
	"testing"
	"time"
)

func TestPostgreSQLSearchRespondsWithLargeCatalog(t *testing.T) {
	dsn := os.Getenv("TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("TEST_DATABASE_URL required")
	}
	ctx := context.Background()
	store, err := Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer store.Pool.Close()
	prefix := fmt.Sprintf("scale-%d-", time.Now().UnixNano())
	_, err = store.Pool.Exec(ctx, `INSERT INTO series(sid,slug,title,synopsis,source_url)
 SELECT 'series:'||$1||n, $1||n, 'História '||md5(n::text),
 repeat('Uma família enfrenta conflitos e encontra um novo amor na cidade. ',20),
 'https://edge.narto-drama.com/detail/watch/'||$1||n FROM generate_series(1,28000) n`, prefix)
	if err != nil {
		t.Fatal(err)
	}
	defer store.Pool.Exec(ctx, "DELETE FROM series WHERE starts_with(slug,$1)", prefix)
	slug := prefix + "target"
	if err = store.Discover(ctx, []Series{{SID: "series:" + slug, Slug: slug, Title: "Rejeitando as Cinco Destinadas", Tags: []string{}, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug}}); err != nil {
		t.Fatal(err)
	}
	if _, err = store.Pool.Exec(ctx, "ANALYZE series"); err != nil {
		t.Fatal(err)
	}
	lookup, cancel := context.WithTimeout(ctx, 5*time.Second)
	defer cancel()
	page, err := store.List(lookup, Filter{Query: "rejeitando as cinco destinadas"})
	if err != nil {
		t.Fatalf("search must finish within the API budget on a 28k-title catalog: %v", err)
	}
	if len(page.Items) == 0 || page.Items[0].Slug != slug || page.Total < 1 {
		t.Fatal("large-catalog search lost the matching title")
	}
}
