package studio.narto.android.playback

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import androidx.media3.common.C
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.screen.ScreenHostActivity
import java.io.File

@androidx.media3.common.util.UnstableApi
class SubtitlesTest {
    @Test fun transparentCaptionsKeepSourceWindowsAndSpansFromCoveringTheVideo() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.runOnMainSync {
            val view = androidx.media3.ui.SubtitleView(context)
            SubtitleAppearance.apply(view)
            view.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 34f)
            val text = android.text.SpannableString("LUZ\u2003\u2003\u2003\u2003LUZ")
            text.setSpan(android.text.style.BackgroundColorSpan(android.graphics.Color.BLACK), 0, text.length, 0)
            view.setCues(listOf(androidx.media3.common.text.Cue.Builder().setText(text)
                .setWindowColor(android.graphics.Color.BLACK).build()))
            view.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(350, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, 720, 350)
            val bitmap = android.graphics.Bitmap.createBitmap(720, 350, android.graphics.Bitmap.Config.ARGB_8888)
            val background = android.graphics.Color.rgb(115, 144, 168)
            val canvas = android.graphics.Canvas(bitmap)
            canvas.drawColor(background); view.draw(canvas)
            var white = 0; var outline = 0
            for (y in 0 until 350) for (x in 0 until 720) {
                val pixel = bitmap.getPixel(x, y)
                if (android.graphics.Color.red(pixel) > 225 && android.graphics.Color.green(pixel) > 225 && android.graphics.Color.blue(pixel) > 225) white++
                if (android.graphics.Color.red(pixel) < 60 && android.graphics.Color.green(pixel) < 60 && android.graphics.Color.blue(pixel) < 60) outline++
                if (x in 340..380) assertEquals("Video must remain visible in caption whitespace", background, pixel)
            }
            assertTrue("Caption text must be white", white > 100)
            assertTrue("Caption outline must remain visible", outline > 100)
            File(context.cacheDir, "subtitle-appearance.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }
    }
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun waitFor(scenario: ActivityScenario<ScreenHostActivity>, predicate: (PlayerView) -> Boolean) {
        repeat(100) {
            var ready = false
            scenario.onActivity { activity -> ready = predicate(views(activity.findViewById(android.R.id.content)).filterIsInstance<PlayerView>().single()) }
            if (ready) return
            Thread.sleep(100)
        }
        fail("Subtitle rendering/selection did not reach its expected state")
    }
    @Test fun captionsRenderAndCanBeDisabledAndEnabledWithoutReplacingTheVideo() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val preferences = context.getSharedPreferences("playback-settings", 0)
        val previous = preferences.all["subtitles"] as? Boolean
        preferences.edit().putBoolean("subtitles",true).commit()
        val media = File(context.cacheDir,"subtitle-fixture.mp4")
        val subtitle = File(context.cacheDir,"subtitle-fixture.vtt")
        instrumentation.context.assets.open("recovery.mp4").use { input -> media.outputStream().use { input.copyTo(it) } }
        subtitle.writeText("WEBVTT\n\n00:00.000 --> 00:59.000\nLegenda de teste\n")
        var screen: PlayerScreen? = null
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val episode = Episode(1,"One",true,Uri.fromFile(media).toString(),Uri.fromFile(subtitle).toString(),false)
                    screen = PlayerScreen(activity,Detail(Series("subtitle-fixture","Story"),listOf(episode)),episode,1.0,
                        {},{},{},{},autoplay=false,dataSource=DefaultDataSource.Factory(activity),offline=false)
                    activity.setContentView(screen!!.root)
                }
                waitFor(scenario) { it.player!!.currentCues.cues.any { cue -> cue.text?.toString() == "Legenda de teste" } }
                fun toggle() {
                    scenario.onActivity { activity -> views(activity.findViewById(android.R.id.content)).single { it.contentDescription == "Configurações do leitor" }.performClick() }
                    repeat(60) {
                        val node = instrumentation.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByText("Legendas")?.firstOrNull { it.isCheckable }
                        if (node != null) {
                            assertTrue(node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
                            instrumentation.waitForIdleSync()
                            instrumentation.uiAutomation.rootInActiveWindow.findAccessibilityNodeInfosByText("Concluído").single().performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                            return
                        }
                        Thread.sleep(50)
                    }
                    fail("Subtitle setting is not accessible")
                }
                toggle()
                waitFor(scenario) { it.player!!.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) && it.player!!.currentCues.cues.isEmpty() }
                assertFalse(preferences.getBoolean("subtitles",true))
                toggle()
                waitFor(scenario) { it.player!!.currentCues.cues.isNotEmpty() }
                assertTrue(preferences.getBoolean("subtitles",false))
                scenario.onActivity { screen?.release() }; screen=null
            }
        } finally {
            instrumentation.runOnMainSync { screen?.release() }
            preferences.edit().apply { if (previous == null) remove("subtitles") else putBoolean("subtitles",previous) }.commit()
            media.delete(); subtitle.delete()
        }
    }
}
