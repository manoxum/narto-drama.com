package studio.narto.android.offline

import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Episode
import java.util.UUID

@androidx.media3.common.util.UnstableApi
class SavedSubtitleTest {
    @Test fun repairsOnlyTheCaptionAndRetainsVideoPinAndRetentionWithoutNetwork() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val name="subtitle-repair-${UUID.randomUUID()}"
        val store=OfflineStore(context,name)
        val slug=name
        val episode=Episode(1,"One",true,"https://edge.narto-drama.com/old-video.mp4","",false)
        val subtitle="https://edge.narto-drama.com/e/s/test-fixture"
        val data="WEBVTT\n\n00:00.000 --> 00:59.000\nTest\n".toByteArray()
        try {
            store.save(slug,episode,true,"ready",100)
            val before=store.find(slug,1)!!
            val factory=MediaStorage.factory(context,slug,1).setUpstreamDataSourceFactory(DataSource.Factory {ByteArrayDataSource(data)})
            val repaired=SavedPlayback.repair(context,before,store,factory){subtitle}
            val after=store.find(slug,1)!!
            assertEquals(episode.media,repaired.media); assertEquals(subtitle,repaired.subtitle)
            assertTrue(after.pinned); assertEquals(before.completedAt,after.completedAt); assertEquals(before.watchedAt,after.watchedAt)
            val offline=MediaStorage.factory(context,slug,1,network=false).createDataSource()
            offline.open(DataSpec.Builder().setUri(subtitle).build())
            val bytes=ByteArray(data.size)
            assertEquals(data.size,offline.read(bytes,0,bytes.size));offline.close()
            assertArrayEquals(data,bytes)
            store.save(slug,episode,true,"ready",100)
            val failed=SavedPlayback.repair(context,store.find(slug,1)!!,store,factory){error("source unavailable")}
            assertEquals(episode,failed);assertEquals("ready",store.find(slug,1)!!.state)
        } finally {MediaStorage.remove(context,slug,1);context.deleteSharedPreferences(name)}
    }
}
