package catalog

import (
	"context"
	"fmt"
	"os"
	"testing"
	"time"
)

func pointer[T any](v T) *T { return &v }
func TestPostgreSQLCombinedFiltersSortsAndMetadataPreservation(t *testing.T) {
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
	prefix := fmt.Sprintf("filters-%d", time.Now().UnixNano())
	items := []Series{
		{Title: "Destino Alfa", Tags: []string{prefix, "Romance"}, EpisodeCount: 80, Metadata: Metadata{Year: pointer(2025), Audio: "dubbed", Status: "completed", Views: pointer(int64(40)), Popularity: pointer(8.5)}},
		{Title: "Destino Beta", Tags: []string{prefix, "Fantasia"}, EpisodeCount: 20, Metadata: Metadata{Year: pointer(2024), Audio: "original", Status: "ongoing", Views: pointer(int64(90)), Popularity: pointer(9.1)}},
		{Title: "Destino Gama", Tags: []string{prefix, "Romance"}},
	}
	for i := range items {
		v := &items[i]
		v.Slug = fmt.Sprintf("%s-%d", prefix, i)
		v.SID = "series:" + v.Slug
		v.SourceURL = "https://edge.narto-drama.com/detail/watch/" + v.Slug
	}
	if err = s.Discover(ctx, items); err != nil {
		t.Fatal(err)
	}
	defer s.Pool.Exec(ctx, "DELETE FROM series WHERE $1=ANY(tags)", prefix)
	check := func(f Filter, want ...int) {
		t.Helper()
		f.Tag = prefix
		p, e := s.List(ctx, f)
		if e != nil {
			t.Fatal(e)
		}
		if p.Total != len(want) || len(p.Items) != len(want) {
			t.Fatalf("%+v got %d want %v", f, p.Total, want)
		}
		for n, i := range want {
			if p.Items[n].Slug != items[i].Slug {
				t.Fatalf("%+v order at %d got %s", f, n, p.Items[n].Slug)
			}
		}
	}
	check(Filter{Genres: []string{"Fantasia", "Romance"}, Audio: "dubbed", Year: 2025, Status: "completed"}, 0)
	check(Filter{Query: "destno alfa", Genres: []string{"Romance"}, Audio: "dubbed", Year: 2025, Status: "completed"}, 0)
	check(Filter{Query: "destino", Status: "ongoing", Sort: "longest"}, 1)
	check(Filter{Audio: "unknown", Year: -1, Status: "unknown"}, 2)
	check(Filter{Genres: []string{"Inexistente"}})
	for sort, want := range map[string][]int{"views": {1, 0, 2}, "popular": {1, 0, 2}, "longest": {0, 1, 2}, "shortest": {1, 0, 2}, "year": {0, 1, 2}, "title": {0, 1, 2}, "title_desc": {2, 1, 0}} {
		check(Filter{Sort: sort}, want...)
		check(Filter{Query: "destino", Sort: sort}, want...)
	}
	p, err := s.List(ctx, Filter{Tag: prefix, Sort: "views", Page: 2, Size: 1})
	if err != nil || p.Total != 3 || len(p.Items) != 1 || p.Items[0].Slug != items[0].Slug {
		t.Fatal("stable pagination", p, err)
	}
	before, err := s.Detail(ctx, items[0].SID)
	if err != nil {
		t.Fatal(err)
	}
	sparse := items[0]
	sparse.Metadata = Metadata{}
	sparse.Tags = []string{}
	sparse.EpisodeCount = 0
	if err = s.Discover(ctx, []Series{sparse}); err != nil {
		t.Fatal(err)
	}
	after, err := s.Detail(ctx, items[0].SID)
	if err != nil || after.UID != before.UID || after.Year == nil || *after.Year != 2025 || after.Status != "completed" || len(after.Tags) != 2 || after.DiscoveredAt != before.DiscoveredAt {
		t.Fatal("sparse discovery erased metadata or identity", err)
	}
	facets, err := s.Facets(ctx)
	if err != nil || !facets.Views || !facets.Popularity || len(facets.Years) < 2 {
		t.Fatal("facets", facets, err)
	}
}
func TestFilterValidationRejectsUnboundedAndUntrustedSorts(t *testing.T) {
	for _, f := range []Filter{{Sort: "title;DROP TABLE series"}, {Audio: "no"}, {Status: "yes"}, {Year: 1800}, {Page: 100001}, {Genres: make([]string, 21)}} {
		if f.Validate() == nil {
			t.Fatal("accepted", f)
		}
	}
	for _, sort := range Sorts {
		if err := (Filter{Sort: sort}).Validate(); err != nil {
			t.Fatal(err)
		}
	}
}
