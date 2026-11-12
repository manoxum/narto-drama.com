package studio.narto.android.home

import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.offline.Download
import studio.narto.android.offline.DownloadPolicy

class HomeSectionsTest {
    private val catalog = (1..5).map { Series("story-$it", "Story $it", tags = listOf(if (it % 2 == 0) "Romance" else "Vingança"), episodeCount = 4,
        audio = if (it == 2) "dubbed" else "", discoveredAt = it.toLong()) }
    private fun progress(slug: String, episode: Int, completed: Boolean, observed: Long) = Progress(slug, episode, 20.0, 100.0, completed, observed)
    @Test fun continuationUsesLatestProgressAndSkipsFinishedSeriesAndUnavailableEpisodes() {
        val history = listOf(progress("story-1", 1, false, 1), progress("story-1", 2, true, 5), progress("story-2", 3, false, 9), progress("story-3", 4, true, 10))
        val episodes = (1..4).map { Episode(it, "Episode $it", it != 3, "", "", false, resolvedAt = 1) }
        val shelves = HomeSections.build(catalog, history, emptyList(), emptyList(), mapOf("story-1" to episodes))
        val continuing = shelves.single { it.title == "Continuar a assistir" }.items
        assertEquals("Em destaque", shelves.first().title)
        assertEquals(listOf("story-2", "story-1"), continuing.map { it.series.slug })
        assertEquals(listOf(3, 4), continuing.map { it.episode })
        assertEquals(.2, continuing[0].fraction!!, .001)
        assertTrue(shelves.single { it.title == "Vistas recentemente" }.items.any { it.series.slug == "story-3" })
    }
    @Test fun onlyCompleteUnexpiredFilesAppearAndEpisodesAreGroupedBySeries() {
        val now = 1_000_000_000L
        fun saved(slug: String, number: Int, pinned: Boolean, state: String = "ready", watched: Long = 0) =
            Download(slug, Episode(number, "Episode $number", true, "", "", false), pinned, state, 1024, now, watched)
        val downloads = listOf(saved("story-1", 2, true), saved("story-1", 3, true), saved("story-2", 1, false),
            saved("story-3", 1, false, watched = now - DownloadPolicy.WATCHED_RETENTION_MS), saved("story-4", 1, true, "downloading"))
        val shelves = HomeSections.build(catalog, emptyList(), listOf(Follow("story-5", true, now)), downloads, now = now)
        val offline = shelves.single { it.title == "Guardados offline" }.items
        assertEquals(1, offline.size); assertEquals(2, offline[0].episode)
        assertEquals("2 disponíveis · Ep. 2", offline[0].caption)
        assertEquals(listOf("story-2"), shelves.single { it.title == "Prontos para ver" }.items.map { it.series.slug })
        assertEquals(listOf("story-5"), shelves.single { it.title == "Minha lista" }.items.map { it.series.slug })
    }
    @Test fun catalogShelvesUseRealMetadataAndOmitEmptyPersonalSections() {
        val shelves = HomeSections.build(catalog, emptyList(), emptyList(), emptyList())
        assertEquals("story-5", shelves.single { it.title == "Adicionados recentemente" }.items.first().series.slug)
        assertTrue(shelves.none { it.title == "Em alta" })
        assertEquals(listOf("story-2"), shelves.single { it.title == "Séries dubladas" }.items.map { it.series.slug })
        assertTrue(shelves.none { it.title in listOf("Continuar a assistir", "Minha lista", "Guardados offline") })
        assertTrue(shelves.single { it.title == "Romance" }.items.all { "Romance" in it.series.tags })
        val published = HomeSections.build(catalog.map { if (it.slug == "story-2") it.copy(popularity = 12.0, status = "ongoing") else it }, emptyList(), emptyList(), emptyList())
        assertEquals(listOf("story-2"), published.single { it.title == "Em alta" }.items.map { it.series.slug })
        assertEquals(listOf("story-2"), published.single { it.title == "Em lançamento" }.items.map { it.series.slug })
    }
}
