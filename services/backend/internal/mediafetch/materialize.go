package mediafetch

import (
	"bytes"
	"context"
	"errors"
	"narto.studio/backend/internal/archive"
	"narto.studio/backend/internal/playback"
)

func (c *Client) Save(ctx context.Context, a archive.Asset, stream playback.Stream, objects archive.Objects) (archive.Asset, error) {
	a.Parts = nil
	a.Bytes = 0
	a.HLS = stream.HLS
	a.Subtitle = ""
	put := func(name, mime string, data []byte) error {
		if a.Bytes+int64(len(data)) > archive.MaxBytes {
			return errors.New("episode exceeds cache limit")
		}
		if err := objects.Put(ctx, a.UID+"/"+name, bytes.NewReader(data), int64(len(data)), mime); err != nil {
			return err
		}
		a.Parts = append(a.Parts, archive.Part{Name: name, MIME: mime, Size: int64(len(data))})
		a.Bytes += int64(len(data))
		return nil
	}
	if !stream.HLS {
		data, err := c.Get(ctx, stream.URL, archive.MaxBytes)
		if err != nil {
			return a, err
		}
		if len(data) < 12 || !bytes.Equal(data[4:8], []byte("ftyp")) {
			return a, errors.New("unsupported MP4 representation")
		}
		a.Main = "video.mp4"
		if err = put(a.Main, "video/mp4", data); err != nil {
			return a, err
		}
	} else {
		a.Main = "index.m3u8"
		if err := c.saveHLS(ctx, stream.URL, put); err != nil {
			return a, err
		}
	}
	if stream.Subtitle != "" {
		data, err := c.Get(ctx, stream.Subtitle, 2<<20)
		if err == nil {
			data, err = subtitleVTT(data)
		}
		if err != nil {
			return a, errors.New("episode subtitle unavailable")
		}
		a.Subtitle = "subtitle.vtt"
		if err = put(a.Subtitle, "text/vtt", data); err != nil {
			return a, err
		}
	}
	return a, nil
}
