package source

import (
	"context"
	"encoding/json"
	"fmt"
	"narto.studio/backend/internal/catalog"
	"net/url"
	"os"
	"strings"
	"testing"
	"time"
)

func liveEnabled() bool { return os.Getenv("LIVE_SOURCE") == "1" }

// Verify advertised media through the real adapter, without retaining signed URLs.
func TestLiveSourcePlaybackCoverage(t *testing.T) {
	if !liveEnabled() || os.Getenv("LIVE_SOURCE_AUDIT") != "1" {
		t.Skip("LIVE_SOURCE=1 LIVE_SOURCE_AUDIT=1 required")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 25*time.Minute)
	defer cancel()
	c := New()
	items := auditSeries(t, ctx, c)
	providers := map[string]int{}
	for _, series := range items {
		auditMedia(t, ctx, c, series, providers)
	}
	t.Logf("audited %d series; public episodes per media host: %v", len(items), providers)
}

func auditSeries(t *testing.T, ctx context.Context, c *Client) []catalog.Series {
	t.Helper()
	items := []catalog.Series{}
	// A bounded, administrator-provided sample can target old cached rejections.
	if path := os.Getenv("SOURCE_AUDIT_SLUGS_FILE"); path != "" {
		body, err := os.ReadFile(path)
		if err != nil {
			t.Fatal("cannot read source audit sample")
		}
		slugs := strings.Fields(string(body))
		if len(slugs) == 0 || len(slugs) > 240 {
			t.Fatal("audit sample must contain 1..240 slugs")
		}
		for _, slug := range slugs {
			if !slugPattern.MatchString("/detail/watch/" + slug) {
				t.Fatal("invalid audit slug")
			}
			items = append(items, catalog.Series{Slug: slug})
		}
		return items
	}
	next := c.Base + "/?lang=pt-PT"
	seen := map[string]bool{}
	for page := 0; page < 10 && next != ""; page++ {
		html, err := c.Fetch(ctx, next)
		if err != nil {
			t.Fatal(err)
		}
		found, following, err := ParseCatalog(html, c.Base)
		if err != nil {
			t.Fatal(err)
		}
		next = following
		for _, series := range found {
			if !seen[series.Slug] {
				items = append(items, series)
				seen[series.Slug] = true
			}
		}
	}
	return items
}

func auditMedia(t *testing.T, ctx context.Context, c *Client, series catalog.Series, providers map[string]int) {
	t.Helper()
	html, err := c.Fetch(ctx, c.Base+"/detail/watch/"+series.Slug+"/1?lang=pt-PT")
	if err != nil {
		t.Errorf("%s: %v", series.Slug, err)
		return
	}
	detail, err := ParseDetail(html, series, c.MediaHosts)
	if err != nil {
		t.Errorf("%s: %v", series.Slug, err)
		return
	}
	match := episodeAssignment.FindStringIndex(html)
	var raw []rawEpisode
	if err = json.NewDecoder(strings.NewReader(html[match[1]:])).Decode(&raw); err != nil {
		t.Fatal("invalid episode JSON")
	}

	for i := range detail.Episodes {
		if !raw[i].Playable {
			continue
		}
		address := raw[i].DirectURL
		if address == "" {
			address = raw[i].URL
		}
		u, _ := url.Parse(address)
		host := "missing"
		if u != nil && u.Hostname() != "" {
			host = u.Hostname()
		}
		providers[host]++
	}
	// HTML can lack provider resources until public renewal. Exercise the same
	// just-in-time contract as playback at the beginning, middle and end.
	numbers := []int{detail.Episodes[0].Number, detail.Episodes[len(detail.Episodes)/2].Number, detail.Episodes[len(detail.Episodes)-1].Number}
	checked := map[int]bool{}
	for _, number := range numbers {
		if checked[number] {
			continue
		}
		checked[number] = true
		endpoint := fmt.Sprintf("%s/detail/watch/%s/%d/refresh-source?lang=pt-PT&force=1", c.Base, series.Slug, number)
		body, err := c.fetch(ctx, endpoint, "application/json")
		if err != nil {
			t.Errorf("%s episode %d: %v", series.Slug, number, err)
			continue
		}
		var payload struct {
			OK bool `json:"ok"`
			rawEpisode
		}
		if json.Unmarshal([]byte(body), &payload) != nil {
			t.Error("invalid source renewal JSON")
			continue
		}
		if !payload.OK {
			t.Logf("%s episode %d: source offers no public stream", series.Slug, number)
			continue
		}
		episode, err := ParseRefreshedEpisode(body, series.Slug, number, c.MediaHosts)
		if err != nil {
			t.Errorf("%s episode %d: %v", series.Slug, number, err)
			continue
		}
		if !episode.Playable {
			u, _ := url.Parse(payload.DirectURL)
			host := "missing"
			if u != nil && u.Hostname() != "" {
				host = u.Hostname()
			}
			t.Errorf("%s episode %d: public renewal rejected (host %s)", series.Slug, number, host)
		}
	}
}
