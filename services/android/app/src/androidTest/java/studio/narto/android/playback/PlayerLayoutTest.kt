package studio.narto.android.playback

import android.content.res.Configuration
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.Switch
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.screen.ScreenHostActivity
import studio.narto.android.screen.Theme
import java.io.File

@androidx.media3.common.util.UnstableApi
class PlayerLayoutTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun dialog(title: String): android.view.accessibility.AccessibilityNodeInfo {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        repeat(60) {
            instrumentation.waitForIdleSync()
            val root = instrumentation.uiAutomation.rootInActiveWindow
            if (root?.findAccessibilityNodeInfosByText(title)?.any {
                it.className == "android.widget.TextView" && it.isVisibleToUser
            } == true) return root
            Thread.sleep(50)
        }
        error("Dialog did not become visible: $title")
    }
    private fun capture(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        instrumentation.uiAutomation.waitForIdle(300, 3000)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(instrumentation.targetContext.cacheDir, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    @Test fun downloadAndSettingsShareTheControlRowAndPreferencesSurvive() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val settings = PlaybackSettings(context)
        val oldNext = settings.autoNext; val oldPreload = settings.preload
        val file = File(context.cacheDir, "player-layout.mp4")
        instrumentation.context.assets.open("recovery.mp4").use { input -> file.outputStream().use { input.copyTo(it) } }
        var screen: PlayerScreen? = null
        var advanced = 0
        val store = studio.narto.android.offline.OfflineStore(context)
        try {
            settings.autoNext = true; settings.preload = false
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                lateinit var root: View
                scenario.onActivity { activity ->
                    val config = Configuration(activity.resources.configuration).apply { fontScale = 1.3f }
                    val styled = android.view.ContextThemeWrapper(activity, studio.narto.android.R.style.NartoTheme).apply { applyOverrideConfiguration(config) }
                    val episodes = (1..2).map { Episode(it, "Episode $it", true, Uri.fromFile(file).toString(), "", false) }
                    store.save("player-layout-fixture", episodes[0], true, "ready", 16L * 1024 * 1024)
                    screen = PlayerScreen(styled, Detail(Series("player-layout-fixture", "Uma História"), episodes), episodes[0], 0.0,
                        {}, {}, { advanced++ }, {}, autoplay = false, dataSource = DefaultDataSource.Factory(activity))
                    root = screen!!.root
                    activity.setContentView(FrameLayout(activity).apply {
                        addView(root, FrameLayout.LayoutParams(Theme.dp(activity, 320), -1))
                    })
                    val all = views(root)
                    val download = all.single { it.contentDescription == "Remover download" }
                    val options = all.single { it.contentDescription == "Configurações do leitor" }
                    val next = all.single { it.contentDescription == "Próximo episódio" }
                    assertSame(next.parent, download.parent); assertSame(next.parent, options.parent)
                    assertEquals(6, views(next.parent as View).filterIsInstance<ImageButton>().size)
                    assertTrue(all.none { it is Switch })
                    options.performClick()
                }
                instrumentation.waitForIdleSync()
                val settingsDialog = dialog("Configurações do leitor")
                // Use accessibility to interact with the actual settings dialog.
                val nodes = settingsDialog.findAccessibilityNodeInfosByText("Avançar automaticamente")
                assertEquals(1, nodes.size)
                assertTrue(nodes.single().performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
                instrumentation.waitForIdleSync()
                assertFalse(PlaybackSettings(context).autoNext)
                assertFalse(PlaybackSettings(context).preload)
                instrumentation.uiAutomation.rootInActiveWindow.findAccessibilityNodeInfosByText("Concluído").single()
                    .performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                instrumentation.waitForIdleSync()
                var ready = false
                repeat(80) { scenario.onActivity { ready = views(root).filterIsInstance<PlayerView>().single().player!!.duration > 0 }; if (!ready) Thread.sleep(50) }
                scenario.onActivity {
                    assertTrue(ready)
                    val texts = views(root).filterIsInstance<android.widget.TextView>().filter { it.isShown }.map { it.text.toString() }
                    assertTrue(texts.contains("EPISÓDIO 1 / 2 · 16,0 MB"))
                    assertTrue(texts.none { it.startsWith("Pré-carregado") || it.startsWith("Episódio 1 de") || it.startsWith("Guardado offline") || it.startsWith("A carregar") || it.startsWith("A preparar") })
                    val row = views(root).single { it.contentDescription == "Próximo episódio" }.parent as ViewGroup
                    val icons = (0 until row.childCount).map { row.getChildAt(it) }
                    assertTrue(icons.all { it.width >= Theme.dp(context, 48) && it.right <= row.width })
                    val video = views(root).filterIsInstance<PlayerView>().single()
                    val bounds = android.graphics.Rect(); val buttons = android.graphics.Rect()
                    assertTrue(video.getGlobalVisibleRect(bounds)); assertTrue(row.getGlobalVisibleRect(buttons))
                    assertTrue("Controls touch the video card", buttons.top - bounds.bottom >= Theme.dp(context, 12))
                    val information = views(root).single { it.contentDescription == "Informações do episódio" }
                    assertTrue("Episode information is not in the upper right", information.left > views(root).single { it.contentDescription == "Voltar à série" }.right)
                    information.performClick()
                }
                instrumentation.waitForIdleSync()
                val info = dialog("Informações do episódio")
                assertTrue(info.findAccessibilityNodeInfosByText("Episode 1").isNotEmpty())
                assertTrue(info.findAccessibilityNodeInfosByText("16,0 MB").isNotEmpty())
                assertTrue(info.findAccessibilityNodeInfosByText("Data do download").isNotEmpty())
                assertTrue(info.findAccessibilityNodeInfosByText("Download definitivo").isNotEmpty())
                capture("episode-info-modern")
                info.findAccessibilityNodeInfosByText("Fechar").single().performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                instrumentation.waitForIdleSync()
                scenario.onActivity {
                    val player = views(root).filterIsInstance<PlayerView>().single().player!!
                    player.play(); player.seekTo(player.duration - 100)
                }
                var ended = false
                repeat(80) { scenario.onActivity { ended = views(root).filterIsInstance<PlayerView>().single().player!!.playbackState == Player.STATE_ENDED }; if (!ended) Thread.sleep(50) }
                assertTrue(ended); assertEquals("Disabled auto-next still advanced", 0, advanced)
                capture("player-modern")
                scenario.onActivity { screen?.release(); screen = null }
            }
        } finally {
            instrumentation.runOnMainSync { screen?.release() }
            settings.autoNext = oldNext; settings.preload = oldPreload; store.remove("player-layout-fixture", 1); file.delete()
        }
    }
}
