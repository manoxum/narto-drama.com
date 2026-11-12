package playback

import (
	"context"
	"errors"
	"narto.studio/backend/internal/catalog"
	"narto.studio/backend/internal/source"
	"strings"
	"time"
)

var ErrUnavailable = errors.New("Vídeo indisponível nesta fonte. Tente outro episódio ou abra a página original.")

type Service struct {
	Store *catalog.Store
	Sync  *source.Syncer
	TTL   time.Duration
}
type Stream struct {
	URL       string    `json:"url"`
	Subtitle  string    `json:"subtitle"`
	HLS       bool      `json:"hls"`
	ExpiresAt time.Time `json:"expires_at"`
}

func (s *Service) Resolve(ctx context.Context, key string, force bool) (Stream, error) {
	id, err := s.Store.ResolveEpisode(ctx, key)
	if err != nil {
		return Stream{}, err
	}
	conn, err := s.Store.Pool.Acquire(ctx)
	if err != nil {
		return Stream{}, err
	}
	defer conn.Release()
	if _, err = conn.Exec(ctx, "SELECT pg_advisory_lock($1)", id+12000000); err != nil {
		return Stream{}, err
	}
	defer conn.Exec(context.Background(), "SELECT pg_advisory_unlock($1)", id+12000000) //nolint:errcheck
	ttl := s.TTL
	if force {
		ttl = time.Minute
	}
	policy := source.MediaPolicy(s.Sync.Client.MediaHosts)
	var v Stream
	var slug string
	var number int
	var playable, fresh bool
	var refreshed time.Time
	err = conn.QueryRow(ctx, `SELECT s.slug,e.number,e.media_url,e.subtitle_url,e.hls,e.playable,
 COALESCE(e.stream_refreshed_at,s.media_refreshed_at,now()),
 COALESCE(e.stream_refreshed_at > $2 AND e.stream_policy=$3,false)
 FROM episodes e JOIN series s ON s.id=e.series_id WHERE e.id=$1`, id, time.Now().Add(-ttl), policy).
		Scan(&slug, &number, &v.URL, &v.Subtitle, &v.HLS, &playable, &refreshed, &fresh)
	if err != nil {
		return v, err
	}
	v.HLS = v.HLS || source.HLSMedia(v.URL)
	if fresh && !playable {
		return Stream{}, ErrUnavailable
	}
	if fresh && playable && source.MediaURL(v.URL, s.Sync.Client.MediaHosts) {
		v.ExpiresAt = refreshed.Add(s.TTL)
		return v, nil
	}
	episode, renewErr := s.Sync.Client.RefreshEpisode(ctx, slug, number)
	if renewErr != nil {
		// Existing public CDN streams remain usable during a renewal outage; protected
		// source proxy tickets cannot be substituted for a fresh provider resource.
		if playable && source.MediaURL(v.URL, s.Sync.Client.MediaHosts) && !strings.Contains(v.URL, "/e/p/") {
			v.ExpiresAt = time.Now().Add(time.Minute)
			return v, nil
		}
		return Stream{}, errors.New("Não foi possível renovar este episódio na fonte. Tenta novamente.")
	}
	if !episode.Playable {
		return Stream{}, ErrUnavailable
	}
	_, err = conn.Exec(ctx, `UPDATE episodes SET media_url=$2,subtitle_url=$3,hls=$4,playable=true,
 stream_refreshed_at=now(),stream_policy=$5 WHERE id=$1`, id, episode.MediaURL, episode.SubtitleURL, episode.HLS, policy)
	if err != nil {
		return Stream{}, err
	}
	return Stream{URL: episode.MediaURL, Subtitle: episode.SubtitleURL, HLS: episode.HLS, ExpiresAt: time.Now().Add(s.TTL)}, nil
}
