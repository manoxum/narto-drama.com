package source

import (
	"context"
	"errors"
	"io"
	"net/http"
	"net/url"
	"strings"
	"sync"
	"time"
)

var ErrBlocked = errors.New("source requires browser verification or access authorization")
var errRedirectDenied = errors.New("source redirect denied")

type Client struct {
	HTTP       *http.Client
	Base       string
	mu         sync.Mutex
	next       time.Time
	Interval   time.Duration
	MediaHosts []string
}

func New() *Client {
	c := &Client{Base: "https://edge.narto-drama.com", Interval: time.Second,
		MediaHosts: []string{"wolftv.online", "nartodrama-api.online", "netshort.com", "crazymaplestudios.com", "tiktokcdn.com", "flextv.cc", "cdn-video.miniepisode.media", "tcdn-v.stardust-tv.com", "tqshort.com", "v-a.idrama.video", "sulao.montagehub.xyz", "narto-drama.com"}}
	c.HTTP = &http.Client{Timeout: 25 * time.Second, CheckRedirect: func(r *http.Request, via []*http.Request) error {
		if len(via) >= 3 || !SourceURL(r.URL.String()) {
			return errRedirectDenied
		}
		return nil
	}}
	return c
}

func SourceURL(raw string) bool {
	u, err := url.Parse(raw)
	return err == nil && u.Scheme == "https" && u.User == nil && u.Port() == "" &&
		(u.Hostname() == "edge.narto-drama.com" || u.Hostname() == "narto-drama.com")
}

func MediaURL(raw string, hosts []string) bool {
	u, err := url.Parse(raw)
	if err != nil || u.Scheme != "https" || u.User != nil || u.Port() != "" {
		return false
	}
	for _, h := range hosts {
		h = strings.ToLower(strings.TrimSpace(h))
		if h == "" {
			continue
		}
		if strings.EqualFold(u.Hostname(), h) || strings.HasSuffix(strings.ToLower(u.Hostname()), "."+h) {
			return true
		}
	}
	return false
}

func (c *Client) Fetch(ctx context.Context, raw string) (string, error) {
	return c.fetch(ctx, raw, "text/html")
}

func (c *Client) FetchJSON(ctx context.Context, raw string) (string, error) {
	return c.fetch(ctx, raw, "application/json")
}

func (c *Client) fetch(ctx context.Context, raw, accept string) (string, error) {
	if !SourceURL(raw) {
		return "", errors.New("source URL denied")
	}
	if err := c.wait(ctx); err != nil {
		return "", err
	}
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, raw, nil)
	if err != nil {
		return "", err
	}
	req.Header.Set("User-Agent", "NartoStudio/0.1 (personal catalog; bounded fetch)")
	req.Header.Set("Accept", accept)
	if accept == "application/json" {
		req.Header.Set("X-Requested-With", "XMLHttpRequest")
	}
	var res *http.Response
	for attempt := 0; attempt < 3; attempt++ {
		if attempt > 0 {
			if waitErr := c.wait(ctx); waitErr != nil {
				return "", waitErr
			}
		}
		res, err = c.HTTP.Do(req)
		if ctx.Err() != nil {
			return "", ctx.Err()
		}
		if errors.Is(err, errRedirectDenied) {
			return "", errRedirectDenied
		}
		if err == nil && res.StatusCode != 500 && res.StatusCode != 502 && res.StatusCode != 503 && res.StatusCode != 504 {
			break
		}
		if res != nil {
			res.Body.Close()
			res = nil
		}
	}
	if err != nil || res == nil {
		return "", errors.New("source request failed")
	}
	defer res.Body.Close()
	if res.StatusCode == 401 || res.StatusCode == 403 {
		return "", ErrBlocked
	}
	if res.StatusCode != 200 {
		return "", errors.New("source returned non-success status")
	}
	const limit = 8 << 20
	body, err := io.ReadAll(io.LimitReader(res.Body, limit+1))
	if err != nil {
		return "", errors.New("source read failed")
	}
	if len(body) > limit {
		return "", errors.New("source response exceeds 8 MiB")
	}
	html := string(body)
	if strings.Contains(html, "Checking your browser") || strings.Contains(html, "Just a moment...") {
		return "", ErrBlocked
	}
	return html, nil
}

func (c *Client) wait(ctx context.Context) error {
	c.mu.Lock()
	wait := time.Until(c.next)
	if wait < 0 {
		wait = 0
	}
	c.next = time.Now().Add(wait + c.Interval)
	c.mu.Unlock()
	timer := time.NewTimer(wait)
	defer timer.Stop()
	select {
	case <-ctx.Done():
		return ctx.Err()
	case <-timer.C:
		return nil
	}
}
