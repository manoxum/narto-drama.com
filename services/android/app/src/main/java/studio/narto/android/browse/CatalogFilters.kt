package studio.narto.android.browse

import org.json.JSONArray
import org.json.JSONObject
import studio.narto.android.model.Series

/** OR within genres, AND between fields; missing source data is never inferred. */
data class CatalogFilters(val genres: Set<String> = emptySet(), val audio: String = "",
    val year: Int = 0, val status: String = "", val sort: String = "") {
    val count get() = genres.size + (if (audio.isNotEmpty()) 1 else 0) + (if (year != 0) 1 else 0) + (if (status.isNotEmpty()) 1 else 0)
    fun accepts(s: Series) = (genres.isEmpty() || genres.any { it in s.tags }) &&
        (audio.isEmpty() || if (audio == "unknown") s.audio.isEmpty() else audio == s.audio) &&
        (status.isEmpty() || if (status == "unknown") s.status.isEmpty() else status == s.status) &&
        (year == 0 || if (year == -1) s.year == null else year == s.year)
    fun apply(items: List<Series>): List<Series> {
        val filtered = items.filter(::accepts)
        if (sort.isEmpty()) return filtered
        val comparator: Comparator<Series> = when (sort) {
            "recent" -> compareByDescending { it.discoveredAt }
            "oldest" -> compareBy { it.discoveredAt }
            "popular" -> compareBy(nullsLast(reverseOrder<Double>())) { it.popularity }
            "views" -> compareBy(nullsLast(reverseOrder<Long>())) { it.views }
            "year" -> compareBy(nullsLast(reverseOrder<Int>())) { it.year }
            "longest" -> compareBy(nullsLast(reverseOrder<Int>())) { it.episodeCount.takeIf { n -> n > 0 } }
            "shortest" -> compareBy(nullsLast(naturalOrder<Int>())) { it.episodeCount.takeIf { n -> n > 0 } }
            "title" -> compareBy { studio.narto.android.source.Ranking.normalize(it.title) }
            "title_desc" -> compareByDescending { studio.narto.android.source.Ranking.normalize(it.title) }
            else -> return filtered
        }
        return filtered.sortedWith(comparator.thenBy { it.slug })
    }
    fun json() = JSONObject().put("genres", JSONArray(genres.toList())).put("audio", audio).put("year", year)
        .put("status", status).put("sort", sort).toString()
    companion object {
        val audioOptions = listOf("" to "Qualquer áudio", "dubbed" to "Dublado", "subtitled" to "Legendado", "original" to "Áudio original", "unknown" to "Não informado")
        val statusOptions = listOf("" to "Qualquer estado", "completed" to "Completo", "ongoing" to "Em lançamento", "unknown" to "Não informado")
        val sortOptions = listOf("" to "Relevância", "recent" to "Adicionados recentemente", "year" to "Ano mais recente", "popular" to "Populares na fonte",
            "views" to "Mais vistos na fonte", "longest" to "Mais longos · episódios", "shortest" to "Mais curtos · episódios", "title" to "Título A–Z", "title_desc" to "Título Z–A", "oldest" to "Adicionados há mais tempo")
        fun parse(raw: String): CatalogFilters = runCatching {
            val v = JSONObject(raw)
            CatalogFilters(Series.strings(v.optJSONArray("genres")).filter { it.length in 1..100 }.take(20).toSet(),
                v.optString("audio").takeIf { s -> audioOptions.any { it.first == s } }.orEmpty(),
                v.optInt("year").takeIf { it in 1900..2100 || it == -1 } ?: 0,
                v.optString("status").takeIf { s -> statusOptions.any { it.first == s } }.orEmpty(),
                v.optString("sort").takeIf { s -> sortOptions.any { it.first == s } }.orEmpty())
        }.getOrDefault(CatalogFilters())
    }
}
data class CatalogFacets(val genres: List<String> = emptyList(), val years: List<Int> = emptyList(),
    val views: Boolean = false, val popularity: Boolean = false) {
    companion object {
        fun from(items: List<Series>) = CatalogFacets(items.flatMap { it.tags }.distinct().sorted(),
            items.mapNotNull { it.year }.distinct().sortedDescending(), items.any { it.views != null }, items.any { it.popularity != null })
    }
}
