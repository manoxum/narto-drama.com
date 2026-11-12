package studio.narto.android.screen

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import android.widget.ImageView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

@androidx.media3.common.util.UnstableApi
class ImagesRefreshTest {
    @Test fun refreshFetchesANewCoverEvenWhenItsUrlHasNotChanged() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val calls = AtomicInteger()
        val red = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val blue = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        val images = Images(fetch = { if (calls.incrementAndGet() == 1) red else blue })
        val url = "https://edge.narto-drama.com/cover.webp"
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                lateinit var cover: ImageView
                scenario.onActivity { activity ->
                    cover = ImageView(activity); activity.setContentView(cover); images.load(url, cover)
                }
                fun await(expected: Bitmap) {
                    val deadline = SystemClock.uptimeMillis() + 3000
                    var loaded = false
                    while (!loaded && SystemClock.uptimeMillis() < deadline) {
                        scenario.onActivity { loaded = (cover.drawable as? BitmapDrawable)?.bitmap === expected }
                        if (!loaded) SystemClock.sleep(20)
                    }
                    assertTrue("Expected refreshed image", loaded)
                }
                await(red)
                scenario.onActivity { images.load(url, cover); assertEquals(1, calls.get()) }
                scenario.onActivity { images.invalidate(); images.load(url, cover) }
                await(blue)
                scenario.onActivity { images.load(url, cover); assertEquals(2, calls.get()) }
            }
        } finally { images.close(); red.recycle(); blue.recycle() }
    }
}
