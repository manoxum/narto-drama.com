package catalog

import (
	"context"
	"github.com/jackc/pgx/v5"
)

const seriesColumns = `s.sid,s.uid::text,s.slug,s.title,s.synopsis,s.poster,s.tags,s.episode_count,s.source_url,s.refreshed_at,s.release_year,s.audio,s.release_status,s.source_views,s.source_popularity,s.discovered_at,s.metadata_version`

func scanSeries(row pgx.Row) (Series, error) {
	var v Series
	err := row.Scan(seriesTargets(&v)...)
	return v, err
}

func (s *Store) List(ctx context.Context, f Filter) (Page, error) {
	if err := f.Validate(); err != nil {
		return Page{}, err
	}
	if f.Page < 1 {
		f.Page = 1
	}
	if f.Size < 1 || f.Size > 48 {
		f.Size = 24
	}
	normalized, err := s.NormalizeQuery(ctx, f.Query)
	if err != nil {
		return Page{}, err
	}
	f.Query = normalized
	if normalized != "" {
		return s.ranked(ctx, f)
	}
	p := Page{Items: []Series{}, Page: f.Page, PageSize: f.Size}
	where := " WHERE $1::text='' AND " + filterSQL
	args := f.args()
	if err := s.db().QueryRow(ctx, "SELECT count(*) FROM series s"+where, args...).Scan(&p.Total); err != nil {
		return p, err
	}
	args = append(args, f.Size, (f.Page-1)*f.Size)
	rows, err := s.db().Query(ctx, "SELECT "+seriesColumns+" FROM series s"+where+" ORDER BY "+orderBy(f, false)+" LIMIT $7 OFFSET $8", args...)
	if err != nil {
		return p, err
	}
	defer rows.Close()
	for rows.Next() {
		v, err := scanSeries(rows)
		if err != nil {
			return p, err
		}
		p.Items = append(p.Items, v)
	}
	return p, rows.Err()
}

func (s *Store) Detail(ctx context.Context, key string) (Detail, error) {
	id, err := s.ResolveSeries(ctx, key)
	if err != nil {
		return Detail{}, err
	}
	d := Detail{Episodes: []Episode{}}
	err = s.db().QueryRow(ctx, "SELECT "+seriesColumns+",s.media_policy FROM series s WHERE s.id=$1", id).
		Scan(append(seriesTargets(&d.Series), &d.MediaPolicy)...)
	if err != nil {
		return Detail{}, err
	}
	rows, err := s.db().Query(ctx, `SELECT sid,uid::text,number,title,source_url,playable FROM episodes WHERE series_id=$1 ORDER BY number`, id)
	if err != nil {
		return d, err
	}
	defer rows.Close()
	for rows.Next() {
		var e Episode
		if err = rows.Scan(&e.SID, &e.UID, &e.Number, &e.Title, &e.SourceURL, &e.Playable); err != nil {
			return d, err
		}
		d.Episodes = append(d.Episodes, e)
	}
	return d, rows.Err()
}

func (s *Store) Tags(ctx context.Context) ([]string, error) {
	tags := []string{}
	rows, err := s.db().Query(ctx, `SELECT DISTINCT unnest(tags) AS tag FROM series ORDER BY tag`)
	if err != nil {
		return tags, err
	}
	defer rows.Close()
	for rows.Next() {
		var tag string
		if err = rows.Scan(&tag); err != nil {
			return tags, err
		}
		tags = append(tags, tag)
	}
	return tags, rows.Err()
}
