package catalog

import (
	"context"
	"time"
)

func (s *Store) Discover(ctx context.Context, items []Series) error {
	tx, err := s.db().Begin(ctx)
	if err != nil {
		return err
	}
	defer tx.Rollback(ctx) //nolint:errcheck
	for _, v := range items {
		_, err = tx.Exec(ctx, `INSERT INTO series(sid,slug,title,poster,tags,episode_count,source_url,synopsis,release_year,audio,release_status,source_views,source_popularity)
   VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13) ON CONFLICT(slug) DO UPDATE SET
   title=excluded.title,poster=CASE WHEN excluded.poster='' THEN series.poster ELSE excluded.poster END,
 tags=CASE WHEN cardinality(excluded.tags)=0 THEN series.tags ELSE excluded.tags END,
 release_year=COALESCE(excluded.release_year,series.release_year),audio=COALESCE(NULLIF(excluded.audio,''),series.audio),
 release_status=COALESCE(NULLIF(excluded.release_status,''),series.release_status),
 source_views=COALESCE(excluded.source_views,series.source_views),source_popularity=COALESCE(excluded.source_popularity,series.source_popularity),
 synopsis=CASE WHEN series.synopsis='' THEN excluded.synopsis ELSE series.synopsis END,
   episode_count=GREATEST(series.episode_count,excluded.episode_count),source_url=excluded.source_url`,
			v.SID, v.Slug, v.Title, v.Poster, v.Tags, v.EpisodeCount, v.SourceURL, v.Synopsis, v.Year, v.Audio, v.Status, v.Views, v.Popularity)
		if err != nil {
			return err
		}
	}
	return tx.Commit(ctx)
}

func (s *Store) SaveDetail(ctx context.Context, id int64, d Detail) error {
	tx, err := s.db().Begin(ctx)
	if err != nil {
		return err
	}
	defer tx.Rollback(ctx) //nolint:errcheck
	_, err = tx.Exec(ctx, `UPDATE series SET metadata_version=1,synopsis=$2,refreshed_at=now(),media_refreshed_at=now(),media_policy=$4,
 episode_count=GREATEST(episode_count,$3),release_year=COALESCE($5,release_year),audio=COALESCE(NULLIF($6,''),audio),
 release_status=COALESCE(NULLIF($7,''),release_status),source_views=COALESCE($8,source_views),source_popularity=COALESCE($9,source_popularity) WHERE id=$1`, id, d.Synopsis, len(d.Episodes), d.MediaPolicy, d.Year, d.Audio, d.Status, d.Views, d.Popularity)
	if err != nil {
		return err
	}
	for _, e := range d.Episodes {
		_, err = tx.Exec(ctx, `INSERT INTO episodes(sid,series_id,number,title,source_url,playable,media_url,subtitle_url,hls)
  VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9) ON CONFLICT(series_id,number) DO UPDATE SET
  title=excluded.title,source_url=excluded.source_url,playable=excluded.playable,
  media_url=excluded.media_url,subtitle_url=excluded.subtitle_url,hls=excluded.hls,
  stream_refreshed_at=NULL,stream_policy=''`,
			e.SID, id, e.Number, e.Title, e.SourceURL, e.Playable, e.MediaURL, e.SubtitleURL, e.HLS)
		if err != nil {
			return err
		}
	}
	return tx.Commit(ctx)
}

func (s *Store) Due(ctx context.Context, ttl time.Duration, limit int) ([]Series, error) {
	rows, err := s.db().Query(ctx, "SELECT "+seriesColumns+` FROM series s WHERE metadata_version<1 OR refreshed_at IS NULL OR refreshed_at < $1 ORDER BY refreshed_at NULLS FIRST,s.id LIMIT $2`, time.Now().Add(-ttl), limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	items := []Series{}
	for rows.Next() {
		v, err := scanSeries(rows)
		if err != nil {
			return nil, err
		}
		items = append(items, v)
	}
	return items, rows.Err()
}
