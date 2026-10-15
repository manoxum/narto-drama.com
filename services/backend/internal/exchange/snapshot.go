package exchange

import (
	"context"
	"github.com/jackc/pgx/v5"
)

func snapshot(ctx context.Context, tx pgx.Tx, profile int64) (Snapshot, error) {
	v := Snapshot{Progress: []Progress{}, Follows: []Follow{}}
	rows, err := tx.Query(ctx, `SELECT s.slug,s.title,e.number,w.position_seconds,w.duration_seconds,w.completed,w.updated_at FROM watch_progress w JOIN episodes e ON e.id=w.episode_id JOIN series s ON s.id=e.series_id WHERE w.profile_id=$1 ORDER BY w.id LIMIT 5001`, profile)
	if err != nil {
		return v, err
	}
	for rows.Next() {
		var p Progress
		if err = rows.Scan(&p.Slug, &p.Title.Title, &p.Episode, &p.Position, &p.Duration, &p.Completed, &p.ObservedAt); err != nil {
			rows.Close()
			return v, err
		}
		v.Progress = append(v.Progress, p)
	}
	err = rows.Err()
	rows.Close()
	if err != nil {
		return v, err
	}
	if len(v.Progress) > 5000 {
		return v, ErrInvalid
	}
	rows, err = tx.Query(ctx, `SELECT s.slug,s.title,l.followed,l.updated_at FROM library_entries l JOIN series s ON s.id=l.series_id WHERE l.profile_id=$1 ORDER BY l.id LIMIT 5001`, profile)
	if err != nil {
		return v, err
	}
	defer rows.Close()
	for rows.Next() {
		var f Follow
		if err = rows.Scan(&f.Slug, &f.Title.Title, &f.Followed, &f.ObservedAt); err != nil {
			return v, err
		}
		v.Follows = append(v.Follows, f)
	}
	if len(v.Follows) > 5000 {
		return v, ErrInvalid
	}
	return v, rows.Err()
}
