package studio.narto.android.source

import org.jsoup.nodes.Document
import org.json.JSONArray
import org.json.JSONObject
import studio.narto.android.model.Series

/** Current series fields from public markup; missing or unsafe values retain the local value. */
object DetailMetadata {
    fun read(doc: Document, previous: Series): Series {
        val data = doc.select("script[type=application/ld+json]").mapNotNull {
            runCatching { JSONObject(it.data()) }.getOrNull()
        }.filter { it.optString("@type") in setOf("TVSeries", "VideoObject") }
        val series = data.firstOrNull { it.optString("@type") == "TVSeries" }
        val title = doc.selectFirst("h1.movie-title, h1.desktop-title, h1")?.text().orEmpty()
            .ifBlank { series?.let { string(it, "name") }.orEmpty() }.ifBlank { previous.title }
        val synopsis = doc.selectFirst(".synopsis-text, .movie-synopsis, .desktop-synopsis, .desktop-intro, .info-intro, .movie-desc")
            ?.text().orEmpty().ifBlank { data.firstNotNullOfOrNull { string(it, "description").takeIf(String::isNotBlank) }.orEmpty() }
        val images = doc.select("img.desktop-cover, img.info-cover, img.movie-poster, .movie-poster img, img.poster").map {
            it.attr("src").ifBlank { it.attr("data-src") }
        } + doc.select("meta[property=og:image], meta[property=og:image:secure_url]").map { it.attr("content") } +
            data.map { image(it.opt("image")) }
        val poster = images.filter(String::isNotBlank).map(Policy::resolve).firstOrNull(Policy::poster).orEmpty()
        val tags = doc.select(".movie-tag, .movie-genre, .desktop-tags > *, .info-tags > *")
            .map { it.text().removePrefix("#").trim() }.filter(String::isNotBlank).distinct()
            .ifEmpty { genres(series?.opt("genre")) }
        val current = previous.copy(title = title, synopsis = synopsis.ifBlank { previous.synopsis },
            poster = poster.ifBlank { previous.poster }, tags = tags.ifEmpty { previous.tags })
        val container = doc.selectFirst(".desktop-movie-detail, .movie-detail, .info-main") ?: doc
        return SourceMetadata.read(doc, SourceMetadata.read(container, current))
    }
    private fun image(value: Any?): String = when (value) {
        is String -> value
        is JSONObject -> string(value, "url").ifBlank { string(value, "contentUrl") }
        is JSONArray -> if (value.length() > 0) image(value.opt(0)) else ""
        else -> ""
    }
    private fun string(value: JSONObject, key: String) = if (value.isNull(key)) "" else value.optString(key)
    private fun genres(value: Any?): List<String> = when (value) {
        is String -> listOf(value).filter(String::isNotBlank)
        is JSONArray -> (0 until value.length()).mapNotNull { (value.opt(it) as? String)?.takeIf(String::isNotBlank) }
        else -> emptyList()
    }
}
