package studio.narto.android.source

import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import studio.narto.android.model.Series
import java.net.URI

class ReportedSourceTest {
    // Diagnostics expose only hostnames, never provider tickets or signed URLs.
    private fun hosts(raw: JSONObject) = listOf("play_url", "direct_play_url").map {
        runCatching { URI(raw.optString(it)).host }.getOrNull()
    }.joinToString(",")
    @Test fun dubbedWealthTitleDetailAndRenewalArePlayableOnDevice() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("live_source") == "1")
        val http = SourceHttp()
        try {
            val html = http.get(Policy.detail("meu-dom-da-riqueza-dublado"))
            val match = Regex("\\bconst\\s+episodeItemsRaw\\s*=\\s*").find(html)!!
            val raw = JSONTokener(html.substring(match.range.last + 1)).nextValue() as JSONArray
            val detail = DetailParser.parse(html, Series("meu-dom-da-riqueza-dublado", "Meu Dom da Riqueza(Dublado)"))
            assertEquals(40, detail.episodes.size)
            assertTrue("Detail rejected hosts: ${hosts(raw.getJSONObject(0))}", detail.episodes.first().playable)
            val body = http.get(Policy.renewal("meu-dom-da-riqueza-dublado", 1), true)
            assertTrue("Renewal rejected hosts: ${hosts(JSONObject(body))}", DetailParser.renewed(body, 1).playable)
        } finally { http.close() }
    }
}
