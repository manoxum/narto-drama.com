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
        val match = Regex("\\bconst\\s+episodeItemsRaw\\s*=\\s*").find(html)
        val explicitlyEmpty = doc.select("h1.movie-title").text().isNotBlank() &&
            doc.select(".episode-panel h2").text() == "Episódios (0)" &&
            doc.select(".episode-panel .episode-note").text().contains("Nenhum episódio disponível para este filme.")
        val raw = if (match == null) {
            if (!explicitlyEmpty) throw SourceFailure("O contrato de episódios da fonte mudou")
            JSONArray()
        } else {
            (JSONTokener(html.substring(match.range.last + 1)).nextValue() as? JSONArray
                ?: throw SourceFailure("Episódios inválidos")).also { require(it.length() in 1..5000) }
        }
        val seen = mutableSetOf<Int>()
        val episodes = (0 until raw.length()).map { i ->
            val v = raw.getJSONObject(i)
            val number = v.getInt("route_episode_number")
            require(number in 1..5000 && seen.add(number))
            episode(v, number)
        }.sortedBy { it.number }
        return Detail(DetailMetadata.read(doc, series).copy(episodeCount = episodes.size), episodes)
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
            val address = it.optString("stream_url")
            it.optInt("resolution") in 1..720 && it.optString("codec").lowercase() in setOf("h264", "avc") &&
                Policy.media(address) && !address.contains(".encrypt.") &&
                (address.contains(".mp4") || Policy.hls(address))
        }.maxByOrNull { it.optInt("resolution") }
        if (compatible != null) media = compatible.getString("stream_url")
        if (!Policy.media(media) || media.contains(".encrypt.") || string(v, "direct_audio_url").isNotEmpty()) media = ""
        val subtitles = v.optJSONArray("multi_subtitles") ?: JSONArray()
        val fallback = (0 until subtitles.length()).map { subtitles.getJSONObject(it) }
            .sortedByDescending { if (it.optString("language_code").lowercase().startsWith("pt")) 2 else if (it.optBoolean("is_default")) 1 else 0 }
            .firstNotNullOfOrNull { Policy.subtitle(it.optString("subtitle_url")).ifBlank { null } }.orEmpty()
        val subtitle = Policy.subtitle(string(v, "direct_subtitle_url")).ifBlank {
            Policy.subtitle(string(v, "subtitle_url")).ifBlank { fallback }
        }
        return Episode(number, v.optString("title").ifBlank { "Episódio $number" },
            v.optBoolean("is_playable") && media.isNotEmpty(), media, subtitle,
            (compatible == null && v.optBoolean("direct_play_is_hls")) || Policy.hls(media))
    }

}
