package exchange

import (
	"context"
	"fmt"
	"narto.studio/backend/internal/catalog"
	"narto.studio/backend/internal/library"
	"os"
	"testing"
	"time"
)

func TestPostgreSQLExchangeIdempotentConflictTombstoneAtomicIsolation(t *testing.T) {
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
	lib := &library.Store{Catalog: db}
	token, _ := library.Token()
	profile, _ := lib.Profile(ctx, token)
	otherToken, _ := library.Token()
	other, _ := lib.Profile(ctx, otherToken)
	defer db.Pool.Exec(ctx, "DELETE FROM profiles WHERE id=ANY($1)", []int64{profile, other})
	slug := fmt.Sprintf("exchange-%d", time.Now().UnixNano())
	title := Title{Slug: slug, Title: "História no Android"}
	defer db.Pool.Exec(ctx, "DELETE FROM series WHERE slug=$1", slug)
	now := time.Now().UTC().Truncate(time.Millisecond)
	input := Snapshot{Progress: []Progress{{Title: title, Episode: 1, Progress: library.Progress{Position: 30, Duration: 100, ObservedAt: now}}}, Follows: []Follow{{Title: title, Followed: true, ObservedAt: now}}}
	s := &Store{Pool: db.Pool}
	for range 2 {
		v, e := s.Merge(ctx, profile, input)
		if e != nil || len(v.Progress) != 1 || v.Progress[0].Position != 30 {
			t.Fatal(v, e)
		}
	}
	var epID int64
	var uid string
	if err = db.Pool.QueryRow(ctx, "SELECT id,uid::text FROM episodes WHERE sid=$1", "episode:"+slug+":1").Scan(&epID, &uid); err != nil {
		t.Fatal(err)
	}
	input.Progress[0].Position = 50
	input.Progress[0].ObservedAt = now.Add(time.Second)
	input.Follows[0].Followed = false
	input.Follows[0].ObservedAt = now.Add(time.Second)
	if _, err = s.Merge(ctx, profile, input); err != nil {
		t.Fatal(err)
	}
	input.Progress[0].Position = 1
	input.Progress[0].ObservedAt = now.Add(-time.Hour)
	input.Follows[0].Followed = true
	input.Follows[0].ObservedAt = now.Add(-time.Hour)
	v, err := s.Merge(ctx, profile, input)
	if err != nil || v.Progress[0].Position != 50 || v.Follows[0].Followed {
		t.Fatal("stale snapshot restored old state", v, err)
	}
	empty, err := s.Merge(ctx, other, Snapshot{})
	if err != nil || len(empty.Progress) != 0 || len(empty.Follows) != 0 {
		t.Fatal("profile leaked", empty, err)
	}
	var currentID int64
	var currentUID string
	db.Pool.QueryRow(ctx, "SELECT id,uid::text FROM episodes WHERE sid=$1", "episode:"+slug+":1").Scan(&currentID, &currentUID)
	if currentID != epID || currentUID != uid {
		t.Fatal("identity changed")
	}
	input.Progress = append(input.Progress, Progress{Title: title, Episode: 2, Progress: library.Progress{Position: 500, Duration: 100, ObservedAt: now}})
	if _, err = s.Merge(ctx, profile, input); err != ErrInvalid {
		t.Fatal("invalid progress accepted", err)
	}
	var count int
	db.Pool.QueryRow(ctx, "SELECT count(*) FROM episodes WHERE sid=$1", "episode:"+slug+":2").Scan(&count)
	if count != 0 {
		t.Fatal("invalid snapshot partly committed")
	}
}
