package studio.narto.android.pip

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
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
import studio.narto.android.playback.PlayerScreen
import studio.narto.android.screen.ScreenHostActivity
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@androidx.media3.common.util.UnstableApi
class PictureRenderingTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun await(scenario: ActivityScenario<ScreenHostActivity>, predicate: (ScreenHostActivity, PlayerView) -> Boolean) {
        repeat(100) {
            var ready = false
            scenario.onActivity { activity ->
                val view = views(activity.findViewById(android.R.id.content)).filterIsInstance<PlayerView>().single()
                ready = predicate(activity, view)
            }
            if (ready) return
            Thread.sleep(100)
        }
        fail("PiP did not reach its expected caption/playback state")
    }
    @Test fun captionsAreRenderedInNativePictureInPictureAndToggleWithoutReplacingVideo() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences("playback-settings", 0)
        val previous = prefs.all["subtitles"] as? Boolean
        prefs.edit().putBoolean("subtitles", true).commit()
        val media = File(context.cacheDir,"pip-fixture.mp4")
        val subtitle = File(context.cacheDir,"pip-fixture.vtt")
        instrumentation.context.assets.open("recovery.mp4").use { input -> media.outputStream().use { input.copyTo(it) } }
        subtitle.writeText("WEBVTT\n\n00:00.000 --> 00:59.000\nLegenda na janela\n")
        var screen: PlayerScreen? = null
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                var source = ""
                scenario.onActivity { activity ->
                    val episode = Episode(1,"PiP",true,Uri.fromFile(media).toString(),Uri.fromFile(subtitle).toString(),false)
                    screen = PlayerScreen(activity,Detail(Series("pip-fixture","Picture"),listOf(episode)),episode,1.0,
                        {},{},{},{},autoplay=false,dataSource=DefaultDataSource.Factory(activity),offline=false)
                    activity.fixturePlayer = screen
                    activity.setContentView(screen!!.root)
                }
                await(scenario) { _, view -> view.player!!.currentCues.cues.any { it.text?.toString() == "Legenda na janela" } }
                scenario.onActivity { activity ->
                    val view = views(screen!!.root).filterIsInstance<PlayerView>().single()
                    source = view.player!!.currentMediaItem!!.localConfiguration!!.uri.toString()
                    assertTrue("Android must enter native PiP", activity.openPictureInPicture())
                }
                await(scenario) { activity, view -> activity.isInPictureInPictureMode && view.height < view.width && view.player!!.currentCues.cues.isNotEmpty() }
                Thread.sleep(800)
                val copied = CountDownLatch(1)
                var result = -1
                lateinit var bitmap: Bitmap
                scenario.onActivity { activity ->
                    val decor = activity.window.decorView
                    bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
                    PixelCopy.request(activity.window, bitmap, { result = it; copied.countDown() }, Handler(Looper.getMainLooper()))
                }
                assertTrue(copied.await(5, TimeUnit.SECONDS)); assertEquals(PixelCopy.SUCCESS, result)
                var white = 0
                for (y in bitmap.height / 2 until bitmap.height) for (x in 0 until bitmap.width) {
                    val pixel = bitmap.getPixel(x,y)
                    if (android.graphics.Color.red(pixel) > 225 && android.graphics.Color.green(pixel) > 225 && android.graphics.Color.blue(pixel) > 225) white++
                }
                assertTrue("Caption pixels must appear inside the native PiP window", white > 20)
                File(context.cacheDir,"pip-caption.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }; bitmap.recycle()
                context.sendBroadcast(Intent("studio.narto.android.PICTURE_CAPTIONS").setPackage(context.packageName))
                await(scenario) { _, view -> view.player!!.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) && view.player!!.currentCues.cues.isEmpty() }
                assertFalse(prefs.getBoolean("subtitles",true))
                context.sendBroadcast(Intent("studio.narto.android.PICTURE_CAPTIONS").setPackage(context.packageName))
                await(scenario) { _, view -> view.player!!.currentCues.cues.isNotEmpty() }
                scenario.onActivity { activity ->
                    val view = views(screen!!.root).filterIsInstance<PlayerView>().single()
                    assertEquals(source, view.player!!.currentMediaItem!!.localConfiguration!!.uri.toString())
                    activity.startActivity(Intent(activity,ScreenHostActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                }
                await(scenario) { activity, view -> !activity.isInPictureInPictureMode && view.useController && view.player!!.currentCues.cues.isNotEmpty() }
                scenario.onActivity { screen?.release(); screen = null; it.fixturePlayer = null }
            }
        } finally {
            instrumentation.runOnMainSync { screen?.release() }
            prefs.edit().apply { if (previous == null) remove("subtitles") else putBoolean("subtitles", previous) }.commit()
            media.delete(); subtitle.delete()
        }
    }
}
