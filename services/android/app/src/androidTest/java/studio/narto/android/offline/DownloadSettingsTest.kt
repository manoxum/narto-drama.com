package studio.narto.android.offline

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Episode
import studio.narto.android.playback.PlaybackSettings
import java.util.UUID

@androidx.media3.common.util.UnstableApi
class DownloadSettingsTest {
    @Test fun disablingAutomaticDownloadsPausesTemporaryJobsAndPreservesManualFiles() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = PlaybackSettings(context)
        val previous = settings.preload
        val store = OfflineStore(context)
        val slug = "download-settings-${UUID.randomUUID()}"
        val temporary = Episode(1, "Temporary", true, "", "", false)
        val manual = temporary.copy(number = 2)
        try {
            store.save(slug, temporary, false, "queued", 512)
            store.save(slug, manual, true, "ready", 1024)
            settings.preload = false
            val deadline = System.currentTimeMillis() + 5000
            while (store.find(slug, 1)?.state != "paused" && System.currentTimeMillis() < deadline) Thread.sleep(50)
            assertEquals("paused", store.find(slug, 1)?.state)
            assertFalse(store.find(slug, 1)!!.pinned)
            assertNull(store.ready(slug, 1))
            assertEquals("ready", store.find(slug, 2)?.state)
            assertTrue(store.find(slug, 2)!!.pinned)
            assertEquals(1024L, store.find(slug, 2)!!.bytes)
            assertFalse(PlaybackSettings(context).preload)
        } finally { store.remove(slug, 1); store.remove(slug, 2); settings.preload = previous }
    }
}
