package studio.narto.android.offline

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Episode
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

class OfflineRecoveryTest {
    @Test fun connectivityLossResumesOnlyCompletedDownloadsAndCannotLoop() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext; val store = OfflineStore(context)
        val slug = "connectivity-test-" + UUID.randomUUID()
        val episode = Episode(1, "Offline", true, "https://stream.narto-drama.com/public/test.mp4", "", false)
        val recovered = AtomicInteger(); var loss: () -> Unit = {}; var recovery: OfflineRecovery? = null
        try {
            instrumentation.runOnMainSync { recovery = OfflineRecovery(context, slug, episode, { recovered.incrementAndGet() }, { event -> loss = event; {} }) }
            loss(); instrumentation.waitForIdleSync(); assertEquals(0, recovered.get())
            store.save(slug, episode, true, "ready")
            loss(); instrumentation.waitForIdleSync(); assertEquals(1, recovered.get())
            repeat(5) { loss() }; instrumentation.waitForIdleSync(); assertEquals(1, recovered.get())
            instrumentation.runOnMainSync { recovery!!.release() }
            loss(); instrumentation.waitForIdleSync(); assertEquals(1, recovered.get())
        } finally { instrumentation.runOnMainSync { recovery?.release() }; store.remove(slug, 1) }
    }
}
