package mediafetch

import (
	"errors"
	"fmt"
	"math"
	"narto.studio/backend/internal/source"
	"net/url"
	"regexp"
	"strconv"
	"strings"
)

type Resource struct {
	Name string
	URL  string
	MIME string
}
type Plan struct {
	Playlist  string
	Resources []Resource
	Variant   string
	Audio     string
}

var uriAttribute = regexp.MustCompile(`URI="([^"]+)"`)
var bandwidth = regexp.MustCompile(`BANDWIDTH=(\d+)`)

func remote(base, raw string, hosts []string) (string, error) {
	b, err := url.Parse(base)
	if err != nil {
		return "", errors.New("invalid media base")
	}
	u, err := url.Parse(raw)
	if err != nil {
		return "", errors.New("invalid media reference")
	}
	resolved := b.ResolveReference(u).String()
	if !source.MediaURL(resolved, hosts) {
		return "", errors.New("media host denied")
	}
	return resolved, nil
}
func ParsePlaylist(base, body string, hosts []string) (Plan, error) {
	var p Plan
	if len(body) > 1<<20 || !strings.HasPrefix(strings.TrimSpace(body), "#EXTM3U") {
		return p, errors.New("invalid HLS playlist")
	}
	lines := strings.Split(strings.TrimSpace(body), "\n")
	if len(lines) > 6000 {
		return p, errors.New("playlist exceeds limits")
	}
	master, err := selectMaster(base, lines, hosts)
	if err != nil {
		return p, err
	}
	if master.Variant != "" {
		return master, nil
	}
	for _, line := range lines {
		if strings.HasPrefix(line, "#EXT-X-KEY:") && line != "#EXT-X-KEY:METHOD=NONE" {
			return p, errors.New("encrypted media denied")
		}
		if strings.HasPrefix(line, "#EXT-X-BYTERANGE:") {
			return p, errors.New("unsupported HLS range")
		}
	}
	if !strings.Contains(body, "#EXT-X-ENDLIST") {
		return p, errors.New("live media cannot be archived")
	}
	var output []string
	var duration float64
	add := func(raw, mime string) (string, error) {
		if len(p.Resources) >= 1000 {
			return "", errors.New("too many media resources")
		}
		value, err := remote(base, raw, hosts)
		if err != nil {
			return "", err
		}
		name := fmt.Sprintf("part-%04d", len(p.Resources))
		p.Resources = append(p.Resources, Resource{name, value, mime})
		return name, nil
	}
	for _, line := range lines {
		line = strings.TrimSpace(line)
		if line == "" {
			continue
		}
		if strings.HasPrefix(line, "#EXTINF:") {
			seconds, err := strconv.ParseFloat(strings.Split(strings.TrimPrefix(line, "#EXTINF:"), ",")[0], 64)
			if err != nil || math.IsNaN(seconds) || math.IsInf(seconds, 0) || seconds <= 0 {
				return p, errors.New("invalid media duration")
			}
			duration += seconds
			if duration > 3600 {
				return p, errors.New("media duration exceeds limit")
			}
		}
		if strings.HasPrefix(line, "#EXT-X-MAP:") {
			if strings.Contains(line, "BYTERANGE") {
				return p, errors.New("unsupported HLS range")
			}
			match := uriAttribute.FindStringSubmatch(line)
			if len(match) != 2 {
				return p, errors.New("invalid HLS map")
			}
			name, err := add(match[1], "video/mp4")
			if err != nil {
				return p, err
			}
			line = uriAttribute.ReplaceAllString(line, `URI="`+name+`"`)
		} else if !strings.HasPrefix(line, "#") {
			name, err := add(line, "video/mp2t")
			if err != nil {
				return p, err
			}
			line = name
		} else if uriAttribute.MatchString(line) {
			return p, errors.New("unsupported playlist reference")
		}
		output = append(output, line)
	}
	if len(p.Resources) == 0 {
		return p, errors.New("empty media playlist")
	}
	p.Playlist = strings.Join(output, "\n") + "\n"
	return p, nil
}
