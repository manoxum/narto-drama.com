package source

import (
	"encoding/json"
	"github.com/PuerkitoBio/goquery"
	"math"
	"narto.studio/backend/internal/catalog"
	"regexp"
	"strconv"
	"strings"
)

var titleYear = regexp.MustCompile(`\(((?:19|20)[0-9]{2})\)\s*$`)
var dubbedLabel = regexp.MustCompile(`(?i)^\s*\((dubbing|dublado|dublada|doblado|doblada|dobrado|dubbed)\)`)

func metadata(node *goquery.Selection, title string) catalog.Metadata {
	m := catalog.Metadata{}
	year := node.AttrOr("data-year", "")
	if year == "" {
		if v := titleYear.FindStringSubmatch(title); len(v) == 2 {
			year = v[1]
		}
	}
	setYear := func(raw string) {
		if v, e := strconv.Atoi(raw); e == nil && v >= 1900 && v <= 2100 {
			m.Year = &v
		}
	}
	setYear(year)
	audio := strings.ToLower(node.AttrOr("data-audio", ""))
	switch audio {
	case "dubbed", "subtitled", "original":
		m.Audio = audio
	}
	if m.Audio == "" && dubbedLabel.MatchString(title) {
		m.Audio = "dubbed"
	}
	status := strings.ToLower(node.AttrOr("data-status", strings.TrimSpace(node.Find(".status-badge").First().Text())))
	m.Status = releaseStatus(status)
	if v, e := strconv.ParseInt(node.AttrOr("data-views", ""), 10, 64); e == nil && v >= 0 {
		m.Views = &v
	}
	if v, e := strconv.ParseFloat(node.AttrOr("data-popularity", ""), 64); e == nil && v >= 0 && !math.IsInf(v, 0) && !math.IsNaN(v) {
		m.Popularity = &v
	}
	node.Find(`script[type="application/ld+json"]`).Each(func(_ int, s *goquery.Selection) {
		var v struct {
			Type   string `json:"@type"`
			Name   string `json:"name"`
			Date   string `json:"datePublished"`
			Status string `json:"creativeWorkStatus"`
			Rating struct {
				Count *float64 `json:"ratingCount"`
			} `json:"aggregateRating"`
			Stats []struct {
				Type  string `json:"interactionType"`
				Count *int64 `json:"userInteractionCount"`
			} `json:"interactionStatistic"`
		}
		if json.Unmarshal([]byte(s.Text()), &v) != nil || v.Type != "TVSeries" {
			return
		}
		if m.Year == nil {
			if len(v.Date) >= 4 {
				setYear(v.Date[:4])
			}
			if m.Year == nil {
				if y := titleYear.FindStringSubmatch(v.Name); len(y) == 2 {
					setYear(y[1])
				}
			}
		}
		if state := releaseStatus(v.Status); state != "" {
			m.Status = state
		}
		if v.Rating.Count != nil && *v.Rating.Count >= 0 {
			m.Popularity = v.Rating.Count
		}
		for _, stat := range v.Stats {
			if strings.HasSuffix(stat.Type, "WatchAction") && stat.Count != nil && *stat.Count >= 0 {
				m.Views = stat.Count
			}
		}
	})
	return m
}
func releaseStatus(raw string) string {
	switch strings.ToLower(strings.TrimSpace(raw)) {
	case "completed", "complete", "completo", "concluído", "concluido", "finalizado", "ended":
		return "completed"
	case "ongoing", "em lançamento", "em lancamento", "em andamento", "releasing":
		return "ongoing"
	}
	return ""
}

func metadataFromTitle(title string) catalog.Metadata {
	doc, _ := goquery.NewDocumentFromReader(strings.NewReader("<article></article>"))
	return metadata(doc.Selection, title)
}
