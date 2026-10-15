package pairing

import (
	"context"
	"crypto/rand"
	"errors"
	"fmt"
	"github.com/jackc/pgx/v5"
	"math/big"
	"narto.studio/backend/internal/library"
	"strings"
)

var ErrDenied = errors.New("pairing denied")

type Claim struct {
	Device Device `json:"device"`
	Token  string `json:"token"`
}

func (s *Store) Claim(ctx context.Context, token, name string) (Claim, error) {
	name = strings.TrimSpace(name)
	if !ValidToken(token) || name == "" || len(name) > 80 || strings.ContainsAny(name, "\r\n") {
		return Claim{}, ErrDenied
	}
	secret, err := library.Token()
	if err != nil {
		return Claim{}, err
	}
	sid, err := library.Token()
	if err != nil {
		return Claim{}, err
	}
	n, err := rand.Int(rand.Reader, big.NewInt(1000000))
	if err != nil {
		return Claim{}, err
	}
	tx, err := s.Pool.Begin(ctx)
	if err != nil {
		return Claim{}, err
	}
	defer tx.Rollback(ctx)
	var ticket, profile int64
	err = tx.QueryRow(ctx, `SELECT id,profile_id FROM pairing_tickets WHERE token_hash=$1 AND device_id IS NULL AND expires_at>now() FOR UPDATE`, Hash(token)).Scan(&ticket, &profile)
	if errors.Is(err, pgx.ErrNoRows) {
		return Claim{}, ErrDenied
	}
	if err != nil {
		return Claim{}, err
	}
	v := Claim{Token: secret, Device: Device{SID: "device:" + sid, Name: name, Code: fmt.Sprintf("%06d", n.Int64())}}
	var device int64
	err = tx.QueryRow(ctx, `INSERT INTO paired_devices(sid,profile_id,token_hash,name,verification_code,expires_at) SELECT $1,$2,$3,$4,$5,expires_at FROM pairing_tickets WHERE id=$6 RETURNING id,expires_at`, v.Device.SID, profile, Hash(secret), name, v.Device.Code, ticket).Scan(&device, &v.Device.ExpiresAt)
	if err != nil {
		return Claim{}, err
	}
	if _, err = tx.Exec(ctx, "UPDATE pairing_tickets SET device_id=$2 WHERE id=$1", ticket, device); err != nil {
		return Claim{}, err
	}
	return v, tx.Commit(ctx)
}
func (s *Store) Approve(ctx context.Context, profile int64, key, code string) error {
	tx, err := s.Pool.Begin(ctx)
	if err != nil {
		return err
	}
	defer tx.Rollback(ctx)
	tag, err := tx.Exec(ctx, `UPDATE paired_devices d SET approved_at=now(),expires_at=now()+interval '180 days' WHERE d.profile_id=$1 AND (d.sid=$2 OR d.uid::text=$2) AND d.verification_code=$3 AND d.approved_at IS NULL AND d.revoked_at IS NULL AND d.expires_at>now() AND EXISTS(SELECT 1 FROM pairing_tickets t WHERE t.device_id=d.id AND t.expires_at>now())`, profile, key, code)
	if err != nil {
		return err
	}
	if tag.RowsAffected() != 1 {
		return ErrDenied
	}
	if _, err = tx.Exec(ctx, "UPDATE profiles SET expires_at=GREATEST(expires_at,now()+interval '180 days') WHERE id=$1", profile); err != nil {
		return err
	}
	return tx.Commit(ctx)
}
func (s *Store) Authenticate(ctx context.Context, token string) (int64, error) {
	if !ValidToken(token) {
		return 0, ErrDenied
	}
	tx, err := s.Pool.Begin(ctx)
	if err != nil {
		return 0, err
	}
	defer tx.Rollback(ctx)
	var profile int64
	err = tx.QueryRow(ctx, `UPDATE paired_devices SET expires_at=now()+interval '180 days' WHERE token_hash=$1 AND approved_at IS NOT NULL AND revoked_at IS NULL AND expires_at>now() RETURNING profile_id`, Hash(token)).Scan(&profile)
	if errors.Is(err, pgx.ErrNoRows) {
		return 0, ErrDenied
	}
	if err != nil {
		return 0, err
	}
	if _, err = tx.Exec(ctx, `UPDATE profiles SET expires_at=GREATEST(expires_at,now()+interval '180 days') WHERE id=$1`, profile); err != nil {
		return 0, err
	}
	return profile, tx.Commit(ctx)
}
