package studio.narto.android.screen

import android.content.pm.ActivityInfo
import android.content.ComponentName
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.MainActivity
import studio.narto.android.model.*
import studio.narto.android.offline.OfflineStore
import java.util.UUID

class EpisodeGridTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    @Test fun completedManualAndTemporaryFilesHaveDifferentLiveDots() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val slug = "grid-test-${UUID.randomUUID()}"
        val episodes = (1..4).map { Episode(it, "Episode $it", true, "", "", false) }
        val detail = Detail(Series(slug, "Uma História"), episodes)
        val store = OfflineStore(context)
        store.save(slug, episodes[0], true, "ready", 1024)
        store.save(slug, episodes[1], false, "ready", 1024)
        store.save(slug, episodes[2], false, "downloading", 512)
        var played = 0
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val grid = EpisodeGrid(activity, detail, null) { played = it }
                    activity.setContentView(grid.root)
                    val all = views(grid.root)
                    all.single { it.contentDescription == "Episódio 1 · Guardado offline" }.performClick()
                    assertEquals(1, played)
                    assertTrue(all.any { it.contentDescription == "Episódio 2 · Pré-carregado para offline" })
                    assertTrue(all.any { it.contentDescription == "Episódio 3 · Download em curso" })
                    assertTrue(all.any { it.contentDescription == "Episódio 4" })
                    assertEquals(listOf("1", "2", "3", "4"), all.filterIsInstance<android.widget.TextView>().map { it.text.toString() })
                    val dots = all.filter { it.tag == "offline-dot" }
                    assertEquals(listOf(true, true, false, false), dots.map { it.visibility == View.VISIBLE })
                    assertEquals(listOf(true, false, false, false), dots.map { it.isSelected })
                }
                store.save(slug, episodes[2], false, "ready", 1024)
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    assertTrue(all.any { it.contentDescription == "Episódio 3 · Pré-carregado para offline" })
                    assertEquals(3, all.count { it.tag == "offline-dot" && it.visibility == View.VISIBLE })
                }
                store.expired("$slug:2|segment")
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    assertTrue(all.any { it.contentDescription == "Episódio 2 · Pré-carregamento removido" })
                    assertEquals(2, all.count { it.tag == "offline-dot" && it.visibility == View.VISIBLE })
                }
                store.watched(slug, 3, System.currentTimeMillis() - studio.narto.android.offline.DownloadPolicy.WATCHED_RETENTION_MS - 1)
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    assertTrue(all.any { it.contentDescription == "Episódio 3 · Pré-carregamento expirado" })
                    assertEquals(1, all.count { it.tag == "offline-dot" && it.visibility == View.VISIBLE })
                }
            }
        } finally { episodes.forEach { store.remove(slug, it.number) } }
    }
    @Test fun applicationAndScannerAreLockedInPortrait() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(MainActivity::class.java.name, "com.journeyapps.barcodescanner.CaptureActivity").forEach { name ->
            val info = context.packageManager.getActivityInfo(ComponentName(context.packageName, name), 0)
            assertEquals(name, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, info.screenOrientation)
        }
    }
}
