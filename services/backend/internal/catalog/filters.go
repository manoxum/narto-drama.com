package catalog

import (
	"context"
	"errors"
	"slices"
)

// Unknown source metadata stays nullable; absence never means original audio or completed.
type Metadata struct {
	Year       *int     `json:"year"`
	Audio      string   `json:"audio"`
	Status     string   `json:"status"`
	Views      *int64   `json:"views"`
	Popularity *float64 `json:"popularity"`
}
type Facets struct {
	Genres     []string `json:"genres"`
	Years      []int    `json:"years"`
	Views      bool     `json:"views"`
	Popularity bool     `json:"popularity"`
}

var Sorts = []string{"", "relevance", "recent", "oldest", "popular", "views", "longest", "shortest", "title", "title_desc", "year"}

func (f Filter) Validate() error {
	if f.Page > 100000 || len(f.Query) > 200 || len(f.Tag) > 100 || len(f.Genres) > 20 ||
		!slices.Contains(Sorts, f.Sort) || !slices.Contains([]string{"", "dubbed", "subtitled", "original", "unknown"}, f.Audio) ||
		!slices.Contains([]string{"", "completed", "ongoing", "unknown"}, f.Status) || (f.Year != 0 && f.Year != -1 && (f.Year < 1900 || f.Year > 2100)) {
		return errors.New("invalid catalog filter")
	}
	for _, v := range f.Genres {
		if len(v) == 0 || len(v) > 100 {
			return errors.New("invalid genre")
		}
	}
	return nil
}

// All SQL fragments are constants selected through a whitelist, never user SQL.
func orderBy(f Filter, ranked bool) string {
	stable := ",s.id"
	switch f.Sort {
	case "recent":
		return "s.discovered_at DESC" + stable
	case "oldest":
		return "s.discovered_at" + stable
	case "popular":
		return "s.source_popularity DESC NULLS LAST" + stable
	case "views":
		return "s.source_views DESC NULLS LAST" + stable
	case "longest":
		return "NULLIF(s.episode_count,0) DESC NULLS LAST" + stable
	case "shortest":
		return "NULLIF(s.episode_count,0) ASC NULLS LAST" + stable
	case "title":
		return "s.search_title" + stable
	case "title_desc":
		return "s.search_title DESC" + stable
	case "year":
		return "s.release_year DESC NULLS LAST" + stable
	}
	if ranked {
		return "r.score DESC,length(s.search_title)" + stable
	}
	return "s.discovered_at DESC" + stable
}

const filterSQL = `($2='' OR $2=ANY(s.tags)) AND (cardinality($3::text[])=0 OR s.tags && $3::text[])
 AND ($4='' OR s.audio=$4 OR ($4='unknown' AND s.audio=''))
 AND ($5=0 OR s.release_year=$5 OR ($5=-1 AND s.release_year IS NULL))
 AND ($6='' OR s.release_status=$6 OR ($6='unknown' AND s.release_status=''))`

func (f Filter) args() []any {
	genres := f.Genres
	if genres == nil {
		genres = []string{}
	}
	return []any{f.Query, f.Tag, genres, f.Audio, f.Year, f.Status}
}
func (s *Store) Facets(ctx context.Context) (Facets, error) {
	f := Facets{Genres: []string{}, Years: []int{}}
	tags, err := s.Tags(ctx)
	if err != nil {
		return f, err
	}
	f.Genres = tags
	rows, err := s.db().Query(ctx, "SELECT DISTINCT release_year FROM series WHERE release_year IS NOT NULL ORDER BY release_year DESC")
	if err != nil {
		return f, err
	}
	defer rows.Close()
	for rows.Next() {
		var year int
		if err = rows.Scan(&year); err != nil {
			return f, err
		}
		f.Years = append(f.Years, year)
	}
	if err = rows.Err(); err != nil {
		return f, err
	}
	err = s.db().QueryRow(ctx, "SELECT EXISTS(SELECT 1 FROM series WHERE source_views IS NOT NULL),EXISTS(SELECT 1 FROM series WHERE source_popularity IS NOT NULL)").Scan(&f.Views, &f.Popularity)
	return f, err
}
