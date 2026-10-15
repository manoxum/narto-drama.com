package archivepg

import (
	"context"
	_ "embed"
	"encoding/json"
	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
	"narto.studio/backend/internal/archive"
)

//go:embed schema.sql
var schema string

type Store struct{ Pool *pgxpool.Pool }

func (s *Store) Migrate(ctx context.Context) error {
	tx, err := s.Pool.Begin(ctx)
	if err != nil {
		return err
	}
	defer tx.Rollback(ctx)
	if _, err = tx.Exec(ctx, `SELECT pg_advisory_xact_lock(7100008)`); err != nil {
		return err
	}
	if _, err = tx.Exec(ctx, schema); err != nil {
		return err
	}
	return tx.Commit(ctx)
}

const columns = `a.uid::text,e.sid,a.state,a.main,a.subtitle,a.hls,a.parts,a.bytes,a.expires_at`

func scan(row pgx.Row) (archive.Asset, error) {
	var a archive.Asset
	var data []byte
	err := row.Scan(&a.UID, &a.Episode, &a.State, &a.Main, &a.Subtitle, &a.HLS, &data, &a.Bytes, &a.ExpiresAt)
	if err == nil {
		err = json.Unmarshal(data, &a.Parts)
	}
	return a, err
}
func (s *Store) Lookup(ctx context.Context, key string, asset bool) (archive.Asset, error) {
	condition := `(e.sid=$1 OR e.uid::text=$1)`
	if asset {
		condition = `a.uid::text=$1`
	}
	return scan(s.Pool.QueryRow(ctx, `SELECT `+columns+` FROM media_archives a JOIN episodes e ON e.id=a.episode_id WHERE `+condition, key))
}
func (s *Store) Request(ctx context.Context, key string) (archive.Asset, error) {
	tx, err := s.Pool.Begin(ctx)
	if err != nil {
		return archive.Asset{}, err
	}
	defer tx.Rollback(ctx)
	if _, err = tx.Exec(ctx, `SELECT pg_advisory_xact_lock(7100009)`); err != nil {
		return archive.Asset{}, err
	}
	_, err = tx.Exec(ctx, `INSERT INTO media_archives(sid,episode_id)
 SELECT 'archive:'||e.sid,e.id FROM episodes e WHERE (e.sid=$1 OR e.uid::text=$1) AND e.playable
 AND (SELECT count(*) FROM media_archives WHERE state IN ('queued','downloading'))<500
 ON CONFLICT(episode_id) DO UPDATE SET state='queued',updated_at=now(),parts='[]',bytes=0,expires_at=NULL,completed_at=NULL
 WHERE media_archives.state='expired' OR (media_archives.state='failed' AND media_archives.updated_at<now()-interval '5 minutes')`, key)
	if err != nil {
		return archive.Asset{}, err
	}
	if err = tx.Commit(ctx); err != nil {
		return archive.Asset{}, err
	}
	return s.Lookup(ctx, key, false)
}
func (s *Store) Claim(ctx context.Context) (archive.Asset, error) {
	return scan(s.Pool.QueryRow(ctx, `WITH picked AS (
 SELECT id FROM media_archives WHERE state='queued' OR (state='downloading' AND updated_at<now()-interval '6 minutes')
 ORDER BY updated_at LIMIT 1 FOR UPDATE SKIP LOCKED), changed AS (
 UPDATE media_archives SET state='downloading',updated_at=now() WHERE id IN(SELECT id FROM picked) RETURNING *)
 SELECT `+columns+` FROM changed a JOIN episodes e ON e.id=a.episode_id`))
}
func (s *Store) Finish(ctx context.Context, a archive.Asset) error {
	data, err := json.Marshal(a.Parts)
	if err != nil {
		return err
	}
	_, err = s.Pool.Exec(ctx, `UPDATE media_archives SET state='ready',main=$2,subtitle=$3,hls=$4,parts=$5,bytes=$6,
 completed_at=now(),expires_at=now()+interval '60 days',updated_at=now() WHERE uid::text=$1 AND state='downloading'`, a.UID, a.Main, a.Subtitle, a.HLS, data, a.Bytes)
	return err
}
func (s *Store) Fail(ctx context.Context, uid string) error {
	_, err := s.Pool.Exec(ctx, `UPDATE media_archives SET state='failed',updated_at=now() WHERE uid::text=$1 AND state='downloading'`, uid)
	return err
}
func (s *Store) Expired(ctx context.Context) ([]archive.Asset, error) {
	rows, err := s.Pool.Query(ctx, `SELECT `+columns+` FROM media_archives a JOIN episodes e ON e.id=a.episode_id WHERE a.state='ready' AND a.expires_at<=now() LIMIT 100`)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var items []archive.Asset
	for rows.Next() {
		a, err := scan(rows)
		if err != nil {
			return nil, err
		}
		items = append(items, a)
	}
	return items, rows.Err()
}
func (s *Store) Expire(ctx context.Context, uid string) error {
	_, err := s.Pool.Exec(ctx, `UPDATE media_archives SET state='expired',parts='[]',bytes=0,updated_at=now() WHERE uid::text=$1 AND state='ready' AND expires_at<=now()`, uid)
	return err
}
