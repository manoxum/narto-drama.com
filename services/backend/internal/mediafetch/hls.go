package mediafetch

import (
	"context"
	"errors"
	"fmt"
	"regexp"
)

func (c *Client) mediaPlan(ctx context.Context, raw string) (Plan, string, error) {
	audio := ""
	for depth := 0; depth < 3; depth++ {
		data, err := c.Get(ctx, raw, 1<<20)
		if err != nil {
			return Plan{}, "", err
		}
		plan, err := ParsePlaylist(raw, string(data), c.Hosts)
		if err != nil {
			return plan, "", err
		}
		if plan.Variant == "" {
			return plan, audio, nil
		}
		if plan.Audio != "" {
			audio = plan.Audio
		}
		raw = plan.Variant
	}
	return Plan{}, "", errors.New("HLS nesting exceeds limit")
}
func (c *Client) saveHLS(ctx context.Context, raw string, put func(string, string, []byte) error) error {
	video, audioURI, err := c.mediaPlan(ctx, raw)
	if err != nil {
		return err
	}
	offset := 0
	save := func(plan Plan, name string) error {
		playlist := plan.Playlist
		replacements := map[string]string{}
		for _, part := range plan.Resources {
			if offset >= 1000 {
				return errors.New("too many media resources")
			}
			newName := fmt.Sprintf("part-%04d", offset)
			offset++
			replacements[part.Name] = newName
			data, err := c.Get(ctx, part.URL, 20<<20)
			if err != nil {
				return fmt.Errorf("%s resource %d: %w", name, offset, err)
			}
			if err = put(newName, part.MIME, data); err != nil {
				return err
			}
		}
		playlist = regexp.MustCompile(`\bpart-\d{4}\b`).ReplaceAllStringFunc(playlist, func(name string) string { return replacements[name] })
		return put(name, "application/vnd.apple.mpegurl", []byte(playlist))
	}
	if audioURI == "" {
		return save(video, "index.m3u8")
	}
	audio, nested, err := c.mediaPlan(ctx, audioURI)
	if err != nil {
		return err
	}
	if nested != "" {
		return errors.New("nested audio rendition denied")
	}
	if err = save(video, "video.m3u8"); err != nil {
		return err
	}
	if err = save(audio, "audio.m3u8"); err != nil {
		return err
	}
	const master = "#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio\",NAME=\"Audio\",DEFAULT=YES,AUTOSELECT=YES,URI=\"audio.m3u8\"\n#EXT-X-STREAM-INF:BANDWIDTH=3000000,AUDIO=\"audio\"\nvideo.m3u8\n"
	return put("index.m3u8", "application/vnd.apple.mpegurl", []byte(master))
}
