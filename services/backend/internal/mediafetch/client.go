package mediafetch

import (
	"context"
	"errors"
	"fmt"
	"io"
	"narto.studio/backend/internal/source"
	"net/http"
	"strings"
	"time"
)

type Client struct {
	HTTP  *http.Client
	Hosts []string
}

func New(hosts []string) *Client {
	c := &Client{Hosts: hosts}
	transport := http.DefaultTransport.(*http.Transport).Clone()
	transport.ResponseHeaderTimeout = 20 * time.Second
	transport.MaxConnsPerHost = 2
	c.HTTP = &http.Client{Transport: transport, Timeout: 5 * time.Minute, CheckRedirect: func(r *http.Request, via []*http.Request) error {
		if len(via) >= 3 || !source.MediaURL(r.URL.String(), hosts) {
			return errors.New("media redirect denied")
		}
		return nil
	}}
	return c
}
func (c *Client) Get(ctx context.Context, raw string, limit int64) ([]byte, error) {
	if !source.MediaURL(raw, c.Hosts) {
		return nil, errors.New("media host denied")
	}
	status := 0
	for attempt := 0; attempt < 6; attempt++ {
		timer := time.NewTimer(time.Duration(attempt+1) * 200 * time.Millisecond)
		select {
		case <-ctx.Done():
			timer.Stop()
			return nil, ctx.Err()
		case <-timer.C:
		}
		req, err := http.NewRequestWithContext(ctx, http.MethodGet, raw, nil)
		if err != nil {
			return nil, errors.New("invalid media request")
		}
		req.Header.Set("User-Agent", "NartoStudio/0.1 (bounded public media cache)")
		response, err := c.HTTP.Do(req)
		if err != nil {
			if ctx.Err() != nil {
				return nil, ctx.Err()
			}
			continue
		}
		status = response.StatusCode
		if response.StatusCode >= 500 {
			response.Body.Close()
			continue
		}
		if response.StatusCode != 200 {
			response.Body.Close()
			return nil, errors.New("media request refused")
		}
		content := response.Header.Get("Content-Type")
		if strings.Contains(content, "text/html") || strings.Contains(content, "application/json") {
			response.Body.Close()
			return nil, errors.New("unexpected media representation")
		}
		data, readErr := io.ReadAll(io.LimitReader(response.Body, limit+1))
		response.Body.Close()
		if readErr != nil {
			return nil, errors.New("media read failed")
		}
		if int64(len(data)) > limit || len(data) == 0 {
			return nil, errors.New("media exceeds size limit")
		}
		return data, nil
	}
	return nil, fmt.Errorf("media provider unavailable (HTTP %d)", status)
}
