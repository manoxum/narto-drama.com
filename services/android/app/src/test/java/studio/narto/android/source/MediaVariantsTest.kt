package studio.narto.android.source

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class MediaVariantsTest {
    private fun payload() = JSONObject(javaClass.classLoader!!.getResource("patrimonio-renewal.json")!!.readText())
    @Test fun supportedVariantsDetermineFormatInsteadOfTheDirectUrlFlag() {
        for ((address, hls) in listOf("https://stream.narto-drama.com/e/m/public-720" to true,
            "https://cdn.netshort.com/public/playlist.m3u8" to true,
            "https://moviebox-edge.narto-drama.com/public/video.mp4" to false)) {
            val raw = payload().put("direct_play_is_hls", !hls)
            raw.getJSONArray("multi_resolutions").getJSONObject(1).put("stream_url", address).put("codec", "AVC")
            val episode = DetailParser.renewed(raw.toString(), 1)
            assertTrue(episode.playable); assertEquals(address, episode.media); assertEquals(hls, episode.hls)
        }
    }
    @Test fun unsafeOrUnsupportedHigherVariantsCannotHideASafeLowerVariant() {
        for ((field, value) in listOf("stream_url" to "https://stream.narto-drama.com.evil.test/e/m/a",
            "stream_url" to "http://stream.narto-drama.com/e/m/a",
            "stream_url" to "https://user@stream.narto-drama.com/e/m/a",
            "stream_url" to "https://stream.narto-drama.com:444/e/m/a",
            "stream_url" to "https://stream.narto-drama.com/video.encrypt.m3u8",
            "stream_url" to "https://stream.narto-drama.com/e/p/unsupported",
            "codec" to "hevc", "resolution" to 1081, "resolution" to 0)) {
            val raw = payload()
            raw.getJSONArray("multi_resolutions").getJSONObject(1).put(field, value)
            val episode = DetailParser.renewed(raw.toString(), 1)
            assertTrue("Safe fallback lost for $field", episode.playable)
            assertEquals("https://stream.narto-drama.com/e/m/public-540", episode.media)
            assertTrue(episode.hls)
        }
    }
    @Test fun unapprovedOnlyAndSeparateAudioRemainRejected() {
        val raw = payload()
        val variants = raw.getJSONArray("multi_resolutions")
        for (i in 0 until variants.length()) variants.getJSONObject(i).put("stream_url", "https://evil.test/video.m3u8")
        assertFalse(DetailParser.renewed(raw.toString(), 1).playable)
        assertFalse(DetailParser.renewed(payload().put("direct_audio_url", "https://stream.narto-drama.com/audio.mp4").toString(), 1).playable)
    }
}
