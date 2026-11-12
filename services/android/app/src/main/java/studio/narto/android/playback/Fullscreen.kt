package studio.narto.android.playback

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.media3.ui.PlayerControlView
import androidx.media3.ui.PlayerView
import studio.narto.android.screen.Theme

@androidx.media3.common.util.UnstableApi
class Fullscreen(context: Context, private val view: PlayerView,
    private val session: FullscreenSession = FullscreenSession(context), episodeLabel: String = "") {
    private var original: ViewGroup? = null
    private var originalIndex = 0
    private var originalParams: ViewGroup.LayoutParams? = null
    private var updating = false
    private val caption = Theme.text(context, episodeLabel, 14f).apply {
        visibility = View.GONE
        val padding = Theme.dp(context, 12)
        setPadding(padding, padding, padding, padding)
        background = Theme.rounded(0xB3000000.toInt(), Theme.dp(context, 8).toFloat())
    }
    init {
        if (episodeLabel.isNotBlank()) view.findViewById<PlayerControlView>(androidx.media3.ui.R.id.exo_controller)
            .addView(caption, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
                val margin = Theme.dp(context, 24); setMargins(margin, margin, margin, 0)
            })
        view.setFullscreenButtonClickListener { if (!updating) { if (original == null) enter() else exit() } }
    }
    private fun button(active: Boolean) {
        updating = true
        try { view.setFullscreenButtonState(active) } finally { updating = false }
    }
    val active get() = session.active
    fun enter() {
        if (original != null) return
        val parent = view.parent as? ViewGroup ?: return
        original = parent; originalIndex = parent.indexOfChild(view); originalParams = view.layoutParams
        parent.removeView(view)
        view.clipToOutline = false
        caption.visibility = View.VISIBLE
        session.present(view, ::restore)
        button(true)
    }
    private fun restore() {
        val parent = original ?: return
        (view.parent as? ViewGroup)?.removeView(view)
        parent.addView(view, originalIndex, originalParams)
        original = null; originalParams = null
        view.clipToOutline = true
        caption.visibility = View.GONE
        button(false)
    }
    fun resume() { if (session.active) enter() }
    fun release(preserve: Boolean) {
        if (preserve && session.active) { restore(); session.waiting() } else exit()
    }
    fun exit() { session.exit() }
}
