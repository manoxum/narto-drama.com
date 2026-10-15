package source

import (
	"narto.studio/backend/internal/catalog"
	"testing"
)

func TestDirectPublicMediaPreferredOverSourceProxy(t *testing.T) {
	html := `<script>const episodeItemsRaw = [{"route_episode_number":1,"is_playable":true,"play_url":"/e/m/provider","direct_play_url":"https://bsyvideo.wolftv.online/video.m3u8","direct_play_is_hls":true,"direct_subtitle_url":"https://bsyvideo.wolftv.online/subtitle.vtt"}];</script>`
	d, err := ParseDetail(html, catalog.Series{Slug: "test"}, []string{"wolftv.online"})
	if err != nil || !d.Episodes[0].Playable || d.Episodes[0].MediaURL != "https://bsyvideo.wolftv.online/video.m3u8" || d.Episodes[0].SubtitleURL == "" {
		t.Fatal("public direct URL lost", err)
	}
}
func TestEncryptedAndSeparateAudioUnsupported(t *testing.T) {
	for _, extra := range []string{`"play_url":"https://bsyvideo.wolftv.online/video.encrypt.mp4"`, `"play_url":"https://bsyvideo.wolftv.online/video.m3u8","direct_audio_url":"https://bsyvideo.wolftv.online/audio.mp4"`} {
		d, err := ParseDetail(`<script>const episodeItemsRaw = [{"route_episode_number":1,"is_playable":true,`+extra+`}];</script>`, catalog.Series{}, []string{"wolftv.online"})
		if err != nil || d.Episodes[0].Playable {
			t.Fatal("unsupported media admitted", err)
		}
	}
}

func TestPublicMovieboxCompatibleResolutionPreferred(t *testing.T) {
	html := `<script>const episodeItemsRaw = [{"route_episode_number":1,"is_playable":true,"play_url":"https://stream-e1.narto-drama.com/e/p/old","direct_play_url":"https://moviebox-edge.narto-drama.com/default/video.mp4","multi_resolutions":[{"resolution":480,"codec":"h264","stream_url":"https://moviebox-edge.narto-drama.com/low/video.mp4"},{"resolution":720,"codec":"h264","stream_url":"https://moviebox-edge.narto-drama.com/hd/video.mp4"},{"resolution":1080,"codec":"h264","stream_url":"https://moviebox-edge.narto-drama.com/default/video.mp4"}]}];</script>`
	d, err := ParseDetail(html, catalog.Series{Slug: "test"}, New().MediaHosts)
	if err != nil || d.Episodes[0].MediaURL != "https://moviebox-edge.narto-drama.com/hd/video.mp4" || d.Episodes[0].HLS {
		t.Fatal("fresh compatible MP4 variant not selected", err)
	}
}

func TestSharedEpisodeRenewalContract(t *testing.T) {
	body := fixture(t, "renewal.json")
	episode, err := ParseRefreshedEpisode(body, "story", 1, New().MediaHosts)
	if err != nil || !episode.Playable || episode.MediaURL != "https://moviebox-edge.narto-drama.com/hd/video.mp4" || episode.HLS {
		t.Fatal("public renewal contract", err)
	}
	if _, err = ParseRefreshedEpisode(body, "story", 2, New().MediaHosts); err == nil {
		t.Fatal("renewal accepted a different episode")
	}
}
