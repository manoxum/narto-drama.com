package studio.narto.android.playback

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import studio.narto.android.R
import studio.narto.android.screen.Controls
import studio.narto.android.screen.Theme

/** Lightweight feedback that moves with PlayerView into its immersive window. */
class PlaybackStatus(context: Context, retry: () -> Unit) {
    val root = FrameLayout(context)
    private val panel = FrameLayout(context).apply {
        background = Theme.rounded(Color.argb(215, 16, 17, 23), Theme.dp(context, 8).toFloat())
    }
    private val spinner = ProgressBar(context).apply {
        indeterminateTintList = ColorStateList.valueOf(Theme.accent)
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val recover = Controls.icon(context, R.drawable.ic_refresh, "Reprodução interrompida. Tocar para tentar novamente", action = retry).apply {
        background = Controls.flatSurface(context); setColorFilter(Theme.accent)
    }
    init {
        panel.addView(spinner, FrameLayout.LayoutParams(Theme.dp(context, 24), Theme.dp(context, 24), Gravity.CENTER))
        panel.addView(recover, FrameLayout.LayoutParams(Theme.dp(context, 48), Theme.dp(context, 48), Gravity.CENTER))
        root.addView(panel, FrameLayout.LayoutParams(Theme.dp(context, 56), Theme.dp(context, 56), Gravity.CENTER))
        loading()
    }
    fun loading(recovering: Boolean = false) {
        root.visibility = View.VISIBLE; spinner.visibility = View.VISIBLE; recover.visibility = View.GONE
        spinner.contentDescription = if (recovering) "A recuperar a reprodução" else "A carregar o vídeo"
    }
    fun ready() { root.visibility = View.GONE }
    fun failed() { root.visibility = View.VISIBLE; spinner.visibility = View.GONE; recover.visibility = View.VISIBLE }
}
