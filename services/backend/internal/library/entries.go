package library

import (
	"context"
	"errors"
	"math"
	"narto.studio/backend/internal/catalog"
	"time"
)

type Entry struct {
	Series        catalog.Series `json:"series"`
	Followed      bool           `json:"followed"`
	EpisodeSID    string         `json:"episode_sid"`
	EpisodeNumber int            `json:"episode_number"`
	Position      float64        `json:"position"`
	Duration      float64        `json:"duration"`
	Completed     bool           `json:"completed"`
	UpdatedAt     time.Time      `json:"updated_at"`
}

type Progress struct {
	Position   float64   `json:"position"`
	Duration   float64   `json:"duration"`
	Completed  bool      `json:"completed"`
	ObservedAt time.Time `json:"observed_at"`
}

func ValidProgress(v Progress) bool {
	return !math.IsNaN(v.Position) && !math.IsInf(v.Position, 0) && !math.IsNaN(v.Duration) && !math.IsInf(v.Duration, 0) && v.Position >= 0 && v.Duration > 0 && v.Duration <= 86400 && v.Position <= v.Duration && v.Position <= 86400 && !v.ObservedAt.After(time.Now().Add(5*time.Minute))
}

func (s *Store) Follow(ctx context.Context, profile int64, key string, follow bool) error {
	id, err := s.Catalog.ResolveSeries(ctx, key)
	if err != nil {
		return err
	}
	sid, err := Token()
	if err != nil {
		return err
	}
	_, err = s.Catalog.Pool.Exec(ctx, `INSERT INTO library_entries(sid,profile_id,series_id,followed) VALUES($1,$2,$3,$4)
 ON CONFLICT(profile_id,series_id) DO UPDATE SET followed=excluded.followed,updated_at=now()`, "list:"+sid, profile, id, follow)
	return err
}

func (s *Store) SaveProgress(ctx context.Context, profile int64, key string, v Progress) error {
	if !ValidProgress(v) {
		return errors.New("invalid watch progress")
	}
	if v.ObservedAt.IsZero() {
		v.ObservedAt = time.Now()
	}
	id, err := s.Catalog.ResolveEpisode(ctx, key)
	if err != nil {
		return err
	}
	sid, err := Token()
	if err != nil {
		return err
	}
	_, err = s.Catalog.Pool.Exec(ctx, `INSERT INTO watch_progress(sid,profile_id,episode_id,position_seconds,duration_seconds,completed,updated_at)
 VALUES($1,$2,$3,$4,$5,$6,$7) ON CONFLICT(profile_id,episode_id) DO UPDATE SET
 position_seconds=excluded.position_seconds,duration_seconds=excluded.duration_seconds,completed=excluded.completed,updated_at=excluded.updated_at WHERE watch_progress.updated_at<=excluded.updated_at`,
		"progress:"+sid, profile, id, v.Position, v.Duration, v.Completed || v.Position/v.Duration >= 0.95, v.ObservedAt)
	return err
}

func (s *Store) List(ctx context.Context, profile int64) ([]Entry, error) {
	rows, err := s.Catalog.Pool.Query(ctx, `SELECT s.sid,s.uid::text,s.slug,s.title,s.synopsis,s.poster,s.tags,s.episode_count,s.source_url,s.refreshed_at,s.release_year,s.audio,s.release_status,s.source_views,s.source_popularity,s.discovered_at,
 COALESCE(l.followed,false),COALESCE(p.sid,''),COALESCE(p.number,0),COALESCE(p.position_seconds,0),COALESCE(p.duration_seconds,0),COALESCE(p.completed,false),
 GREATEST(COALESCE(l.updated_at,'epoch'),COALESCE(p.updated_at,'epoch')) AS activity
 FROM series s LEFT JOIN library_entries l ON l.series_id=s.id AND l.profile_id=$1
 LEFT JOIN LATERAL (SELECT e.sid,e.number,w.position_seconds,w.duration_seconds,w.completed,w.updated_at
 FROM watch_progress w JOIN episodes e ON e.id=w.episode_id WHERE w.profile_id=$1 AND e.series_id=s.id ORDER BY w.updated_at DESC LIMIT 1) p ON true
 WHERE COALESCE(l.followed,false) OR p.sid IS NOT NULL ORDER BY activity DESC`, profile)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	items := []Entry{}
	for rows.Next() {
		var v Entry
		err = rows.Scan(&v.Series.SID, &v.Series.UID, &v.Series.Slug, &v.Series.Title, &v.Series.Synopsis, &v.Series.Poster, &v.Series.Tags, &v.Series.EpisodeCount, &v.Series.SourceURL, &v.Series.RefreshedAt, &v.Series.Year, &v.Series.Audio, &v.Series.Status, &v.Series.Views, &v.Series.Popularity, &v.Series.DiscoveredAt,
			&v.Followed, &v.EpisodeSID, &v.EpisodeNumber, &v.Position, &v.Duration, &v.Completed, &v.UpdatedAt)
		if err != nil {
			return nil, err
		}
		items = append(items, v)
	}
	return items, rows.Err()
}
