package catalog

import "time"

type Series struct {
	MetadataVersion int `json:"-"`
	Metadata
	DiscoveredAt time.Time  `json:"discovered_at"`
	MatchScore   *float64   `json:"match_score,omitempty"`
	SID          string     `json:"sid"`
	UID          string     `json:"uid"`
	Slug         string     `json:"slug"`
	Title        string     `json:"title"`
	Synopsis     string     `json:"synopsis"`
	Poster       string     `json:"poster"`
	Tags         []string   `json:"tags"`
	EpisodeCount int        `json:"episode_count"`
	SourceURL    string     `json:"source_url"`
	RefreshedAt  *time.Time `json:"refreshed_at"`
}

type Episode struct {
	SID         string `json:"sid"`
	UID         string `json:"uid"`
	Number      int    `json:"number"`
	Title       string `json:"title"`
	SourceURL   string `json:"source_url"`
	Playable    bool   `json:"playable"`
	MediaURL    string `json:"-"`
	SubtitleURL string `json:"-"`
	HLS         bool   `json:"-"`
}

type Detail struct {
	MediaPolicy string `json:"-"`
	Series
	Episodes []Episode `json:"episodes"`
}

type Page struct {
	SourceSearch string   `json:"source_search,omitempty"`
	Items        []Series `json:"items"`
	Total        int      `json:"total"`
	Page         int      `json:"page"`
	PageSize     int      `json:"page_size"`
}

type Filter struct {
	Query, Tag          string
	Genres              []string
	Audio, Status, Sort string
	Year                int
	Page, Size          int
}
