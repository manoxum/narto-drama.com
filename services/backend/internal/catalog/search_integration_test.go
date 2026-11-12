package catalog

import (
	"context"
	"fmt"
	"os"
	"testing"
	"time"
)

func TestPostgreSQLSearchRanksTokensTyposAccentsAndSynopsis(t *testing.T) {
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
	prefix := fmt.Sprintf("rank-%d", time.Now().UnixNano())
	titles := []string{"Rejeitando as Cinco Destinadas", "(Dubbing) Rejeitando as Cinco Destinadas", "Rejeitando o CEO arrependido", "Uma história distante", "A Vingança da Herdeira"}
	for i, title := range titles {
		slug := fmt.Sprintf("%s-%d", prefix, i)
		series := Series{SID: "series:" + slug, Slug: slug, Title: title, SourceURL: "https://edge.narto-drama.com/detail/watch/" + slug, Tags: []string{prefix}}
		if err = store.Discover(ctx, []Series{series}); err != nil {
			t.Fatal(err)
		}
		defer store.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", slug)
	}
	_, err = store.Pool.Exec(ctx, "UPDATE series SET synopsis='Rejeitando o destino, cinco irmãs lutam por Rael e pelas destinadas' WHERE slug=$1", prefix+"-3")
	if err != nil {
		t.Fatal(err)
	}
	for _, query := range []string{"rejeitando as cindo destinadas", "destinadas rejeitando", "REJEITANDO CINCO", "rejeitando destinadas"} {
		page, err := store.List(ctx, Filter{Query: query, Tag: prefix})
		if err != nil || len(page.Items) < 2 || page.Items[0].Slug != prefix+"-0" || page.Items[1].Slug != prefix+"-1" {
			t.Fatalf("query %q: rank wrong: %+v %v", query, page.Items, err)
		}
	}
	page, err := store.List(ctx, Filter{Query: "vinganca herdeira", Tag: prefix})
	if err != nil || len(page.Items) == 0 || page.Items[0].Slug != prefix+"-4" {
		t.Fatal("accent/token search failed", err)
	}
	page, err = store.List(ctx, Filter{Query: "Rael", Tag: prefix})
	if err != nil || len(page.Items) == 0 || page.Items[0].Slug != prefix+"-3" {
		t.Fatal("synopsis search failed", err)
	}
	first, err := store.List(ctx, Filter{Query: "rejeitando destinadas", Tag: prefix, Size: 1})
	if err != nil || first.Total < 2 || len(first.Items) != 1 {
		t.Fatal("first page must include the full matching count", err)
	}
	last, err := store.List(ctx, Filter{Query: "rejeitando destinadas", Tag: prefix, Size: 1, Page: first.Total})
	if err != nil || last.Total != first.Total || len(last.Items) != 1 || last.Items[0].UID == first.Items[0].UID {
		t.Fatal("ranking pagination lost matches or duplicated the first result", err)
	}
	beyond, err := store.List(ctx, Filter{Query: "rejeitando destinadas", Tag: prefix, Size: 1, Page: first.Total + 1})
	if err != nil || beyond.Total != first.Total || len(beyond.Items) != 0 {
		t.Fatal("empty page must retain the full matching count", err)
	}
	page, err = store.List(ctx, Filter{Query: "zzzzinexistentexxxx", Tag: prefix})
	if err != nil || page.Total != 0 {
		t.Fatal("irrelevant matches returned", err)
	}
}
