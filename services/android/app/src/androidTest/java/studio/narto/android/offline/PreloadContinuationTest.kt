package studio.narto.android.offline

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.screen.ScreenHostActivity
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@androidx.media3.common.util.UnstableApi
class PreloadContinuationTest {
    @Test fun interruptedWindowRecoversWithoutTogglingTheSavedPreference() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "preload-continuation-${UUID.randomUUID()}"
        val preferences = context.getSharedPreferences(name, 0)
        val store = OfflineStore(context, name)
        val episodes = (1..6).map { Episode(it, "Episode $it", true, "", "", false) }
        val detail = Detail(Series("fixture", "Story"), episodes)
        val clock = AtomicLong(1000); val requests = AtomicInteger()
        var controls: DownloadControls? = null
        try {
            preferences.edit().putBoolean("preload", true).commit()
            episodes.forEach { store.save("fixture", it, false, "queued") }
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    controls = DownloadControls(activity, detail, episodes[0], store = store, preferences = preferences,
                        wifiAvailable = { true }, prepare = { requests.incrementAndGet() }, now = clock::get)
                    activity.setContentView(controls!!.button)
                }
                assertEquals(1, requests.get())
                episodes.forEach { store.save("fixture", it, false, if (it.number == 3) "failed" else "ready", 1024) }
                clock.addAndGet(60001)
                val deadline = System.currentTimeMillis() + 4000
                while (requests.get() < 2 && System.currentTimeMillis() < deadline) Thread.sleep(50)
                assertEquals("Preloading stalled until the user toggled the option", 2, requests.get())
                assertTrue(preferences.getBoolean("preload", false))
                scenario.onActivity { controls?.release(); controls = null }
            }
        } finally { instrumentation.runOnMainSync { controls?.release() }; context.deleteSharedPreferences(name) }
    }
}
