package source

import (
	"context"
	"io"
	"net/http"
	"strings"
	"testing"
)

type flakyTransport struct {
	calls  int
	denied bool
}

func (t *flakyTransport) RoundTrip(r *http.Request) (*http.Response, error) {
	t.calls++
	if !t.denied && t.calls == 1 {
		return nil, io.EOF
	}
	status := 200
	body := `{"ok":true,"items":[],"failed_providers":[]}`
	if t.denied {
		status = 403
		body = "denied"
	} else if t.calls == 2 {
		status = 503
		body = "busy"
	}
	return &http.Response{StatusCode: status, Body: io.NopCloser(strings.NewReader(body)), Header: make(http.Header), Request: r}, nil
}
func TestSourceSearchRetriesTransientTransportAndServerFailure(t *testing.T) {
	transport := &flakyTransport{}
	c := New()
	c.Interval = 0
	c.HTTP.Transport = transport
	items, err := c.Search(context.Background(), "rejeitando")
	if err != nil || len(items) != 0 || transport.calls != 3 {
		t.Fatal("bounded retry did not recover", err, transport.calls)
	}
}
func TestSourceSearchDoesNotRetryAccessDenial(t *testing.T) {
	transport := &flakyTransport{denied: true}
	c := New()
	c.Interval = 0
	c.HTTP.Transport = transport
	if _, err := c.Search(context.Background(), "rejeitando"); err != ErrBlocked || transport.calls != 1 {
		t.Fatal("access denial retried", err, transport.calls)
	}
}
