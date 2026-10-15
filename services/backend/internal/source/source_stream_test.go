package source

import (
	"narto.studio/backend/internal/catalog"
	"strings"
	"testing"
)

func TestSourceOwnedPublicStreamIsPlayable(t *testing.T) {
	html := `<script>const episodeItemsRaw = [{"route_episode_number":1,"is_playable":true,"play_url":"https://stream-e1.narto-drama.com/e/m/public-example","direct_play_url":"https://stream-e1.narto-drama.com/e/m/public-example","direct_play_is_hls":true}];</script>`
	d, err := ParseDetail(html, catalog.Series{Slug: "test"}, New().MediaHosts)
	if err != nil || !d.Episodes[0].Playable || d.Episodes[0].MediaURL == "" {
		t.Fatal("source marks episode playable, adapter incorrectly rejects its public CDN", err)
	}
	html = `<script>const episodeItemsRaw = [{"route_episode_number":1,"is_playable":true,"play_url":"https://dramabox-stream.narto-drama.com/e/v/public-example","direct_play_url":"https://dramabox-stream.narto-drama.com/e/v/public-example","direct_play_is_hls":false}];</script>`
	d, err = ParseDetail(html, catalog.Series{Slug: "test"}, New().MediaHosts)
	if err != nil || !d.Episodes[0].Playable || d.Episodes[0].HLS {
		t.Fatal("public MP4 from reported title rejected or misclassified", err)
	}

}

func TestReportedWealthTitleUsesReviewedCorsHLS(t *testing.T) {
	body := strings.TrimSpace(fixture(t, "wealth-renewal.json"))
	episode, err := ParseRefreshedEpisode(body, "meu-dom-da-riqueza", 1, New().MediaHosts)
	if err != nil || !episode.Playable || !episode.HLS || episode.MediaURL != "https://stream.narto-drama.com/public/playlist.m3u8" {
		t.Fatal("reported title's public CORS HLS was rejected", err)
	}
	html := `<script>const episodeItemsRaw = [` + body[:len(body)-1] + `,"route_episode_number":1,"is_playable":true}];</script>`
	detail, err := ParseDetail(html, catalog.Series{Slug: "meu-dom-da-riqueza"}, New().MediaHosts)
	if err != nil || !detail.Episodes[0].Playable || detail.Episodes[0].MediaURL != episode.MediaURL {
		t.Fatal("detail and renewal disagree on public stream", err)
	}
	if MediaURL("https://stream.narto-drama.com.evil.test/v.m3u8", New().MediaHosts) || MediaURL("https://video-v1.mydramawave.com/v.m3u8", New().MediaHosts) {
		t.Fatal("unreviewed host admitted")
	}
}

func TestReportedStepfatherTitlePublicMP4(t *testing.T) {
	body := strings.TrimSpace(fixture(t, "melolo-renewal.json"))
	episode, err := ParseRefreshedEpisode(body, "dublado-eu-nao-serei-padrasto", 1, New().MediaHosts)
	if err != nil || !episode.Playable || episode.HLS || episode.MediaURL != "https://melolo2.narto-drama.com/e/v/public-example" {
		t.Fatal("reported public MP4 rejected", err)
	}
	html := `const episodeItemsRaw = [` + body[:len(body)-1] + `,"route_episode_number":1,"is_playable":true}];`
	detail, err := ParseDetail(html, catalog.Series{Slug: "dublado-eu-nao-serei-padrasto"}, New().MediaHosts)
	if err != nil || !detail.Episodes[0].Playable || detail.Episodes[0].MediaURL != episode.MediaURL {
		t.Fatal("detail and renewal disagree on reported MP4", err)
	}
}
