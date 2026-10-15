package studio.narto.android.source

import org.jsoup.Jsoup
import org.json.JSONTokener
import org.json.JSONArray
import org.json.JSONObject
import studio.narto.android.model.Detail
import studio.narto.android.model.Episode
import studio.narto.android.model.Series

object DetailParser {
    private fun string(v: JSONObject, key: String) = if (v.isNull(key)) "" else v.optString(key)
    fun parse(html: String, series: Series): Detail {
        val doc = Jsoup.parse(html)
        var synopsis = doc.selectFirst(".synopsis-text, .movie-synopsis, .desktop-synopsis, .desktop-intro, .info-intro, .movie-desc")?.text().orEmpty()
        if (synopsis.isEmpty()) doc.select("script[type=application/ld+json]").forEach {
            runCatching { JSONObject(it.data()) }.getOrNull()?.let { v ->
                if (v.optString("@type") == "VideoObject") synopsis = v.optString("description")
            }
        }
        val match = Regex("\\bconst\\s+episodeItemsRaw\\s*=\\s*").find(html)
            ?: throw SourceFailure("O contrato de episódios da fonte mudou")
        val raw = JSONTokener(html.substring(match.range.last + 1)).nextValue() as? JSONArray
            ?: throw SourceFailure("Episódios inválidos")
        require(raw.length() in 1..5000)
        val seen = mutableSetOf<Int>()
        val episodes = (0 until raw.length()).map { i ->
            val v = raw.getJSONObject(i)
            val number = v.getInt("route_episode_number")
            require(number in 1..5000 && seen.add(number))
            episode(v, number)
        }.sortedBy { it.number }
        val title = doc.selectFirst("h1.movie-title, h1")?.text().orEmpty().ifBlank { series.title }
        val metadata = SourceMetadata.read(doc, series.copy(title = title))
        return Detail(metadata.copy(title = series.title, synopsis = synopsis.ifBlank { series.synopsis }, episodeCount = episodes.size), episodes)
    }
    fun renewed(body: String, number: Int): Episode {
        val raw = JSONObject(body)
        require(raw.optBoolean("ok") && raw.optInt("episode_number") == number && number in 1..5000)
        raw.put("is_playable", true)
        return episode(raw, number).copy(resolvedAt = System.currentTimeMillis())
    }
    private fun episode(v: JSONObject, number: Int): Episode {
        val direct = string(v, "direct_play_url")
        var media = if (Policy.media(direct)) direct else string(v, "play_url")
        val resolutions = v.optJSONArray("multi_resolutions") ?: JSONArray()
        require(resolutions.length() <= 20)
        val compatible = (0 until resolutions.length()).map { resolutions.getJSONObject(it) }.filter {
            it.optInt("resolution") in 1..720 && it.optString("codec").lowercase() in setOf("h264", "avc") &&
                Policy.media(it.optString("stream_url")) && it.optString("stream_url").contains(".mp4")
        }.maxByOrNull { it.optInt("resolution") }
        if (compatible != null) media = compatible.getString("stream_url")
        if (!Policy.media(media) || media.contains(".encrypt.") || string(v, "direct_audio_url").isNotEmpty()) media = ""
        val subtitle = string(v, "direct_subtitle_url").takeIf(Policy::media)
            ?: string(v, "subtitle_url").takeIf(Policy::media).orEmpty()
        return Episode(number, v.optString("title").ifBlank { "Episódio $number" },
            v.optBoolean("is_playable") && media.isNotEmpty(), media, subtitle,
            (compatible == null && v.optBoolean("direct_play_is_hls")) || media.contains(".m3u8"))
    }

}
