// Bounded public-provider subtitle audit. Reports never contain media tickets or source HTML.
package main

import (
	"context"
	"encoding/json"
	"flag"
	"fmt"
	"narto.studio/backend/internal/mediafetch"
	"narto.studio/backend/internal/source"
	"net/url"
	"os"
	"sort"
	"strings"
	"time"
)

type provider struct {
	Key   string `json:"key"`
	Label string `json:"label"`
}
type item struct {
	Title string `json:"title"`
	Watch string `json:"watch_url"`
}
type sections struct {
	OK        bool       `json:"ok"`
	Providers []provider `json:"providers"`
	Sections  []struct {
		Items []item `json:"items"`
	} `json:"sections"`
}
type result struct {
	Provider   string   `json:"provider"`
	Label      string   `json:"label"`
	State      string   `json:"state"`
	Title      string   `json:"title,omitempty"`
	Slug       string   `json:"slug,omitempty"`
	Episodes   int      `json:"episodes"`
	Advertised int      `json:"advertised_subtitles"`
	Checked    int      `json:"renewed_episodes"`
	Loaded     int      `json:"loaded_subtitles"`
	Absent     int      `json:"no_subtitle_announced"`
	Issues     []string `json:"issues,omitempty"`
}

func main() {
	output := flag.String("output", "", "safe JSON report path")
	titles := flag.String("titles", "", "comma separated public slugs instead of provider inventory")
	all := flag.Bool("all-episodes", false, "verify every episode of explicitly selected titles")
	flag.Parse()
	ctx, cancel := context.WithTimeout(context.Background(), 45*time.Minute)
	defer cancel()
	c := source.New()
	media := mediafetch.New(c.MediaHosts)
	if *titles != "" {
		report := []result{}
		for _, slug := range strings.Split(*titles, ",") {
			r := result{Provider: "reported", Slug: slug, State: "unavailable"}
			html, err := c.Fetch(ctx, c.Base+"/detail/watch/"+url.PathEscape(slug)+"/1?lang=pt-PT")
			if err == nil {
				auditDetail(ctx, c, media, html, &r, *all)
			}
			report = append(report, r)
		}
		data, _ := json.MarshalIndent(report, "", "  ")
		if *output != "" {
			if err := os.WriteFile(*output, data, 0600); err != nil {
				panic("cannot write title audit")
			}
		}
		fmt.Println(string(data))
		return
	}
	first, err := loadSections(ctx, c, "melolo")
	if err != nil || len(first.Providers) == 0 {
		fmt.Fprintln(os.Stderr, "provider inventory unavailable")
		os.Exit(1)
	}
	report := []result{}
	jobs, results := make(chan provider), make(chan result)
	for range 3 {
		go func() {
			for p := range jobs {
				run, stop := context.WithTimeout(ctx, 75*time.Second)
				r := auditProvider(run, c, media, p)
				stop()
				results <- r
			}
		}()
	}
	go func() {
		for _, p := range first.Providers {
			jobs <- p
		}
		close(jobs)
	}()
	for range first.Providers {
		r := <-results
		report = append(report, r)
		sort.Slice(report, func(i, j int) bool { return report[i].Provider < report[j].Provider })
		data, _ := json.MarshalIndent(report, "", "  ")
		if *output != "" {
			if err = os.WriteFile(*output, data, 0600); err != nil {
				panic("cannot write audit report")
			}
		}
		fmt.Fprintf(os.Stderr, "%s: %s; %d/%d subtitle resources loaded\n", r.Provider, r.State, r.Loaded, r.Checked)
	}
	data, _ := json.MarshalIndent(report, "", "  ")
	fmt.Println(string(data))
}

func loadSections(ctx context.Context, c *source.Client, key string) (sections, error) {
	params := url.Values{"provider": {key}, "lang": {"pt-PT"}, "target_lang": {"pt-PT"}}
	body, err := c.FetchJSON(ctx, c.Base+"/home/providers/sections?"+params.Encode())
	var data sections
	if err == nil {
		err = json.Unmarshal([]byte(body), &data)
	}
	return data, err
}

func auditProvider(ctx context.Context, c *source.Client, media *mediafetch.Client, p provider) result {
	r := result{Provider: p.Key, Label: p.Label, State: "unavailable"}
	data, err := loadSections(ctx, c, p.Key)
	if err != nil || !data.OK {
		r.Issues = []string{"public provider catalog unavailable"}
		return r
	}
	items := []item{}
	seen := map[string]bool{}
	for _, s := range data.Sections {
		for _, i := range s.Items {
			if source.SourceURL(i.Watch) && !seen[i.Watch] {
				items = append(items, i)
				seen[i.Watch] = true
			}
		}
	}
	if len(items) == 0 {
		r.State = "no_public_titles"
		return r
	}
	selected := items[0]
	for _, i := range items {
		if !strings.Contains(strings.ToLower(i.Title), "dubl") && !strings.Contains(strings.ToLower(i.Title), "dubb") && !strings.Contains(strings.ToLower(i.Title), "dobl") {
			selected = i
			break
		}
	}
	r.Title = selected.Title
	html, err := c.Fetch(ctx, selected.Watch)
	if err != nil {
		r.Issues = []string{"public title detail unavailable"}
		return r
	}
	auditDetail(ctx, c, media, html, &r, false)
	return r
}
