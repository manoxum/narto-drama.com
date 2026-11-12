package mediafetch

import (
	"context"
	"io"
	"narto.studio/backend/internal/archive"
	"narto.studio/backend/internal/playback"
	"net/http"
	"strings"
	"testing"
)

func TestArchiveCannotClaimReadyWhileLosingAnnouncedCaption(t *testing.T) {
	for _, caption := range []string{"1\n00:00:00,000 --> 00:00:02,000\nTest", "<html>Access denied</html>"} {
		client := New([]string{"edge.narto-drama.com"})
		client.HTTP.Transport = publicTransport(func(r *http.Request) (*http.Response, error) {
			body := "0000ftyp0000"
			if r.URL.Path == "/subtitle" {
				body = caption
			}
			return &http.Response{StatusCode: 200, Header: make(http.Header), Body: io.NopCloser(strings.NewReader(body))}, nil
		})
		objects := capturedObjects{}
		a, err := client.Save(context.Background(), archive.Asset{UID: "caption"}, playback.Stream{URL: "https://edge.narto-drama.com/video", Subtitle: "https://edge.narto-drama.com/subtitle"}, objects)
		if strings.HasPrefix(caption, "<html>") {
			if err == nil {
				t.Fatal("archive silently dropped announced caption")
			}
		} else if err != nil || a.Subtitle != "subtitle.vtt" || !strings.HasPrefix(string(objects["caption/subtitle.vtt"]), "WEBVTT") {
			t.Fatal("caption not archived as WebVTT", err)
		}
	}
}

func TestSubtitlesKeepWebVTTAndConvertPublicSRT(t *testing.T) {
	for _, input := range []string{"\ufeffWEBVTT\n\n00:00.000 --> 00:02.000\nTest", "1\r\n00:00:00,000 --> 00:00:02,000\r\nTest"} {
		data, err := subtitleVTT([]byte(input))
		if err != nil || !strings.HasPrefix(string(data), "WEBVTT\n") || strings.Contains(string(data), ",000") {
			t.Fatal("public caption lost", err)
		}
	}
	if _, err := subtitleVTT([]byte("<html>Access denied</html>")); err == nil {
		t.Fatal("access page accepted as subtitle")
	}
}
