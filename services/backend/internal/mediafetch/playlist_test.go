package mediafetch

import (
	"strings"
	"testing"
)

func TestPublicHLSIsRewrittenWithoutSignedReferences(t *testing.T) {
	hosts := []string{"stream.narto-drama.com"}
	body := "#EXTM3U\n#EXT-X-MAP:URI=\"init.mp4?auth_key=secret\"\n#EXTINF:5,\nsegment.m4s?auth_key=secret\n#EXT-X-ENDLIST\n"
	p, err := ParsePlaylist("https://stream.narto-drama.com/movie/index.m3u8", body, hosts)
	if err != nil || len(p.Resources) != 2 || strings.Contains(p.Playlist, "auth_key") || !strings.Contains(p.Playlist, `URI="part-0000"`) {
		t.Fatalf("rewrite failed: %v", err)
	}
	if p.Resources[1].MIME != "video/mp2t" {
		t.Fatal("missing media resource")
	}
}
func TestUnsafeOrIncompleteHLSCannotBeArchived(t *testing.T) {
	for _, body := range []string{
		"<script>alert(1)</script>",
		"#EXTM3U\n#EXTINF:5,\nhttps://unapproved.example/a.ts\n#EXT-X-ENDLIST",
		"#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"key\"\n#EXTINF:5,\na.ts\n#EXT-X-ENDLIST",
		"#EXTM3U\n#EXT-X-BYTERANGE:10\na.ts\n#EXT-X-ENDLIST",
		"#EXTM3U\n#EXTINF:5,\na.ts",
		"#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,URI=\"audio.m3u8\"\na.ts\n#EXT-X-ENDLIST",
	} {
		if _, err := ParsePlaylist("https://stream.narto-drama.com/movie/index.m3u8", body, []string{"stream.narto-drama.com"}); err == nil {
			t.Fatal("unsafe playlist accepted")
		}
	}
}
func TestMasterChoosesBoundedBitrateAndValidatesVariant(t *testing.T) {
	p, err := ParsePlaylist("https://stream.narto-drama.com/movie/master.m3u8", "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=6000000\n1080.m3u8\n#EXT-X-STREAM-INF:BANDWIDTH=2000000\n720.m3u8\n#EXT-X-STREAM-INF:BANDWIDTH=500000\n360.m3u8", []string{"stream.narto-drama.com"})
	if err != nil || !strings.HasSuffix(p.Variant, "720.m3u8") {
		t.Fatal("bounded rendition not selected")
	}
}
