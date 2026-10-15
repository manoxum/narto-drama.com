package source

import (
	"context"
	"io"
	"net/http"
	"strings"
	"testing"
	"time"
)

type responseTransport struct {
	body   string
	status int
}

func (r responseTransport) RoundTrip(req *http.Request) (*http.Response, error) {
	return &http.Response{StatusCode: r.status, Body: io.NopCloser(strings.NewReader(r.body)), Header: make(http.Header), Request: req}, nil
}
func TestChallengeAndResponseBound(t *testing.T) {
	for _, v := range []responseTransport{{"Checking your browser", 200}, {"denied", 403}, {strings.Repeat("x", (8<<20)+1), 200}} {
		c := New()
		c.Interval = 0
		c.HTTP.Transport = v
		if _, err := c.Fetch(context.Background(), c.Base); err == nil {
			t.Fatal("invalid upstream accepted")
		}
	}
}
func TestCancelledRateWait(t *testing.T) {
	c := New()
	c.next = time.Now().Add(time.Hour)
	ctx, cancel := context.WithCancel(context.Background())
	cancel()
	if _, err := c.Fetch(ctx, c.Base); err != context.Canceled {
		t.Fatal(err)
	}
}
func TestLiveSource(t *testing.T) {
	if testing.Short() {
		t.Skip("live disabled")
	}
	// Explicit opt-in avoids treating source downtime as an offline unit failure.
	if !liveEnabled() {
		t.Skip("set LIVE_SOURCE=1")
	}
	c := New()
	ctx, cancel := context.WithTimeout(context.Background(), 60*time.Second)
	defer cancel()
	html, err := c.Fetch(ctx, c.Base+"/?lang=pt-PT")
	if err != nil {
		t.Fatal(err)
	}
	items, _, err := ParseCatalog(html, c.Base)
	if err != nil {
		t.Fatal(err)
	}
	html, err = c.Fetch(ctx, c.Base+"/detail/watch/"+items[0].Slug+"/1?lang=pt-PT")
	if err != nil {
		t.Fatal(err)
	}
	d, err := ParseDetail(html, items[0], c.MediaHosts)
	if err != nil || len(d.Episodes) == 0 {
		t.Fatalf("live details: %v", err)
	}
	t.Logf("public source: %d titles, first title %d episodes", len(items), len(d.Episodes))
}
