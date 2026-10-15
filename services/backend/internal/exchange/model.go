package exchange

import (
	"errors"
	"narto.studio/backend/internal/library"
	"regexp"
	"time"
)

var ErrInvalid = errors.New("invalid history exchange")
var slugPattern = regexp.MustCompile(`^[a-z0-9][a-z0-9-]{0,199}$`)

type Title struct {
	Slug  string `json:"slug"`
	Title string `json:"title"`
}
type Progress struct {
	Title
	Episode int `json:"episode"`
	library.Progress
}
type Follow struct {
	Title
	Followed   bool      `json:"followed"`
	ObservedAt time.Time `json:"observed_at"`
}
type Snapshot struct {
	Progress []Progress `json:"progress"`
	Follows  []Follow   `json:"follows"`
}

func validTitle(v Title) bool {
	return slugPattern.MatchString(v.Slug) && len(v.Title) > 0 && len(v.Title) <= 500
}
func Valid(v Snapshot) bool {
	if len(v.Progress) > 1000 || len(v.Follows) > 500 {
		return false
	}
	for _, p := range v.Progress {
		if !validTitle(p.Title) || p.Episode < 1 || p.Episode > 10000 || p.ObservedAt.IsZero() || !library.ValidProgress(p.Progress) {
			return false
		}
	}
	for _, f := range v.Follows {
		if !validTitle(f.Title) || f.ObservedAt.IsZero() || f.ObservedAt.After(time.Now().Add(5*time.Minute)) {
			return false
		}
	}
	return true
}
