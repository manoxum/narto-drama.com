package studio.narto.android.source

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.storage.*
import java.util.UUID

class DetailReloadTest {
    @Test fun forcedDetailBypassesFreshCacheAndFailurePreservesStoredDataAndHistory() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "detail-reload-${UUID.randomUUID()}"
        val local = LocalDatabase(context, "$name.db")
        val episodes = EpisodeStore(local)
        val history = HistoryStore(local, episodes)
        val cache = context.getSharedPreferences(name, 0)
        var requests = 0
        var failure = false
        val repository = CatalogRepository(context, local, episodes, name, fetchDetail = { url ->
            assertEquals(Policy.detail("story"), url)
            requests++
            if (failure) throw SourceFailure("Sem ligação")
            """<article class="desktop-movie-detail" data-year="2026" data-status="completed"><h1 class="desktop-title">Título atualizado</h1>
                <img class="desktop-cover" src="/new.webp"><div class="synopsis-text">Sinopse atualizada</div>
                <div class="desktop-tags"><span>Drama</span></div></article><script>const episodeItemsRaw = [
                {"route_episode_number":1,"title":"Novo título"},
                {"route_episode_number":2,"title":"Novo episódio"}];</script>"""
        })
        try {
            episodes.save(Detail(Series("story", "Story", "Sinopse antiga"), listOf(Episode(1, "One", false, "", "", false))))
            val now = System.currentTimeMillis()
            history.record(Progress("story", 1, 30.0, 100.0, false, now))
            history.follow(Follow("story", true, now))
            cache.edit().putLong("detail:story", now).commit()
            fun identity() = local.readableDatabase.rawQuery("SELECT id,sid,uid FROM episodes WHERE number=1", null).use {
                assertTrue(it.moveToFirst()); listOf(it.getString(0), it.getString(1), it.getString(2))
            }
            val original = identity()
            assertEquals("Sinopse antiga", repository.detail("story").series.synopsis)
            assertEquals(0, requests)
            val fresh = repository.detail("story", force = true)
            assertEquals(1, requests); assertEquals("Sinopse atualizada", fresh.series.synopsis)
            assertEquals("Título atualizado", fresh.series.title); assertEquals("https://edge.narto-drama.com/new.webp", fresh.series.poster)
            assertEquals(listOf("Drama"), fresh.series.tags); assertEquals(2026, fresh.series.year); assertEquals("completed", fresh.series.status)
            assertEquals(listOf(1, 2), fresh.episodes.map { it.number })
            assertEquals("Novo título", fresh.episodes.first().title)
            assertEquals(original, identity())
            val checked = cache.getLong("detail:story", 0)
            failure = true
            try { repository.detail("story", force = true); fail("Forced refresh must report failure") }
            catch (error: SourceFailure) { assertEquals("Sem ligação", error.message) }
            assertEquals(2, requests); assertEquals(checked, cache.getLong("detail:story", 0))
            assertEquals(fresh, episodes.detail("story"))
            assertEquals(original, identity()); assertEquals(30.0, history.resume("story", 1), .001)
            assertTrue(history.follows().single().followed)
            cache.edit().putLong("detail:story", 1).commit()
            assertEquals(fresh, repository.detail("story"))
            assertEquals(3, requests)
        } finally {
            repository.close(); local.close(); context.deleteDatabase("$name.db"); context.deleteSharedPreferences(name)
        }
    }
}
