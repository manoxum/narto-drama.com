package catalog

import (
	"context"
	"github.com/jackc/pgx/v5"
)

func seriesTargets(v *Series) []any {
	return []any{&v.SID, &v.UID, &v.Slug, &v.Title, &v.Synopsis, &v.Poster, &v.Tags, &v.EpisodeCount, &v.SourceURL, &v.RefreshedAt, &v.Year, &v.Audio, &v.Status, &v.Views, &v.Popularity, &v.DiscoveredAt, &v.MetadataVersion}
}
func scanRanked(row pgx.Row) (Series, error) {
	var v Series
	var score float64
	targets := append(seriesTargets(&v), &score)
	err := row.Scan(targets...)
	v.MatchScore = &score
	return v, err
}
func (s *Store) NormalizeQuery(ctx context.Context, q string) (string, error) {
	var normalized string
	err := s.db().QueryRow(ctx, "SELECT normalize_search($1)", q).Scan(&normalized)
	return normalized, err
}

const rankingCTE = `WITH params AS (SELECT normalize_search($1) AS query),
 tokens AS (SELECT unnest(search_tokens(query)) AS token FROM params),
 candidates AS (
 SELECT s.id FROM tokens t JOIN series s ON s.search_title % t.token OR t.token <% s.search_title OR t.token <% s.search_synopsis
 UNION SELECT s.id FROM series s,params p WHERE cardinality(search_tokens(p.query))=0 AND s.search_title LIKE '%'||p.query||'%'
 ), ranked AS (
 SELECT s.id,search_relevance(s.search_title,s.search_synopsis,p.query) AS score FROM series s JOIN candidates c ON c.id=s.id CROSS JOIN params p
 WHERE ` + filterSQL + `
 ) `

func (s *Store) ranked(ctx context.Context, f Filter) (Page, error) {
	p := Page{Items: []Series{}, Page: f.Page, PageSize: f.Size}
	if err := s.db().QueryRow(ctx, rankingCTE+"SELECT count(*) FROM ranked WHERE score>=0.03", f.args()...).Scan(&p.Total); err != nil {
		return p, err
	}
	rows, err := s.db().Query(ctx, rankingCTE+"SELECT "+seriesColumns+",r.score FROM ranked r JOIN series s ON s.id=r.id WHERE r.score>=0.03 ORDER BY "+orderBy(f, true)+" LIMIT $7 OFFSET $8", append(f.args(), f.Size, (f.Page-1)*f.Size)...)
	if err != nil {
		return p, err
	}
	defer rows.Close()
	for rows.Next() {
		v, err := scanRanked(rows)
		if err != nil {
			return p, err
		}
		p.Items = append(p.Items, v)
	}
	return p, rows.Err()
}
