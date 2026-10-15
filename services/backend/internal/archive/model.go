package archive

import (
	"context"
	"errors"
	"io"
	"narto.studio/backend/internal/playback"
	"time"
)

const MaxBytes int64 = 200 << 20

var ErrMissing = errors.New("media archive not ready")

type Part struct {
	Name string `json:"name"`
	MIME string `json:"mime"`
	Size int64  `json:"size"`
}
type Asset struct {
	UID       string     `json:"uid"`
	Episode   string     `json:"episode_sid"`
	State     string     `json:"state"`
	Main      string     `json:"main"`
	Subtitle  string     `json:"subtitle"`
	HLS       bool       `json:"hls"`
	Parts     []Part     `json:"parts"`
	Bytes     int64      `json:"bytes"`
	ExpiresAt *time.Time `json:"expires_at"`
}

func (a Asset) Ready(now time.Time) bool {
	return a.State == "ready" && a.ExpiresAt != nil && now.Before(*a.ExpiresAt)
}
func (a Asset) URL(name string) string { return "/api/media/" + a.UID + "/" + name }
func (a Asset) Stream() playback.Stream {
	subtitle := ""
	if a.Subtitle != "" {
		subtitle = a.URL(a.Subtitle)
	}
	return playback.Stream{URL: a.URL(a.Main), Subtitle: subtitle, HLS: a.HLS, ExpiresAt: *a.ExpiresAt}
}

type Repository interface {
	Lookup(context.Context, string, bool) (Asset, error)
	Request(context.Context, string) (Asset, error)
	Claim(context.Context) (Asset, error)
	Finish(context.Context, Asset) error
	Fail(context.Context, string) error
	Expired(context.Context) ([]Asset, error)
	Expire(context.Context, string) error
}
type Reader interface {
	io.ReadSeeker
	io.Closer
}
type Objects interface {
	Put(context.Context, string, io.Reader, int64, string) error
	Open(context.Context, string) (Reader, error)
	Delete(context.Context, string) error
}
type Resolver interface {
	Resolve(context.Context, string, bool) (playback.Stream, error)
}
type Materializer interface {
	Save(context.Context, Asset, playback.Stream, Objects) (Asset, error)
}
