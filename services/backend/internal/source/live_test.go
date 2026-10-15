package source

import (
	"context"
	"encoding/json"
	"net/url"
	"os"
	"strings"
	"testing"
	"time"
)

func liveEnabled() bool { return os.Getenv("LIVE_SOURCE") == "1" }

// Coverage includes every episode listed in ten catalog pages, rather than
// merely accepting a nonempty episode list while silently rejecting its media.
func TestLiveSourcePlaybackCoverage(t *testing.T) {
	if !liveEnabled() || os.Getenv("LIVE_SOURCE_AUDIT") != "1" {
		t.Skip("LIVE_SOURCE=1 LIVE_SOURCE_AUDIT=1 required")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 25*time.Minute)
	defer cancel()
	c := New()
	next := c.Base + "/?lang=pt-PT"
	seen := map[string]bool{}
	providers := map[string]int{}
	for page := 0; page < 10 && next != ""; page++ {
		html, err := c.Fetch(ctx, next)
		if err != nil {
			t.Fatal(err)
		}
		items, following, err := ParseCatalog(html, c.Base)
		if err != nil {
			t.Fatal(err)
		}
		next = following
		for _, series := range items {
			if seen[series.Slug] {
				continue
			}
			seen[series.Slug] = true
			html, err = c.Fetch(ctx, c.Base+"/detail/watch/"+series.Slug+"/1?lang=pt-PT")
			if err != nil {
				t.Errorf("%s: %v", series.Slug, err)
				continue
			}
			detail, err := ParseDetail(html, series, c.MediaHosts)
			if err != nil {
				t.Errorf("%s: %v", series.Slug, err)
				continue
			}
			match := episodeAssignment.FindStringIndex(html)
			var raw []rawEpisode
			if err = json.NewDecoder(strings.NewReader(html[match[1]:])).Decode(&raw); err != nil {
				t.Fatal("invalid episode JSON")
			}
			for i, episode := range detail.Episodes {
				if !raw[i].Playable {
					continue
				}
				u, _ := url.Parse(raw[i].DirectURL)
				host := "missing"
				if u != nil && u.Hostname() != "" {
					host = u.Hostname()
				}
				providers[host]++
				if !episode.Playable {
					t.Errorf("%s episode %d: public source media rejected (host %s)", series.Slug, episode.Number, host)
				}
			}
		}
	}
	t.Logf("audited %d series; public episodes per media host: %v", len(seen), providers)
}
