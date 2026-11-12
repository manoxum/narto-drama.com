package studio.narto.android.source

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Series
import studio.narto.android.model.Episode
import studio.narto.android.model.Progress
import studio.narto.android.storage.LocalDatabase
import studio.narto.android.storage.EpisodeStore
import studio.narto.android.storage.HistoryStore
import java.util.UUID

class MetadataCacheTest {
    @Test fun mediaPolicyUpgradeInvalidatesRejectedDetailsAndPreservesHistoryOnce() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "media-policy-${UUID.randomUUID()}"
        val cache = context.getSharedPreferences(name, 0)
        val local = LocalDatabase(context, "$name.db")
        try {
            val episodes = EpisodeStore(local); val history = HistoryStore(local, episodes)
            local.save(listOf(Series("story", "Story")))
            val now = System.currentTimeMillis()
            episodes.ensure("story", Episode(1,"One",false,"","",true), now + 1200000, true)
            history.record(Progress("story",1,30.0,100.0,false,now))
            cache.edit().putString("media-policy", "android-public-media-parser-v7-subtitles:" + Policy.mediaHosts.sorted().joinToString(",")).putInt("metadata-version",1)
                .putLong("detail:story",now).putLong("search:story",now).commit()
            CatalogRepository(context,local,episodes,name).close()
            assertFalse(cache.contains("detail:story")); assertNull(episodes.freshEpisode("story",1))
            assertEquals(now,cache.getLong("search:story",0)); assertEquals(30.0,history.resume("story",1),.001)
            assertEquals(1,episodes.detail("story")!!.episodes.size)
            episodes.ensure("story", Episode(1,"One",true,"https://stream.narto-drama.com/v.m3u8","",true,now), now + 1200000, true)
            cache.edit().putLong("detail:story",now).commit()
            CatalogRepository(context,local,episodes,name).close()
            assertEquals(now,cache.getLong("detail:story",0)); assertNotNull(episodes.freshEpisode("story",1))
        } finally { local.close(); context.deleteDatabase("$name.db"); context.deleteSharedPreferences(name) }
    }
    @Test fun metadataUpgradeInvalidatesOnlyOldDetailTtlsOnce() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "metadata-${UUID.randomUUID()}"
        val cache = context.getSharedPreferences(name, 0)
        val local = LocalDatabase(context, "$name.db")
        try {
            val episodes = EpisodeStore(local); val history = HistoryStore(local, episodes)
            local.save(listOf(Series("story", "Story")))
            val now = System.currentTimeMillis()
            episodes.ensure("story", Episode(1,"One",true,"https://moviebox-edge.narto-drama.com/v.mp4","",false,now), now + 1200000, true)
            history.record(Progress("story",1,30.0,100.0,false,now))
            cache.edit().putString("media-policy", Policy.mediaCacheKey)
                .putInt("metadata-version",0).putLong("detail:story",now).putLong("search:story",now).commit()
            CatalogRepository(context,local,episodes,name).close()
            assertFalse(cache.contains("detail:story")); assertEquals(now,cache.getLong("search:story",0)); assertEquals(1,cache.getInt("metadata-version",0))
            assertNotNull(episodes.freshEpisode("story",1)); assertEquals(30.0,history.resume("story",1),.001)
            cache.edit().putLong("detail:story",now).commit()
            CatalogRepository(context,local,episodes,name).close()
            assertEquals(now,cache.getLong("detail:story",0)); assertNotNull(episodes.freshEpisode("story",1))
        } finally { local.close(); context.deleteDatabase("$name.db"); context.deleteSharedPreferences(name) }
    }
}
