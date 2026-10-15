package studio.narto.android.source

import org.jsoup.Jsoup
import org.json.JSONObject
import studio.narto.android.model.Series

data class CatalogPage(val items: List<Series>, val next: String?)
data class SearchPage(val items: List<Series>, val partial: Boolean)
object CatalogParser {
    fun page(html: String): CatalogPage {
        val doc = Jsoup.parse(html, Policy.BASE)
        val items = doc.select("article.card").mapNotNull { card ->
            val slug = Policy.slug(card.selectFirst("a.card-link-overlay")?.attr("href") ?: "") ?: return@mapNotNull null
            val title = card.selectFirst("h3.title")?.text()?.trim().orEmpty()
            if (title.isEmpty()) return@mapNotNull null
            val poster = Policy.resolve(card.selectFirst("img.poster")?.attr("src").orEmpty())
            SourceMetadata.read(card, Series(slug, title, poster = poster.takeIf(Policy::poster).orEmpty(),
                tags = card.select(".movie-tag, .movie-genre").map { it.text().removePrefix("#").trim() },
                episodeCount = Regex("\\d+").find(card.selectFirst(".episode-badge")?.text().orEmpty())?.value?.toIntOrNull() ?: 0))
        }.distinctBy { it.slug }
        require(items.isNotEmpty()) { "Não foi possível ler o catálogo da fonte" }
        val next = doc.selectFirst("[rel=next]")?.attr("href")?.let(Policy::resolve)?.takeIf(Policy::source)
        return CatalogPage(items, next)
    }
    fun search(body: String): SearchPage {
        val data = JSONObject(body)
        require(data.optBoolean("ok")) { "Pesquisa indisponível na fonte" }
        val raw = data.optJSONArray("items") ?: throw SourceFailure("Pesquisa inválida")
        require(raw.length() <= 100)
        val items = (0 until raw.length()).mapNotNull { i ->
            val v = raw.getJSONObject(i)
            val slug = Policy.slug(v.optString("url")) ?: return@mapNotNull null
            val title = v.optString("title").trim()
            if (title.isEmpty()) return@mapNotNull null
            val poster = Policy.resolve(v.optString("poster_url"))
            SourceMetadata.title(Series(slug, title, v.optString("description"), poster.takeIf(Policy::poster).orEmpty(),
                Series.strings(v.optJSONArray("tags"))))
        }.distinctBy { it.slug }
        return SearchPage(items, (data.optJSONArray("failed_providers")?.length() ?: 0) > 0)
    }
}
