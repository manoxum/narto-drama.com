package studio.narto.android.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.UUID
import studio.narto.android.model.*
import studio.narto.android.pairing.ExchangeCodec

@RunWith(AndroidJUnit4::class)
class HistoryTest {
    @Test fun renewedMediaCacheIsPerEpisodeAndInvalidationKeepsProgress() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "streams-${UUID.randomUUID()}.db"
        val local = LocalDatabase(context, name)
        try {
            val episodes = EpisodeStore(local); val history = HistoryStore(local, episodes)
            local.save(listOf(Series("story", "Story")))
            val now = System.currentTimeMillis()
            val renewed = Episode(1, "One", true, "https://moviebox-edge.narto-drama.com/hd/video.mp4", "", false, now)
            episodes.ensure("story", renewed, now + 1200000, true)
            episodes.ensure("story", renewed.copy(number = 2, resolvedAt = 0), now + 1200000, true)
            history.record(Progress("story", 1, 30.0, 100.0, false, now))
            assertNotNull(episodes.freshEpisode("story", 1)); assertNull(episodes.freshEpisode("story", 2))
            local.writableDatabase.execSQL("UPDATE episodes SET expires=0")
            assertNull(episodes.freshEpisode("story", 1))
            assertEquals(30.0, history.resume("story", 1), .001)
        } finally { local.close(); context.deleteDatabase(name) }
    }
    @Test fun sqlitePersistsIsolatedProgressAndFollowsAndRejectsStaleUpdates() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-${UUID.randomUUID()}.db"
        val local = LocalDatabase(context, name)
        try {
            val episodes = EpisodeStore(local); val history = HistoryStore(local, episodes)
            local.save(listOf(Series("test-story", "Uma História")))
            episodes.save(Detail(local.series("test-story")!!, listOf(Episode(1, "One", true, "https://dramabox-stream.narto-drama.com/public.mp4", "", false))))
            val now = System.currentTimeMillis()
            history.record(Progress("test-story", 1, 30.0, 100.0, false, now))
            history.follow(Follow("test-story", true, now))
            history.record(Progress("test-story", 1, 1.0, 100.0, false, now - 1000))
            assertEquals(30.0, history.resume("test-story", 1), 0.001)
            val snapshot = JSONObject().put("progress", JSONArray().put(JSONObject().put("slug", "test-story").put("title", "Uma História")
                .put("episode", 1).put("position", 50).put("duration", 100).put("completed", false).put("observed_at", Instant.ofEpochMilli(now + 1000).toString())))
                .put("follows", JSONArray().put(JSONObject().put("slug", "test-story").put("title", "Uma História").put("followed", false)
                    .put("observed_at", Instant.ofEpochMilli(now + 1000).toString())))
            repeat(2) { ExchangeCodec.merge(snapshot, local, history) }
            assertEquals(1, history.progress().size); assertEquals(50.0, history.resume("test-story", 1), 0.001)
            assertFalse(history.follows().single().followed)
            assertTrue(episodes.detail("test-story", true)!!.episodes.single().playable)
            local.close()
            val reopened = LocalDatabase(context, name)
            try { assertEquals(50.0, HistoryStore(reopened, EpisodeStore(reopened)).resume("test-story", 1), 0.001) }
            finally { reopened.close() }
        } finally { local.close(); context.deleteDatabase(name) }
    }
}
