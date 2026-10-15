package source

import (
	"github.com/PuerkitoBio/goquery"
	"os"
	"strings"
	"testing"
)

func TestExplicitMetadataAndUnknowns(t *testing.T) {
	body, err := os.ReadFile("testdata/metadata.html")
	if err != nil {
		t.Fatal(err)
	}
	items, _, err := ParseCatalog(string(body), "https://edge.narto-drama.com")
	if err != nil {
		t.Fatal(err)
	}
	a, b, c := items[0], items[1], items[2]
	if a.Year == nil || *a.Year != 2025 || a.Audio != "dubbed" || a.Status != "completed" || a.Views == nil || *a.Views != 1200 || a.Popularity == nil || *a.Popularity != 8.4 || len(a.Tags) != 2 {
		t.Fatal(a.Metadata)
	}
	if b.Year == nil || *b.Year != 2024 || b.Audio != "dubbed" || b.Status != "" {
		t.Fatal(b.Metadata)
	}
	if c.Year != nil || c.Audio != "" || c.Status != "" || c.Views != nil || c.Popularity != nil {
		t.Fatal("guessed missing metadata", c.Metadata)
	}
}
func TestStructuredMetadataUsesSeriesOnly(t *testing.T) {
	doc, _ := goquery.NewDocumentFromReader(strings.NewReader(`<script type="application/ld+json">{"@type":"TVSeries","datePublished":"2023-02-01","creativeWorkStatus":"Em lançamento","aggregateRating":{"ratingCount":920},"interactionStatistic":[{"interactionType":"https://schema.org/WatchAction","userInteractionCount":700}]}</script><script type="application/ld+json">{"@type":"Organization","datePublished":"2020"}</script>`))
	m := metadata(doc.Selection, "Uma história")
	if m.Year == nil || *m.Year != 2023 || m.Status != "ongoing" || m.Views == nil || *m.Views != 700 || m.Popularity == nil || *m.Popularity != 920 {
		t.Fatal(m)
	}
}
