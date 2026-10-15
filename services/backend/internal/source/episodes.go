package source

import (
	"encoding/json"
	"errors"
	"fmt"
	"github.com/PuerkitoBio/goquery"
	"narto.studio/backend/internal/catalog"
	"regexp"
	"strings"
)

var episodeAssignment = regexp.MustCompile(`\bconst\s+episodeItemsRaw\s*=\s*`)

type rawEpisode struct {
	Number         int    `json:"route_episode_number"`
	Title          string `json:"title"`
	WatchURL       string `json:"watch_url"`
	URL            string `json:"play_url"`
	DirectURL      string `json:"direct_play_url"`
	DirectSubtitle string `json:"direct_subtitle_url"`
	Subtitle       string `json:"subtitle_url"`
	Playable       bool   `json:"is_playable"`
	HLS            bool   `json:"direct_play_is_hls"`
	Audio          string `json:"direct_audio_url"`
	Resolutions    []struct {
		Height int    `json:"resolution"`
		Codec  string `json:"codec"`
		URL    string `json:"stream_url"`
	} `json:"multi_resolutions"`
}

func ParseDetail(html string, series catalog.Series, hosts []string) (catalog.Detail, error) {
	d := catalog.Detail{Series: series, Episodes: []catalog.Episode{}, MediaPolicy: MediaPolicy(hosts)}
	doc, err := goquery.NewDocumentFromReader(strings.NewReader(html))
	if err != nil {
		return d, err
	}
	m := metadata(doc.Selection, strings.TrimSpace(doc.Find("h1.movie-title, h1").First().Text()))
	if m.Year != nil {
		d.Year = m.Year
	}
	if m.Audio != "" {
		d.Audio = m.Audio
	}
	if m.Status != "" {
		d.Status = m.Status
	}
	if m.Views != nil {
		d.Views = m.Views
	}
	if m.Popularity != nil {
		d.Popularity = m.Popularity
	}
	d.Synopsis = strings.TrimSpace(doc.Find(".synopsis-text, .movie-synopsis, .desktop-synopsis, .desktop-intro, .info-intro, .movie-desc").First().Text())
	if d.Synopsis == "" {
		doc.Find(`script[type="application/ld+json"]`).Each(func(_ int, s *goquery.Selection) {
			var v struct {
				Type        string `json:"@type"`
				Description string `json:"description"`
			}
			if json.Unmarshal([]byte(s.Text()), &v) == nil && v.Type == "VideoObject" {
				d.Synopsis = v.Description
			}
		})
	}
	if d.Synopsis == "" {
		d.Synopsis = series.Synopsis
	}
	match := episodeAssignment.FindStringIndex(html)
	if match == nil {
		return d, errors.New("source episode contract changed: episodeItemsRaw missing")
	}
	var raw []rawEpisode
	if err = json.NewDecoder(strings.NewReader(html[match[1]:])).Decode(&raw); err != nil {
		return d, errors.New("invalid source episode JSON")
	}
	if len(raw) == 0 || len(raw) > 5000 {
		return d, errors.New("source episode list empty or exceeds limit")
	}
	seen := map[int]bool{}
	for _, r := range raw {
		if r.Number < 1 || r.Number > 5000 || seen[r.Number] {
			return d, errors.New("invalid or duplicate episode number")
		}
		seen[r.Number] = true
		d.Episodes = append(d.Episodes, parseEpisode(r, series.Slug, hosts))
	}
	return d, nil
}

func parseEpisode(r rawEpisode, slug string, hosts []string) catalog.Episode {
	media := r.URL
	if MediaURL(r.DirectURL, hosts) {
		media = r.DirectURL
	}
	// Progressive H.264 at up to 720p is portable across the web and Android.
	height := 0
	for _, v := range r.Resolutions {
		codec := strings.ToLower(v.Codec)
		if v.Height > height && v.Height <= 720 && (codec == "h264" || codec == "avc") && MediaURL(v.URL, hosts) && strings.Contains(v.URL, ".mp4") {
			media, height = v.URL, v.Height
		}
	}
	// Separate audio / encrypted resources need an upstream-specific player contract.
	if !MediaURL(media, hosts) || strings.Contains(media, ".encrypt.") || r.Audio != "" {
		media = ""
	}
	subtitle := r.Subtitle
	if MediaURL(r.DirectSubtitle, hosts) {
		subtitle = r.DirectSubtitle
	}
	if !MediaURL(subtitle, hosts) {
		subtitle = ""
	}
	watch := r.WatchURL
	if !SourceURL(watch) {
		watch = fmt.Sprintf("https://edge.narto-drama.com/detail/watch/%s/%d?lang=pt-PT", slug, r.Number)
	}
	return catalog.Episode{SID: fmt.Sprintf("episode:%s:%d", slug, r.Number), Number: r.Number, Title: r.Title,
		SourceURL: watch, Playable: r.Playable && media != "", MediaURL: media, SubtitleURL: subtitle, HLS: (height == 0 && r.HLS) || strings.Contains(media, ".m3u8")}
}

func ParseRefreshedEpisode(body, slug string, number int, hosts []string) (catalog.Episode, error) {
	var payload struct {
		OK      bool `json:"ok"`
		Episode int  `json:"episode_number"`
		rawEpisode
	}
	if json.Unmarshal([]byte(body), &payload) != nil || !payload.OK || payload.Episode != number || number < 1 || number > 5000 || len(payload.Resolutions) > 20 {
		return catalog.Episode{}, errors.New("invalid source renewal response")
	}
	payload.Number, payload.Playable = number, true
	return parseEpisode(payload.rawEpisode, slug, hosts), nil
}
