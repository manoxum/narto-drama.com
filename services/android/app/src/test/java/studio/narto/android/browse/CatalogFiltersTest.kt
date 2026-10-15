package studio.narto.android.browse

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import org.jsoup.Jsoup
import studio.narto.android.model.Series
import studio.narto.android.source.CatalogParser
import studio.narto.android.source.SourceMetadata
import studio.narto.android.source.Ranking

class CatalogFiltersTest {
    private val a = Series("a", "Destino Alfa", tags = listOf("Romance"), episodeCount = 80,
        year = 2025, audio = "dubbed", status = "completed", views = 40, popularity = 8.5, discoveredAt = 200)
    private val b = Series("b", "Destino Beta", tags = listOf("Fantasia"), episodeCount = 20,
        year = 2024, audio = "original", status = "ongoing", views = 90, popularity = 9.1, discoveredAt = 100)
    private val c = Series("c", "Destino Gama", discoveredAt = 50)
    private val items = listOf(c, b, a)
    @Test fun combinesGenresAudioYearAndStatusWithoutAssumingMissingMetadata() {
        val f = CatalogFilters(setOf("Romance", "Fantasia"), "dubbed", 2025, "completed")
        assertEquals(listOf(a), f.apply(items))
        assertEquals(listOf(a), f.apply(Ranking.rank("destno alfa", items)))
        assertEquals(listOf(c), CatalogFilters(audio = "unknown", year = -1, status = "unknown").apply(items))
        assertTrue(CatalogFilters(genres = setOf("Inexistente")).apply(items).isEmpty())
        assertEquals(listOf(b), CatalogFilters(status = "ongoing").apply(items))
    }
    @Test fun everyOrderingIsStableAndMissingValuesComeLast() {
        val expected = mapOf("views" to listOf(b,a,c), "popular" to listOf(b,a,c), "longest" to listOf(a,b,c),
            "shortest" to listOf(b,a,c), "year" to listOf(a,b,c), "title" to listOf(a,b,c), "title_desc" to listOf(c,b,a),
            "recent" to listOf(a,b,c), "oldest" to listOf(c,b,a))
        expected.forEach { (sort, order) ->
            assertEquals(sort, order, CatalogFilters(sort = sort).apply(items))
            assertEquals(sort, order, CatalogFilters(sort = sort).apply(items.reversed()))
        }
        assertEquals(items, CatalogFilters().apply(items))
        assertEquals(listOf("a","b","c"), CatalogFilters(sort = "views").apply(listOf(c.copy(views = 40),b.copy(views = 40),a)).map { it.slug })
    }
    @Test fun preferencesAndMetadataRoundTripAndRejectInvalidStoredValues() {
        val f = CatalogFilters(setOf("Romance"), "dubbed", 2025, "completed", "views")
        assertEquals(f, CatalogFilters.parse(f.json()))
        assertEquals(CatalogFilters(), CatalogFilters.parse("bad json"))
        assertEquals(CatalogFilters(), CatalogFilters.parse("{\"audio\":\"x\",\"status\":\"x\",\"sort\":\"x\",\"year\":3000}"))
        assertEquals(a.copy(discoveredAt = 0), Series.parse(a.json()))
        assertNull(Series.parse(JSONObject("{\"slug\":\"x\",\"title\":\"X\"}")).year)
    }
    @Test fun sharedExplicitSourceMetadataAndMissingFields() {
        val html = javaClass.classLoader!!.getResource("metadata.html")!!.readText()
        val parsed = CatalogParser.page(html).items
        assertEquals(2025, parsed[0].year); assertEquals("dubbed", parsed[0].audio); assertEquals("completed", parsed[0].status)
        assertEquals(1200L, parsed[0].views); assertEquals(8.4, parsed[0].popularity!!, .001)
        assertEquals(listOf("Romance", "Fantasia"), parsed[0].tags)
        assertEquals(2024, parsed[1].year); assertEquals("dubbed", parsed[1].audio)
        assertNull(parsed[2].year); assertEquals("", parsed[2].audio); assertEquals("", parsed[2].status)
        assertNull(parsed[2].views); assertNull(parsed[2].popularity)
        val structured = Jsoup.parse("""<script type="application/ld+json">{"@type":"TVSeries","datePublished":"2023-01-01","creativeWorkStatus":"Em lançamento","aggregateRating":{"ratingCount":920},"interactionStatistic":[{"interactionType":"https://schema.org/WatchAction","userInteractionCount":700}]}</script>""")
        val metadata = SourceMetadata.read(structured, Series("test", "Test"))
        assertEquals(2023, metadata.year); assertEquals("ongoing", metadata.status); assertEquals(700L, metadata.views); assertEquals(920.0, metadata.popularity!!,.001)
    }
}
