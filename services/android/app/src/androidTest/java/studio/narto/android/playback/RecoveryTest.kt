package studio.narto.android.playback

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Detail
import studio.narto.android.model.Episode
import studio.narto.android.model.Series
import studio.narto.android.screen.ScreenHostActivity

@androidx.media3.common.util.UnstableApi
class RecoveryTest {
    private class ClipSource(private val clip: ByteArray, private val expired: Boolean) : BaseDataSource(false) {
        private var offset = 0
        private var uri: Uri? = null
        override fun open(spec: DataSpec): Long {
            transferInitializing(spec)
            if (expired) throw HttpDataSource.InvalidResponseCodeException(403, "Expired", null, emptyMap(), spec, byteArrayOf())
            uri = spec.uri; offset = spec.position.toInt(); transferStarted(spec)
            return (clip.size - offset).toLong()
        }
        override fun read(buffer: ByteArray, position: Int, length: Int): Int {
            if (offset >= clip.size) return C.RESULT_END_OF_INPUT
            val count = minOf(length, clip.size - offset)
            clip.copyInto(buffer, position, offset, offset + count); offset += count; bytesTransferred(count)
            return count
        }
        override fun getUri() = uri
        override fun close() { if (uri != null) { uri = null; transferEnded() } }
    }
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    @Test fun rejectedMediaRenewsOnceAndResumes() = exercise(false)
    @Test fun persistentFailureCannotCreateARenewalLoop() = exercise(true)
    private fun exercise(persistent: Boolean) {
        val clip = InstrumentationRegistry.getInstrumentation().context.assets.open("recovery.mp4").use { it.readBytes() }
        val episode = Episode(1,"One",true,"https://stream-e1.narto-drama.com/public/video.mp4","",false)
        val detail = Detail(Series("story", "Story"), listOf(episode))
        var renewals = 0
        val recovery = RecoveryBudget()
        var screen: PlayerScreen? = null
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    lateinit var render: (Boolean) -> Unit
                    render = { expired ->
                        screen?.release()
                        screen = PlayerScreen(activity, detail, episode, .5, {}, {}, {}, {
                            renewals++; render(false)
                        }, dataSource = DataSource.Factory { ClipSource(clip, expired || persistent) }, recovery = recovery, offline = false)
                        activity.setContentView(screen!!.root)
                    }
                    render(true)
                }
                val deadline = System.currentTimeMillis() + 15000
                var resumed = false
                while (System.currentTimeMillis() < deadline && !resumed) {
                    scenario.onActivity { activity ->
                        val player = views(activity.findViewById(android.R.id.content)).filterIsInstance<PlayerView>().single().player!!
                        resumed = renewals == 1 && if (persistent) player.playerError != null else player.currentPosition > 1500
                    }
                    Thread.sleep(100)
                }
                assertTrue("Expired media remained stopped; automatic renewals=$renewals", resumed)
                assertEquals(1, renewals)
                scenario.onActivity { screen?.release() }
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync { screen?.release() }
            screen = null
        }
    }
}
