package exchange

import (
	"context"
	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
	"narto.studio/backend/internal/library"
	"strconv"
)

type Store struct{ Pool *pgxpool.Pool }

func (s *Store) Merge(ctx context.Context, profile int64, input Snapshot) (Snapshot, error) {
	if !Valid(input) {
		return Snapshot{}, ErrInvalid
	}
	tx, err := s.Pool.Begin(ctx)
	if err != nil {
		return Snapshot{}, err
	}
	defer tx.Rollback(ctx)
	if _, err = tx.Exec(ctx, "SELECT pg_advisory_xact_lock($1)", profile); err != nil {
		return Snapshot{}, err
	}
	for _, v := range input.Follows {
		series, err := ensureTitle(ctx, tx, v.Title)
		if err != nil {
			return Snapshot{}, err
		}
		sid, err := library.Token()
		if err != nil {
			return Snapshot{}, err
		}
		_, err = tx.Exec(ctx, `INSERT INTO library_entries(sid,profile_id,series_id,followed,updated_at) VALUES($1,$2,$3,$4,$5) ON CONFLICT(profile_id,series_id) DO UPDATE SET followed=excluded.followed,updated_at=excluded.updated_at WHERE library_entries.updated_at<excluded.updated_at`, "list:"+sid, profile, series, v.Followed, v.ObservedAt)
		if err != nil {
			return Snapshot{}, err
		}
	}
	for _, v := range input.Progress {
		series, err := ensureTitle(ctx, tx, v.Title)
		if err != nil {
			return Snapshot{}, err
		}
		episode, err := ensureEpisode(ctx, tx, series, v)
		if err != nil {
			return Snapshot{}, err
		}
		sid, err := library.Token()
		if err != nil {
			return Snapshot{}, err
		}
		_, err = tx.Exec(ctx, `INSERT INTO watch_progress(sid,profile_id,episode_id,position_seconds,duration_seconds,completed,updated_at) VALUES($1,$2,$3,$4,$5,$6,$7) ON CONFLICT(profile_id,episode_id) DO UPDATE SET position_seconds=excluded.position_seconds,duration_seconds=excluded.duration_seconds,completed=excluded.completed,updated_at=excluded.updated_at WHERE watch_progress.updated_at<excluded.updated_at`, "progress:"+sid, profile, episode, v.Position, v.Duration, v.Completed || v.Position/v.Duration >= 0.95, v.ObservedAt)
		if err != nil {
			return Snapshot{}, err
		}
	}
	output, err := snapshot(ctx, tx, profile)
	if err != nil {
		return Snapshot{}, err
	}
	return output, tx.Commit(ctx)
}
func ensureTitle(ctx context.Context, tx pgx.Tx, v Title) (int64, error) {
	var id int64
	err := tx.QueryRow(ctx, `INSERT INTO series(sid,slug,title,source_url) VALUES($1,$2,$3,$4) ON CONFLICT(slug) DO UPDATE SET slug=excluded.slug RETURNING id`, "series:"+v.Slug, v.Slug, v.Title, "https://edge.narto-drama.com/detail/watch/"+v.Slug+"/1?lang=pt-PT").Scan(&id)
	return id, err
}
func ensureEpisode(ctx context.Context, tx pgx.Tx, series int64, v Progress) (int64, error) {
	var id int64
	n := strconv.Itoa(v.Episode)
	err := tx.QueryRow(ctx, `INSERT INTO episodes(sid,series_id,number,title,source_url) VALUES($1,$2,$3,$4,$5) ON CONFLICT(series_id,number) DO UPDATE SET number=excluded.number RETURNING id`, "episode:"+v.Slug+":"+n, series, v.Episode, "Episódio "+n, "https://edge.narto-drama.com/detail/watch/"+v.Slug+"/"+n+"?lang=pt-PT").Scan(&id)
	return id, err
}
