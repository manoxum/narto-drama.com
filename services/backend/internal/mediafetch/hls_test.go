package mediafetch

import (
	"bytes"
	"context"
	"io"
	"narto.studio/backend/internal/archive"
	"narto.studio/backend/internal/playback"
	"net/http"
	"strings"
	"testing"
)

type publicTransport func(*http.Request) (*http.Response, error)

func (f publicTransport) RoundTrip(r *http.Request) (*http.Response, error) { return f(r) }

type capturedObjects map[string][]byte

func (m capturedObjects) Put(_ context.Context, key string, r io.Reader, _ int64, _ string) error {
	data, err := io.ReadAll(r)
	m[key] = data
	return err
}
func (m capturedObjects) Open(context.Context, string) (archive.Reader, error) {
	return nil, archive.ErrMissing
}
func (m capturedObjects) Delete(context.Context, string) error { return nil }
func TestSeparateAudioIsArchivedWithCollisionFreeReferences(t *testing.T) {
	files := map[string]string{
		"/master.m3u8": "#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio\",NAME=\"Primary\",DEFAULT=YES,URI=\"audio.m3u8\"\n#EXT-X-STREAM-INF:BANDWIDTH=1000000,RESOLUTION=720x1280,AUDIO=\"audio\"\nvideo.m3u8\n",
		"/video.m3u8":  "#EXTM3U\n#EXTINF:1,\nv0.ts\n#EXTINF:1,\nv1.ts\n#EXT-X-ENDLIST\n",
		"/audio.m3u8":  "#EXTM3U\n#EXTINF:1,\na0.ts\n#EXTINF:1,\na1.ts\n#EXTINF:1,\na2.ts\n#EXT-X-ENDLIST\n",
	}
	c := New([]string{"stream.narto-drama.com"})
	c.HTTP.Transport = publicTransport(func(r *http.Request) (*http.Response, error) {
		body := files[r.URL.Path]
		if body == "" {
			body = "binary segment"
		}
		return &http.Response{StatusCode: 200, Header: http.Header{"Content-Type": []string{"application/octet-stream"}}, Body: io.NopCloser(strings.NewReader(body))}, nil
	})
	objects := capturedObjects{}
	a, err := c.Save(context.Background(), archive.Asset{UID: "test"}, playback.Stream{URL: "https://stream.narto-drama.com/master.m3u8", HLS: true}, objects)
	if err != nil {
		t.Fatal(err)
	}
	if len(a.Parts) != 8 || !bytes.Contains(objects["test/index.m3u8"], []byte(`URI="audio.m3u8"`)) {
		t.Fatal("audio/video package incomplete")
	}
	for _, name := range []string{"part-0002", "part-0003", "part-0004"} {
		if strings.Count(string(objects["test/audio.m3u8"]), name) != 1 {
			t.Fatal("audio resource renamed twice or lost")
		}
	}
	if !bytes.Equal(objects["test/part-0000"], []byte("binary segment")) {
		t.Fatal("media bytes changed")
	}
}
func TestUnapprovedAudioAndMasterEncryptionAreRejected(t *testing.T) {
	for _, extra := range []string{
		"#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio\",NAME=\"Audio\",URI=\"https://unapproved.example/audio.m3u8\"\n",
		"#EXT-X-SESSION-KEY:METHOD=AES-128,URI=\"key\"\n",
		"#EXT-X-KEY:METHOD=AES-128,URI=\"key\"\n",
	} {
		_, err := ParsePlaylist("https://stream.narto-drama.com/master.m3u8", "#EXTM3U\n"+extra+"#EXT-X-STREAM-INF:BANDWIDTH=1000,AUDIO=\"audio\"\nvideo.m3u8", []string{"stream.narto-drama.com"})
		if err == nil {
			t.Fatal("unsafe HLS master accepted")
		}
	}
}
