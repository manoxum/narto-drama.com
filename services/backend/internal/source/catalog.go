package source

import (
	"errors"
	"github.com/PuerkitoBio/goquery"
	"narto.studio/backend/internal/catalog"
	"net/url"
	"regexp"
	"strconv"
	"strings"
)

var slugPattern = regexp.MustCompile(`^/detail/watch/([a-z0-9-]+)/?$`)
var numberPattern = regexp.MustCompile(`\d+`)

func ParseCatalog(html, base string) ([]catalog.Series, string, error) {
	doc, err := goquery.NewDocumentFromReader(strings.NewReader(html))
	if err != nil {
		return nil, "", err
	}
	items := []catalog.Series{}
	doc.Find("article.card").Each(func(_ int, card *goquery.Selection) {
		raw, _ := card.Find("a.card-link-overlay").Attr("href")
		u, err := url.Parse(raw)
		if err != nil {
			return
		}
		origin, _ := url.Parse(base)
		u = origin.ResolveReference(u)
		matches := slugPattern.FindStringSubmatch(u.Path)
		if len(matches) != 2 || !SourceURL(u.String()) {
			return
		}
		title := strings.TrimSpace(card.Find("h3.title").Text())
		if title == "" {
			return
		}
		tags := []string{}
		card.Find(".movie-tag, .movie-genre").Each(func(_ int, t *goquery.Selection) {
			v := strings.TrimPrefix(strings.TrimSpace(t.Text()), "#")
			if v != "" {
				tags = append(tags, v)
			}
		})
		poster, _ := card.Find("img.poster").Attr("src")
		count, _ := strconv.Atoi(numberPattern.FindString(card.Find(".episode-badge").Text()))
		slug := matches[1]
		items = append(items, catalog.Series{Metadata: metadata(card, title), SID: "series:" + slug, Slug: slug, Title: title, Poster: poster, Tags: tags, EpisodeCount: count, SourceURL: u.String()})
	})
	if len(items) == 0 {
		return nil, "", errors.New("source catalog markup changed or contains no cards")
	}
	next, _ := doc.Find(`link[rel="next"]`).Attr("href")
	if next != "" {
		origin, _ := url.Parse(base)
		u, err := url.Parse(next)
		if err != nil {
			return nil, "", err
		}
		next = origin.ResolveReference(u).String()
		if !SourceURL(next) {
			return nil, "", errors.New("pagination host denied")
		}
	}
	return items, next, nil
}
