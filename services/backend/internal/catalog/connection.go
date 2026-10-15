package catalog

import (
	"context"
	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/jackc/pgx/v5/pgxpool"
)

type database interface {
	Query(context.Context, string, ...any) (pgx.Rows, error)
	QueryRow(context.Context, string, ...any) pgx.Row
	Exec(context.Context, string, ...any) (pgconn.CommandTag, error)
	Begin(context.Context) (pgx.Tx, error)
}

func (s *Store) db() database {
	if s.connection != nil {
		return s.connection
	}
	return s.Pool
}

// OnConnection keeps advisory-lock work on its owning session, avoiding pool starvation.
func (s *Store) OnConnection(conn *pgxpool.Conn) *Store {
	return &Store{Pool: s.Pool, connection: conn}
}
