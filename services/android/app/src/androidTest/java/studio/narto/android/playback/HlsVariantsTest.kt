package studio.narto.android.playback

import android.view.View
import android.view.ViewGroup
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import studio.narto.android.model.Series
import studio.narto.android.screen.ScreenHostActivity
import studio.narto.android.source.DetailParser
import studio.narto.android.source.Policy
import studio.narto.android.source.SourceHttp

@androidx.media3.common.util.UnstableApi
class HlsVariantsTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    @Test fun patrimonioPublicVariantsRenderBeginningMiddleAndEnd() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("live_source") == "1")
        val slug = "patrimonio-secreto-dublado"
        val http = SourceHttp()
        var screen: PlayerScreen? = null
        try {
            val detail = DetailParser.parse(http.get(Policy.detail(slug)), Series(slug, "Patrimônio Secreto(Dublado)"))
            assertTrue(detail.episodes.isNotEmpty())
            val numbers = listOf(detail.episodes.first().number, detail.episodes[detail.episodes.size / 2].number, detail.episodes.last().number).distinct()
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                for (number in numbers) {
                    val episode = DetailParser.renewed(http.get(Policy.renewal(slug, number), true), number)
                    assertTrue("Public variant rejected for episode $number", episode.playable)
                    assertTrue("HLS variant misclassified for episode $number", episode.hls)
                    scenario.onActivity { activity ->
                        screen?.release()
                        screen = PlayerScreen(activity, detail, episode, 0.0, {}, {}, {}, {},
                            dataSource = OkHttpDataSource.Factory(MediaClient.create()), offline = false)
                        activity.setContentView(screen!!.root)
                    }
                    var rendered = false
                    var errorCode: Int? = null
                    val deadline = System.currentTimeMillis() + 40000
                    while (!rendered && errorCode == null && System.currentTimeMillis() < deadline) {
                        scenario.onActivity { activity ->
                            val player = views(activity.findViewById(android.R.id.content)).filterIsInstance<PlayerView>().single().player as ExoPlayer
                            rendered = player.currentPosition > 3000 && (player.videoDecoderCounters?.renderedOutputBufferCount ?: 0) > 0
                            errorCode = player.playerError?.errorCode
                        }
                        if (!rendered && errorCode == null) Thread.sleep(100)
                    }
                    assertTrue("Episode $number did not render frames (errorCode=$errorCode)", rendered)
                }
                scenario.onActivity { screen?.release(); screen = null }
            }
        } finally {
            http.close()
            InstrumentationRegistry.getInstrumentation().runOnMainSync { screen?.release(); screen = null }
        }
    }
}
