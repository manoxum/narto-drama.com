package pairing

import (
	"context"
	"crypto/sha256"
	_ "embed"
	"encoding/hex"
	"github.com/jackc/pgx/v5/pgxpool"
	"narto.studio/backend/internal/library"
	"time"
)

//go:embed schema.sql
var schema string

type Store struct{ Pool *pgxpool.Pool }
type Ticket struct {
	SID       string    `json:"sid"`
	Token     string    `json:"ticket"`
	ExpiresAt time.Time `json:"expires_at"`
}
type Device struct {
	SID        string     `json:"sid"`
	Name       string     `json:"name"`
	Code       string     `json:"code,omitempty"`
	ApprovedAt *time.Time `json:"approved_at"`
	ExpiresAt  time.Time  `json:"expires_at"`
}

func Hash(token string) string { h := sha256.Sum256([]byte(token)); return hex.EncodeToString(h[:]) }
func ValidToken(token string) bool {
	if len(token) != 64 {
		return false
	}
	_, err := hex.DecodeString(token)
	return err == nil
}
func (s *Store) Migrate(ctx context.Context) error {
	tx, err := s.Pool.Begin(ctx)
	if err != nil {
		return err
	}
	defer tx.Rollback(ctx)
	if _, err = tx.Exec(ctx, "SELECT pg_advisory_xact_lock(782301)"); err != nil {
		return err
	}
	if _, err = tx.Exec(ctx, schema); err != nil {
		return err
	}
	return tx.Commit(ctx)
}
func (s *Store) Create(ctx context.Context, profile int64) (Ticket, error) {
	token, err := library.Token()
	if err != nil {
		return Ticket{}, err
	}
	sid, err := library.Token()
	if err != nil {
		return Ticket{}, err
	}
	tx, err := s.Pool.Begin(ctx)
	if err != nil {
		return Ticket{}, err
	}
	defer tx.Rollback(ctx)
	if _, err = tx.Exec(ctx, "SELECT pg_advisory_xact_lock($1)", profile); err != nil {
		return Ticket{}, err
	}
	var count int
	if err = tx.QueryRow(ctx, "SELECT count(*) FROM paired_devices WHERE profile_id=$1 AND revoked_at IS NULL AND expires_at>now()", profile).Scan(&count); err != nil {
		return Ticket{}, err
	}
	if count >= 10 {
		return Ticket{}, ErrDenied
	}
	if _, err = tx.Exec(ctx, "DELETE FROM pairing_tickets WHERE profile_id=$1", profile); err != nil {
		return Ticket{}, err
	}
	v := Ticket{SID: "pair:" + sid, Token: token}
	err = tx.QueryRow(ctx, `INSERT INTO pairing_tickets(sid,profile_id,token_hash) VALUES($1,$2,$3) RETURNING expires_at`, v.SID, profile, Hash(token)).Scan(&v.ExpiresAt)
	if err != nil {
		return Ticket{}, err
	}
	return v, tx.Commit(ctx)
}
func (s *Store) Devices(ctx context.Context, profile int64) ([]Device, error) {
	rows, err := s.Pool.Query(ctx, `SELECT sid,name,verification_code,approved_at,expires_at FROM paired_devices WHERE profile_id=$1 AND revoked_at IS NULL AND expires_at>now() ORDER BY id DESC`, profile)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	items := []Device{}
	for rows.Next() {
		var v Device
		if err = rows.Scan(&v.SID, &v.Name, &v.Code, &v.ApprovedAt, &v.ExpiresAt); err != nil {
			return nil, err
		}
		if v.ApprovedAt != nil {
			v.Code = ""
		}
		items = append(items, v)
	}
	return items, rows.Err()
}
func (s *Store) Revoke(ctx context.Context, profile int64, key string) error {
	_, err := s.Pool.Exec(ctx, `UPDATE paired_devices SET revoked_at=now() WHERE profile_id=$1 AND (sid=$2 OR uid::text=$2)`, profile, key)
	return err
}
