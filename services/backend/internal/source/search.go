package source

import (
	"context"
	"encoding/json"
	"errors"
	"narto.studio/backend/internal/catalog"
	"net/url"
	"strings"
)

var ErrPartialSearch = errors.New("source search incomplete")

type searchItem struct {
	Title       string   `json:"title"`
	Description string   `json:"description"`
	URL         string   `json:"url"`
	Poster      string   `json:"poster_url"`
	Tags        []string `json:"tags"`
}

func (c *Client) Search(ctx context.Context, query string) ([]catalog.Series, error) {
	params := url.Values{"q": {query}, "limit": {"50"}, "lang": {"pt-PT"}}
	body, err := c.fetch(ctx, c.Base+"/search?"+params.Encode(), "application/json")
	if err != nil {
		return nil, err
	}
	return ParseSearch(body, c.Base)
}

func ParseSearch(body, base string) ([]catalog.Series, error) {
	var response struct {
		OK     bool              `json:"ok"`
		Items  []searchItem      `json:"items"`
		Failed []json.RawMessage `json:"failed_providers"`
	}
	if json.Unmarshal([]byte(body), &response) != nil || !response.OK || len(response.Items) > 100 {
		return nil, errors.New("invalid source search response")
	}
	origin, err := url.Parse(base)
	if err != nil {
		return nil, err
	}
	items := []catalog.Series{}
	seen := map[string]bool{}
	for _, v := range response.Items {
		u, err := url.Parse(v.URL)
		if err != nil {
			continue
		}
		u = origin.ResolveReference(u)
		matches := slugPattern.FindStringSubmatch(u.Path)
		if len(matches) != 2 || !SourceURL(u.String()) || strings.TrimSpace(v.Title) == "" {
			continue
		}
		slug := matches[1]
		if seen[slug] {
			continue
		}
		seen[slug] = true
		poster := ""
		if p, err := url.Parse(v.Poster); err == nil && v.Poster != "" {
			p = origin.ResolveReference(p)
			if p.Scheme == "https" && p.User == nil {
				poster = p.String()
			}
		}
		tags := v.Tags
		if tags == nil {
			tags = []string{}
		}
		items = append(items, catalog.Series{Metadata: metadataFromTitle(strings.TrimSpace(v.Title)), SID: "series:" + slug, Slug: slug, Title: strings.TrimSpace(v.Title), Synopsis: v.Description, Poster: poster, Tags: tags, SourceURL: u.String()})
	}
	if len(response.Failed) > 0 {
		return items, ErrPartialSearch
	}
	return items, nil
}
