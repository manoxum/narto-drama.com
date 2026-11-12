package source

import (
	"narto.studio/backend/internal/catalog"
	"os"
	"strings"
	"testing"
)

func fixture(t *testing.T, name string) string {
	t.Helper()
	if !strings.Contains(name, ".") {
		name += ".html"
	}
	b, e := os.ReadFile("testdata/" + name)
	if e != nil {
		t.Fatal(e)
	}
	return string(b)
}
func TestPublicCatalogContract(t *testing.T) {
	items, next, err := ParseCatalog(fixture(t, "catalog"), "https://edge.narto-drama.com")
	if err != nil || len(items) != 2 {
		t.Fatalf("parse: %v %d", err, len(items))
	}
	if items[0].SID != "series:doblado-amor-em-conflito" || items[0].EpisodeCount != 55 || len(items[0].Tags) != 3 {
		t.Fatalf("wrong metadata: %+v", items[0])
	}
	if next != "https://edge.narto-drama.com/?page=2&lang=pt-PT" {
		t.Fatal(next)
	}
}
func TestDetailContractAndMediaIsolation(t *testing.T) {
	d, err := ParseDetail(fixture(t, "detail"), catalog.Series{Slug: "test"}, []string{"wolftv.online"})
	if err != nil || len(d.Episodes) != 2 || !d.Episodes[0].Playable || !d.Episodes[0].HLS {
		t.Fatalf("parse: %v %+v", err, d)
	}
	d, err = ParseDetail(fixture(t, "detail"), catalog.Series{Slug: "test"}, []string{"other.example"})
	if err != nil || d.Episodes[0].Playable || d.Episodes[0].MediaURL != "" {
		t.Fatal("unapproved media escaped")
	}
}
func TestContractDriftFailsClosed(t *testing.T) {
	if _, _, err := ParseCatalog("<html>Checking your browser</html>", "https://edge.narto-drama.com"); err == nil {
		t.Fatal("empty catalog accepted")
	}
	if _, err := ParseDetail("<script>alert(1)</script>", catalog.Series{}, nil); err == nil {
		t.Fatal("missing episodes accepted")
	}
	if _, err := ParseDetail(`<script>const episodeItemsRaw = [{"route_episode_number":1},{"route_episode_number":1}];</script>`, catalog.Series{}, nil); err == nil {
		t.Fatal("duplicate accepted")
	}
}
func TestURLPolicy(t *testing.T) {
	for _, v := range []string{"http://edge.narto-drama.com", "https://edge.narto-drama.com.evil.test", "https://user@edge.narto-drama.com", "https://127.0.0.1", "https://edge.narto-drama.com:8443"} {
		if SourceURL(v) {
			t.Fatal(v)
		}
	}
	if !SourceURL("https://edge.narto-drama.com/?lang=pt-PT") {
		t.Fatal("valid source rejected")
	}
	if MediaURL("https://wolftv.online.evil.test/a", []string{"wolftv.online"}) {
		t.Fatal("suffix attack")
	}
}

func TestExplicitEmptyDetailIsMetadataNotContractFailure(t *testing.T) {
	html := fixture(t, "empty-detail")
	d, err := ParseDetail(html, catalog.Series{Slug: "empty", Title: "História"}, nil)
	if err != nil || len(d.Episodes) != 0 || d.Synopsis != "Sinopse de teste" {
		t.Fatalf("source's explicit zero episodes rejected: %v", err)
	}
	for _, invalid := range []string{
		strings.ReplaceAll(html, "Episódios (0)", "Episódios (10)"),
		strings.ReplaceAll(html, "movie-title", "unknown-title"),
		strings.ReplaceAll(html, "Nenhum episódio disponível para este filme.", "A carregar..."),
	} {
		if _, err := ParseDetail(invalid, catalog.Series{}, nil); err == nil {
			t.Fatal("incomplete detail mistaken for explicit empty episode list")
		}
	}
}
