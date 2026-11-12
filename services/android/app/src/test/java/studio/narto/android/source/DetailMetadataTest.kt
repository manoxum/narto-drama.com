package studio.narto.android.source

import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Series

class DetailMetadataTest {
    private val old = Series("story", "Título antigo", "Sinopse antiga", "https://edge.narto-drama.com/old.webp",
        listOf("Romance"), 1, year = 2020, audio = "original", status = "ongoing", views = 10, popularity = 1.0)
    private fun detail(html: String) = DetailParser.parse(html +
        """<script>const episodeItemsRaw = [{"route_episode_number":1},{"route_episode_number":2}];</script>""", old)

    @Test fun currentDetailReplacesTitleSynopsisCoverTagsAndExplicitMetadata() {
        val result = detail("""<article class="desktop-movie-detail" data-year="2026" data-audio="dubbed"
            data-status="completed" data-views="500" data-popularity="90">
            <h1 class="desktop-title">Título atualizado</h1><img class="desktop-cover" src="/assets/poster/new.webp">
            <div class="synopsis-text">Sinopse atualizada</div><div class="desktop-tags"><span>#Drama</span><span>Ação</span></div>
            </article>""").series
        assertEquals("Título atualizado", result.title); assertEquals("Sinopse atualizada", result.synopsis)
        assertEquals("https://edge.narto-drama.com/assets/poster/new.webp", result.poster)
        assertEquals(listOf("Drama", "Ação"), result.tags); assertEquals(2, result.episodeCount)
        assertEquals(2026, result.year); assertEquals("dubbed", result.audio); assertEquals("completed", result.status)
        assertEquals(500L, result.views); assertEquals(90.0, result.popularity!!, .001)
        assertEquals(old.slug, result.slug)
    }
    @Test fun structuredSeriesUpdatesPreviouslyKnownFieldsAndSupportsImageObjects() {
        val result = detail("""<script type="application/ld+json">{"@type":"TVSeries","name":"Novo nome",
            "description":"Nova descrição","image":{"url":"/new.webp"},"genre":["Suspense"],
            "datePublished":"2025-01-01","creativeWorkStatus":"completed"}</script>""").series
        assertEquals("Novo nome", result.title); assertEquals("Nova descrição", result.synopsis)
        assertEquals("https://edge.narto-drama.com/new.webp", result.poster)
        assertEquals(listOf("Suspense"), result.tags); assertEquals(2025, result.year); assertEquals("completed", result.status)
    }
    @Test fun missingFieldsAndRejectedCoversPreserveLocalMetadata() {
        listOf("", "javascript:alert(1)", "http://edge.narto-drama.com/a.webp", "https://127.0.0.1/a.webp",
            "https://user@edge.narto-drama.com/a.webp", "https://edge.narto-drama.com:443/a.webp").forEach { url ->
            assertEquals(old.copy(episodeCount = 2), detail("<img class='desktop-cover' src='$url'>").series)
        }
        assertEquals("https://edge.narto-drama.com/og.webp",
            detail("<meta property='og:image' content='/og.webp'>").series.poster)
        assertEquals(old.copy(episodeCount = 2), detail("""<script type="application/ld+json">
            {"@type":"TVSeries","name":null,"description":null,"image":{"url":null},"genre":null}</script>""").series)
    }
}
