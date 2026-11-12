package source

import (
	"encoding/json"
	"fmt"
	"narto.studio/backend/internal/catalog"
	"strings"
	"testing"
)

func TestReviewedPublicProviders(t *testing.T) {
	for _, host := range []string{"v3.tiktokcdn.com", "v45-ch.tiktokcdn.com", "resources-oss.flextv.cc", "app-resources-sgp-auth.flextv.cc", "cdn-video.miniepisode.media", "tcdn-v.stardust-tv.com", "tqcontent-overseas.tqshort.com", "media.tqshort.com", "v-a.idrama.video", "sulao.montagehub.xyz"} {
		body := fmt.Sprintf(`{"ok":true,"episode_number":1,"direct_play_url":"https://%s/video.mp4"}`, host)
		episode, err := ParseRefreshedEpisode(body, "test", 1, New().MediaHosts)
		if err != nil || !episode.Playable {
			t.Errorf("public provider %s rejected: %v", host, err)
		}
		if MediaURL("https://"+host+".evil.test/video.mp4", New().MediaHosts) {
			t.Errorf("provider lookalike accepted: %s", host)
		}
	}
}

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

func TestOpaqueSourceManifestDoesNotBecomeNativeMP4(t *testing.T) {
	body := `{"ok":true,"episode_number":1,"play_url":"https://stream-e1.narto-drama.com/e/m/public-manifest","direct_play_is_hls":false}`
	ep, err := ParseRefreshedEpisode(body, "test", 1, New().MediaHosts)
	if err != nil || !ep.Playable || !ep.HLS {
		t.Fatal("source manifest mislabeled as MP4", err)
	}
}

func TestReportedPatrimonioTitleSelectsPublicHLS(t *testing.T) {
	body := strings.TrimSpace(fixture(t, "patrimonio-renewal.json"))
	ep, err := ParseRefreshedEpisode(body, "patrimonio-secreto-dublado", 1, New().MediaHosts)
	if err != nil || !ep.Playable || !ep.HLS || ep.MediaURL != "https://stream.narto-drama.com/e/m/public-720" {
		t.Fatal("public HLS alternatives must prevent incompatible-format rejection", err)
	}
	detail, err := ParseDetail("const episodeItemsRaw = ["+body+"];", catalog.Series{Slug: "patrimonio-secreto-dublado"}, New().MediaHosts)
	if err != nil || !detail.Episodes[0].Playable || !detail.Episodes[0].HLS || detail.Episodes[0].MediaURL != ep.MediaURL {
		t.Fatal("detail and renewal disagree on public HLS alternatives", err)
	}
}

func TestPublicVariantSelectionKeepsFormatAndSafety(t *testing.T) {
	cases := []struct {
		name, address, codec string
		height               int
		want                 string
		hls                  bool
	}{
		{"opaque HLS", "https://stream.narto-drama.com/e/m/720", "AVC", 720, "https://stream.narto-drama.com/e/m/720", true},
		{"HLS extension", "https://cdn.netshort.com/public/playlist.m3u8", "h264", 720, "https://cdn.netshort.com/public/playlist.m3u8", true},
		{"MP4", "https://moviebox-edge.narto-drama.com/video.mp4", "h264", 720, "https://moviebox-edge.narto-drama.com/video.mp4", false},
		{"lookalike", "https://stream.narto-drama.com.evil.test/e/m/a", "h264", 720, "", true},
		{"HTTP", "http://stream.narto-drama.com/e/m/a", "h264", 720, "", true},
		{"userinfo", "https://user@stream.narto-drama.com/e/m/a", "h264", 720, "", true},
		{"port", "https://stream.narto-drama.com:444/e/m/a", "h264", 720, "", true},
		{"encrypted", "https://stream.narto-drama.com/video.encrypt.m3u8", "h264", 720, "", true},
		{"unsupported", "https://stream.narto-drama.com/e/p/a", "h264", 720, "", true},
		{"HEVC", "https://stream.narto-drama.com/e/m/a", "hevc", 720, "", true},
		{"too high", "https://stream.narto-drama.com/e/m/a", "h264", 1081, "", true},
		{"zero", "https://stream.narto-drama.com/e/m/a", "h264", 0, "", true},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			var raw map[string]any
			if err := json.Unmarshal([]byte(fixture(t, "patrimonio-renewal.json")), &raw); err != nil {
				t.Fatal(err)
			}
			variants := raw["multi_resolutions"].([]any)
			variant := variants[1].(map[string]any)
			variant["stream_url"], variant["codec"], variant["resolution"] = tc.address, tc.codec, tc.height
			raw["direct_play_is_hls"] = !tc.hls
			body, err := json.Marshal(raw)
			if err != nil {
				t.Fatal(err)
			}
			ep, err := ParseRefreshedEpisode(string(body), "story", 1, New().MediaHosts)
			want := tc.want
			if want == "" {
				want = "https://stream.narto-drama.com/e/m/public-540"
			}
			if err != nil || !ep.Playable || ep.MediaURL != want || ep.HLS != tc.hls {
				t.Fatal("variant selection lost public fallback or format", err)
			}
		})
	}
	body := fixture(t, "patrimonio-renewal.json")
	ep, err := ParseRefreshedEpisode(body, "story", 1, []string{"wolftv.online"})
	if err != nil || ep.Playable {
		t.Fatal("variants bypassed configured media hosts", err)
	}
	body = strings.Replace(body, `"direct_audio_url": ""`, `"direct_audio_url": "https://stream.narto-drama.com/audio.mp4"`, 1)
	ep, err = ParseRefreshedEpisode(body, "story", 1, New().MediaHosts)
	if err != nil || ep.Playable {
		t.Fatal("separate audio no longer rejected", err)
	}
}
