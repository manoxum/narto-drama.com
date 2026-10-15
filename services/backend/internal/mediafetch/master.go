package mediafetch

import (
	"errors"
	"regexp"
	"strconv"
	"strings"
)

var audioGroup = regexp.MustCompile(`AUDIO="([^"]+)"`)
var groupID = regexp.MustCompile(`GROUP-ID="([^"]+)"`)
var resolution = regexp.MustCompile(`RESOLUTION=(\d+)x\d+`)

func selectMaster(base string, lines, hosts []string) (Plan, error) {
	var p Plan
	best := int64(1 << 62)
	chosen := int64(0)
	group := ""
	for i, line := range lines {
		line = strings.TrimSpace(line)
		if strings.HasPrefix(line, "#EXT-X-SESSION-KEY:") {
			return p, errors.New("encrypted media denied")
		}
		if strings.HasPrefix(line, "#EXT-X-KEY:") && line != "#EXT-X-KEY:METHOD=NONE" {
			return p, errors.New("encrypted media denied")
		}
		if !strings.HasPrefix(line, "#EXT-X-STREAM-INF:") {
			continue
		}
		if i+1 >= len(lines) {
			return p, errors.New("missing HLS variant")
		}
		match := bandwidth.FindStringSubmatch(line)
		if len(match) != 2 {
			return p, errors.New("missing variant bitrate")
		}
		rate, _ := strconv.ParseInt(match[1], 10, 64)
		if rate <= 0 {
			return p, errors.New("invalid variant bitrate")
		}
		width := 0
		if size := resolution.FindStringSubmatch(line); len(size) == 2 {
			width, _ = strconv.Atoi(size[1])
		}
		suitable := rate <= 3000000 && width <= 720
		if (suitable && rate > chosen) || (chosen == 0 && rate < best) {
			value, err := remote(base, strings.TrimSpace(lines[i+1]), hosts)
			if err != nil {
				return p, err
			}
			p.Variant = value
			best = rate
			if suitable {
				chosen = rate
			}
			group = ""
			if found := audioGroup.FindStringSubmatch(line); len(found) == 2 {
				group = found[1]
			}
		}
	}
	if p.Variant == "" || group == "" {
		return p, nil
	}
	for _, line := range lines {
		if !strings.HasPrefix(strings.TrimSpace(line), "#EXT-X-MEDIA:") || !strings.Contains(line, "TYPE=AUDIO") {
			continue
		}
		found := groupID.FindStringSubmatch(line)
		if len(found) != 2 || found[1] != group {
			continue
		}
		uri := uriAttribute.FindStringSubmatch(line)
		if len(uri) != 2 {
			continue
		} // In-band audio has no URI.
		value, err := remote(base, uri[1], hosts)
		if err != nil {
			return p, err
		}
		if p.Audio == "" || strings.Contains(line, "DEFAULT=YES") {
			p.Audio = value
		}
	}
	return p, nil
}
