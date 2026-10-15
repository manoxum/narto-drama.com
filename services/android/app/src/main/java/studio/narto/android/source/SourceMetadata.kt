package studio.narto.android.source

import org.jsoup.nodes.Element
import org.json.JSONObject
import studio.narto.android.model.Series

/** Parse only explicit source labels / structured TVSeries data. */
object SourceMetadata {
    private val yearLabel = Regex("\\(((?:19|20)[0-9]{2})\\)\\s*$")
    private val dubLabel = Regex("^\\s*\\((dubbing|dublado|dublada|doblado|doblada|dobrado|dubbed)\\)", RegexOption.IGNORE_CASE)
    private fun year(raw: String) = raw.toIntOrNull()?.takeIf { it in 1900..2100 }
    private fun status(raw: String) = when (raw.trim().lowercase()) {
        "completed", "complete", "completo", "concluído", "concluido", "finalizado", "ended" -> "completed"
        "ongoing", "em lançamento", "em lancamento", "em andamento", "releasing" -> "ongoing"
        else -> ""
    }
    fun title(series: Series): Series = series.copy(
        year = yearLabel.find(series.title)?.groupValues?.get(1)?.let(::year) ?: series.year,
        audio = if (dubLabel.containsMatchIn(series.title)) "dubbed" else series.audio)
    fun read(node: Element, series: Series): Series {
        var s = title(series).copy(
            year = year(node.attr("data-year")) ?: title(series).year,
            audio = node.attr("data-audio").takeIf { it in setOf("dubbed", "subtitled", "original") } ?: title(series).audio,
            status = status(node.attr("data-status").ifEmpty { node.selectFirst(".status-badge")?.text().orEmpty() }).ifEmpty { series.status },
            views = node.attr("data-views").toLongOrNull()?.takeIf { it >= 0 } ?: series.views,
            popularity = node.attr("data-popularity").toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: series.popularity)
        node.select("script[type=application/ld+json]").forEach { element ->
            val v = runCatching { JSONObject(element.data()) }.getOrNull() ?: return@forEach
            if (v.optString("@type") != "TVSeries") return@forEach
            val published = v.optString("datePublished").take(4).let(::year)
                ?: yearLabel.find(v.optString("name"))?.groupValues?.get(1)?.let(::year)
            val rating = v.optJSONObject("aggregateRating")?.optDouble("ratingCount")?.takeIf { it.isFinite() && it >= 0 }
            s = s.copy(year = s.year ?: published, status = status(v.optString("creativeWorkStatus")).ifEmpty { s.status }, popularity = rating ?: s.popularity)
            val stats = v.optJSONArray("interactionStatistic")
            for (i in 0 until (stats?.length() ?: 0)) {
                val stat = stats!!.optJSONObject(i) ?: continue
                if (stat.optString("interactionType").endsWith("WatchAction") && !stat.isNull("userInteractionCount")) {
                    s = s.copy(views = stat.optLong("userInteractionCount", -1).takeIf { it >= 0 } ?: s.views)
                }
            }
        }
        return s
    }
}
