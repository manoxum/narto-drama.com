package main

import (
	"bytes"
	"context"
	"github.com/PuerkitoBio/goquery"
	"narto.studio/backend/internal/catalog"
	"narto.studio/backend/internal/mediafetch"
	"narto.studio/backend/internal/source"
	"net/url"
	"strings"
	"time"
)

func auditDetail(ctx context.Context, c *source.Client, media *mediafetch.Client, html string, r *result, all bool) {
	doc, err := goquery.NewDocumentFromReader(strings.NewReader(html))
	if err != nil {
		return
	}
	if r.Title == "" {
		r.Title = strings.TrimSpace(doc.Find("h1.movie-title").Text())
	}
	canonical, _ := doc.Find(`link[rel="canonical"]`).Attr("href")
	u, _ := url.Parse(canonical)
	if u != nil {
		parts := strings.Split(strings.Trim(u.Path, "/"), "/")
		if len(parts) >= 3 && parts[0] == "detail" && parts[1] == "watch" {
			r.Slug = parts[2]
		}
	}
	if r.Slug == "" {
		r.Issues = []string{"title has no unified public episode route"}
		return
	}
	if !strings.Contains(html, "episodeItemsRaw") {
		html, err = c.Fetch(ctx, c.Base+"/detail/watch/"+r.Slug+"/1?lang=pt-PT")
		if err != nil {
			r.Issues = []string{"public episode detail unavailable"}
			return
		}
	}
	d, err := source.ParseDetail(html, catalog.Series{Slug: r.Slug}, c.MediaHosts)
	if err != nil {
		r.Issues = []string{"source episode contract unavailable"}
		return
	}
	r.Episodes = len(d.Episodes)
	for _, e := range d.Episodes {
		if e.SubtitleURL != "" {
			r.Advertised++
		}
	}
	if len(d.Episodes) == 0 {
		r.State = "no_public_episodes"
		return
	}
	checked := map[int]bool{}
	episodes := []catalog.Episode{d.Episodes[0], d.Episodes[len(d.Episodes)/2], d.Episodes[len(d.Episodes)-1]}
	if all {
		episodes = d.Episodes
	}
	for _, e := range episodes {
		if checked[e.Number] {
			continue
		}
		checked[e.Number] = true
		fresh, err := c.RefreshEpisode(ctx, r.Slug, e.Number)
		if err != nil {
			r.Issues = append(r.Issues, "public episode renewal unavailable")
			continue
		}
		r.Checked++
		if fresh.SubtitleURL == "" {
			r.Absent++
			continue
		}
		run, stop := context.WithTimeout(ctx, 12*time.Second)
		body, err := media.Get(run, fresh.SubtitleURL, 2<<20)
		stop()
		if err != nil {
			r.Issues = append(r.Issues, "announced subtitle could not be fetched")
			continue
		}
		body = bytes.TrimPrefix(bytes.TrimSpace(body), []byte{0xef, 0xbb, 0xbf})
		if !bytes.HasPrefix(body, []byte("WEBVTT")) || !bytes.Contains(body, []byte("-->")) {
			r.Issues = append(r.Issues, "announced subtitle is not WebVTT with cues")
			continue
		}
		r.Loaded++
	}
	r.State = "verified"
	if len(r.Issues) > 0 {
		r.State = "partial"
	} else if r.Loaded == 0 {
		r.State = "no_subtitles_announced"
	}
}
