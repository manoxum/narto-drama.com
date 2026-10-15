package source

import (
	"context"
	"crypto/rand"
	"encoding/hex"
	"errors"
	"log/slog"
	"narto.studio/backend/internal/catalog"
	"time"
)

type Syncer struct {
	Store               *catalog.Store
	Client              *Client
	MaxPages, MaxTitles int
	TTL                 time.Duration
}

type Status struct {
	State      string     `json:"state"`
	Titles     int        `json:"titles"`
	Message    string     `json:"message"`
	StartedAt  *time.Time `json:"started_at"`
	FinishedAt *time.Time `json:"finished_at"`
}

func (s *Syncer) Status(ctx context.Context) (Status, error) {
	var v Status
	err := s.Store.Pool.QueryRow(ctx, `SELECT state,titles,message,started_at,finished_at FROM sync_runs ORDER BY id DESC LIMIT 1`).Scan(&v.State, &v.Titles, &v.Message, &v.StartedAt, &v.FinishedAt)
	return v, err
}

func (s *Syncer) Run(ctx context.Context) error {
	conn, err := s.Store.Pool.Acquire(ctx)
	if err != nil {
		return err
	}
	defer conn.Release()
	var locked bool
	if err = conn.QueryRow(ctx, "SELECT pg_try_advisory_lock(782302)").Scan(&locked); err != nil {
		return err
	}
	if !locked {
		return errors.New("sync already running")
	}
	defer conn.Exec(context.Background(), "SELECT pg_advisory_unlock(782302)") //nolint:errcheck
	token := make([]byte, 16)
	if _, err = rand.Read(token); err != nil {
		return err
	}
	sid := "sync:" + hex.EncodeToString(token)
	_, err = s.Store.Pool.Exec(ctx, "INSERT INTO sync_runs(sid) VALUES($1)", sid)
	if err != nil {
		return err
	}
	scoped := *s
	scoped.Store = s.Store.OnConnection(conn)
	total, runErr := scoped.scan(ctx)
	state, message := "success", "Catálogo atualizado"
	if runErr != nil {
		state, message = "partial", "A fonte não pôde ser atualizada por completo; catálogo preservado"
	}
	finishCtx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()
	_, finishErr := s.Store.Pool.Exec(finishCtx, `UPDATE sync_runs SET finished_at=now(),titles=$2,state=$3,message=$4 WHERE sid=$1`, sid, total, state, message)
	if runErr != nil {
		return runErr
	}
	return finishErr
}

func (s *Syncer) scan(ctx context.Context) (int, error) {
	next, err := s.Store.Cursor(ctx, s.Client.Base+"/?lang=pt-PT")
	if err != nil {
		return 0, err
	}
	visited := map[string]bool{}
	total := 0
	for page := 0; page < s.MaxPages && next != ""; page++ {
		if visited[next] {
			return total, errors.New("source pagination cycle")
		}
		visited[next] = true
		html, err := s.Client.Fetch(ctx, next)
		if err != nil {
			return total, err
		}
		items, n, err := ParseCatalog(html, next)
		if err != nil {
			return total, err
		}
		if err = s.Store.Discover(ctx, items); err != nil {
			return total, err
		}
		total += len(items)
		next = n
		cursor := next
		if cursor == "" {
			cursor = s.Client.Base + "/?lang=pt-PT"
		}
		if err = s.Store.SaveCursor(ctx, cursor); err != nil {
			return total, err
		}
	}
	due, err := s.Store.Due(ctx, s.TTL, s.MaxTitles)
	if err != nil {
		return total, err
	}
	var refreshErr error
	for _, v := range due {
		if ctx.Err() != nil {
			return total, ctx.Err()
		}
		if err = s.Refresh(ctx, v.SID, 0); err != nil {
			refreshErr = errors.New("some source details unavailable")
		}
	}
	return total, refreshErr
}

func (s *Syncer) Schedule(ctx context.Context, interval time.Duration) {
	for {
		if err := s.Run(ctx); err != nil && ctx.Err() == nil {
			slog.Warn("catalog sync incomplete", "reason", "upstream unavailable; cached catalog retained")
		}
		timer := time.NewTimer(interval)
		select {
		case <-ctx.Done():
			timer.Stop()
			return
		case <-timer.C:
		}
	}
}
