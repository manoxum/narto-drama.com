package library

import (
	"context"
)

// Query uses the catalog's relevance function while retaining device isolation.
func (s *Store) Query(ctx context.Context, profile int64, query string) ([]Entry, error) {
	items, err := s.List(ctx, profile)
	if err != nil {
		return nil, err
	}
	if query == "" {
		return items, nil
	}
	normalized, err := s.Catalog.NormalizeQuery(ctx, query)
	if err != nil {
		return nil, err
	}
	if normalized == "" {
		return items, nil
	}
	byKey := map[string]Entry{}
	for _, v := range items {
		byKey[v.Series.SID] = v
	}
	rows, err := s.Catalog.Pool.Query(ctx, `SELECT s.sid,search_relevance(s.search_title,s.search_synopsis,$2) AS score FROM series s
 WHERE (EXISTS(SELECT 1 FROM library_entries l WHERE l.series_id=s.id AND l.profile_id=$1 AND l.followed)
 OR EXISTS(SELECT 1 FROM watch_progress w JOIN episodes e ON e.id=w.episode_id WHERE e.series_id=s.id AND w.profile_id=$1)) AND (EXISTS(SELECT 1 FROM unnest(search_tokens($2)) t WHERE s.search_title % t OR t <% s.search_title OR t <% s.search_synopsis)
 OR (cardinality(search_tokens($2))=0 AND strpos(s.search_title,$2)>0)) ORDER BY score DESC,length(s.search_title),s.id`, profile, normalized)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	matches := []Entry{}
	for rows.Next() {
		var key string
		var score float64
		if err = rows.Scan(&key, &score); err != nil {
			return nil, err
		}
		v := byKey[key]
		v.Series.MatchScore = &score
		matches = append(matches, v)
	}
	return matches, rows.Err()
}
