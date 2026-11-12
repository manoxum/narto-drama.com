package mediafetch

import (
	"bytes"
	"errors"
	"regexp"
	"strings"
)

var srtTime = regexp.MustCompile(`(\d{2}:\d{2}:\d{2}),(\d{3})`)

func subtitleVTT(data []byte) ([]byte, error) {
	text := strings.TrimSpace(strings.TrimPrefix(string(data), "\ufeff"))
	text = strings.ReplaceAll(strings.ReplaceAll(text, "\r\n", "\n"), "\r", "\n")
	if strings.HasPrefix(text, "WEBVTT\n") || text == "WEBVTT" {
		return []byte(text), nil
	}
	if !srtTime.MatchString(text) || !bytes.Contains(data, []byte("-->")) {
		return nil, errors.New("unsupported subtitle representation")
	}
	return []byte("WEBVTT\n\n" + srtTime.ReplaceAllString(text, "$1.$2")), nil
}
