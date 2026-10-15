package source

import (
	"context"
	"fmt"
	"narto.studio/backend/internal/catalog"
	"net/url"
	"time"
)

// RefreshEpisode uses the same public renewal endpoint as the source player.
func (c *Client) RefreshEpisode(ctx context.Context, slug string, number int) (catalog.Episode, error) {
	endpoint := fmt.Sprintf("%s/detail/watch/%s/%d/refresh-source?lang=pt-PT&force=1", c.Base, url.PathEscape(slug), number)
	body, err := c.fetch(ctx, endpoint, "application/json")
	if err != nil {
		return catalog.Episode{}, err
	}
	return ParseRefreshedEpisode(body, slug, number, c.MediaHosts)
}

// Refresh serializes each series across API replicas and the sync worker.
func (s *Syncer) Refresh(ctx context.Context, key string, mediaTTL time.Duration) error {
	id, err := s.Store.ResolveSeries(ctx, key)
	if err != nil {
		return err
	}
	conn, err := s.Store.Pool.Acquire(ctx)
	if err != nil {
		return err
	}
	defer conn.Release()
	_, err = conn.Exec(ctx, "SELECT pg_advisory_lock($1)", id+9000000)
	if err != nil {
		return err
	}
	defer conn.Exec(context.Background(), "SELECT pg_advisory_unlock($1)", id+9000000) //nolint:errcheck
	if mediaTTL > 0 {
		var fresh bool
		err = conn.QueryRow(ctx, `SELECT COALESCE(metadata_version=1 AND media_refreshed_at > $2 AND media_policy=$3,false) FROM series WHERE id=$1`, id, time.Now().Add(-mediaTTL), MediaPolicy(s.Client.MediaHosts)).Scan(&fresh)
		if err != nil {
			return err
		}
		if fresh {
			return nil
		}
	}
	store := s.Store.OnConnection(conn)
	d, err := store.Detail(ctx, key)
	if err != nil {
		return err
	}
	html, err := s.Client.Fetch(ctx, s.Client.Base+"/detail/watch/"+d.Slug+"/1?lang=pt-PT")
	if err != nil {
		return err
	}
	parsed, err := ParseDetail(html, d.Series, s.Client.MediaHosts)
	if err != nil {
		return err
	}
	return store.SaveDetail(ctx, id, parsed)
}
