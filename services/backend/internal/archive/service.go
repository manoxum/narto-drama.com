package archive

import (
	"context"
	"time"
)

type Service struct {
	Store    Repository
	Objects  Objects
	Resolver Resolver
	Fetch    Materializer
}

func (s *Service) Status(ctx context.Context, key string) (Asset, error) {
	return s.Store.Lookup(ctx, key, false)
}
func (s *Service) Request(ctx context.Context, key string) (Asset, error) {
	return s.Store.Request(ctx, key)
}
func (s *Service) Cached(ctx context.Context, key string) (Asset, error) {
	a, err := s.Status(ctx, key)
	if err != nil {
		return a, err
	}
	if !a.Ready(time.Now()) {
		return a, ErrMissing
	}
	return a, nil
}
func (s *Service) Open(ctx context.Context, uid, name string) (Asset, Part, Reader, error) {
	a, err := s.Store.Lookup(ctx, uid, true)
	if err != nil || !a.Ready(time.Now()) {
		return a, Part{}, nil, ErrMissing
	}
	for _, part := range a.Parts {
		if part.Name == name {
			r, e := s.Objects.Open(ctx, a.UID+"/"+name)
			return a, part, r, e
		}
	}
	return a, Part{}, nil, ErrMissing
}
func (s *Service) Process(ctx context.Context) error {
	a, err := s.Store.Claim(ctx)
	if err != nil {
		return err
	}
	run, cancel := context.WithTimeout(ctx, 5*time.Minute)
	defer cancel()
	stream, err := s.Resolver.Resolve(run, a.Episode, true)
	if err == nil {
		err = s.Objects.Delete(run, a.UID+"/")
	}
	if err == nil {
		a, err = s.Fetch.Save(run, a, stream, s.Objects)
	}
	if err == nil {
		return s.Store.Finish(run, a)
	}
	// Keep signed source addresses out of persisted errors and logs.
	_ = s.Store.Fail(ctx, a.UID)
	_ = s.Objects.Delete(ctx, a.UID+"/")
	return err
}
func (s *Service) Cleanup(ctx context.Context) error {
	items, err := s.Store.Expired(ctx)
	if err != nil {
		return err
	}
	for _, a := range items {
		if err = s.Objects.Delete(ctx, a.UID+"/"); err != nil {
			return err
		}
		if err = s.Store.Expire(ctx, a.UID); err != nil {
			return err
		}
	}
	return nil
}
func (s *Service) Run(ctx context.Context) {
	for ctx.Err() == nil {
		_ = s.Cleanup(ctx)
		_ = s.Process(ctx)
		timer := time.NewTimer(2 * time.Second)
		select {
		case <-ctx.Done():
			timer.Stop()
			return
		case <-timer.C:
		}
	}
}
