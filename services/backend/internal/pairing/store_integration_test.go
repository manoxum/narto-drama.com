package pairing

import (
	"context"
	"errors"
	"narto.studio/backend/internal/catalog"
	"narto.studio/backend/internal/library"
	"os"
	"sync"
	"testing"
	"time"
)

func TestPostgreSQLPairingSingleUseApprovalIsolationRevocation(t *testing.T) {
	dsn := os.Getenv("TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("TEST_DATABASE_URL required")
	}
	ctx := context.Background()
	db, err := catalog.Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Pool.Close()
	s := &Store{Pool: db.Pool}
	if err = s.Migrate(ctx); err != nil {
		t.Fatal(err)
	}
	if err = s.Migrate(ctx); err != nil {
		t.Fatal(err)
	}
	lib := &library.Store{Catalog: db}
	token, _ := library.Token()
	profile, err := lib.Profile(ctx, token)
	if err != nil {
		t.Fatal(err)
	}
	otherToken, _ := library.Token()
	other, _ := lib.Profile(ctx, otherToken)
	defer db.Pool.Exec(ctx, "DELETE FROM profiles WHERE id=ANY($1)", []int64{profile, other})
	ticket, err := s.Create(ctx, profile)
	if err != nil {
		t.Fatal(err)
	}
	var wg sync.WaitGroup
	results := make(chan Claim, 8)
	for range 8 {
		wg.Add(1)
		go func() {
			defer wg.Done()
			v, e := s.Claim(ctx, ticket.Token, "Android")
			if e == nil {
				results <- v
			} else if !errors.Is(e, ErrDenied) {
				t.Error(e)
			}
		}()
	}
	wg.Wait()
	close(results)
	var claimed Claim
	count := 0
	for v := range results {
		claimed = v
		count++
	}
	if count != 1 {
		t.Fatalf("ticket claimed %d times", count)
	}
	if _, err = s.Authenticate(ctx, claimed.Token); !errors.Is(err, ErrDenied) {
		t.Fatal("unapproved device got access", err)
	}
	if err = s.Approve(ctx, other, claimed.Device.SID, claimed.Device.Code); !errors.Is(err, ErrDenied) {
		t.Fatal("other profile approved device", err)
	}
	if err = s.Approve(ctx, profile, claimed.Device.SID, "wrong"); !errors.Is(err, ErrDenied) {
		t.Fatal("wrong code accepted", err)
	}
	if err = s.Approve(ctx, profile, claimed.Device.SID, claimed.Device.Code); err != nil {
		t.Fatal(err)
	}
	if _, err = lib.Profile(ctx, token); err != nil {
		t.Fatal(err)
	}
	var expiry time.Time
	if err = db.Pool.QueryRow(ctx, "SELECT expires_at FROM profiles WHERE id=$1", profile).Scan(&expiry); err != nil || expiry.Before(time.Now().Add(179*24*time.Hour)) {
		t.Fatal("browser renewal shortened paired profile lifetime", err)
	}
	got, err := s.Authenticate(ctx, claimed.Token)
	if err != nil || got != profile {
		t.Fatal("approved profile", got, err)
	}
	if err = s.Revoke(ctx, other, claimed.Device.SID); err != nil {
		t.Fatal(err)
	}
	if _, err = s.Authenticate(ctx, claimed.Token); err != nil {
		t.Fatal("other profile revoked device", err)
	}
	if err = s.Revoke(ctx, profile, claimed.Device.SID); err != nil {
		t.Fatal(err)
	}
	if _, err = s.Authenticate(ctx, claimed.Token); !errors.Is(err, ErrDenied) {
		t.Fatal("revoked device authorized", err)
	}
	expired, _ := s.Create(ctx, profile)
	_, err = db.Pool.Exec(ctx, "UPDATE pairing_tickets SET expires_at=now()-interval '1 second' WHERE sid=$1", expired.SID)
	if err != nil {
		t.Fatal(err)
	}
	if _, err = s.Claim(ctx, expired.Token, "Android"); !errors.Is(err, ErrDenied) {
		t.Fatal("expired ticket accepted", err)
	}
}
