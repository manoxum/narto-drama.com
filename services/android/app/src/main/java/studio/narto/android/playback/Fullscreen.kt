package studio.narto.android.playback

import android.content.Context
import android.view.ViewGroup
import androidx.media3.ui.PlayerView

@androidx.media3.common.util.UnstableApi
class Fullscreen(context: Context, private val view: PlayerView,
    private val session: FullscreenSession = FullscreenSession(context)) {
    private var original: ViewGroup? = null
    private var originalIndex = 0
    private var originalParams: ViewGroup.LayoutParams? = null
    private var updating = false
    init { view.setFullscreenButtonClickListener { if (!updating) { if (original == null) enter() else exit() } } }
    private fun button(active: Boolean) {
        updating = true
        try { view.setFullscreenButtonState(active) } finally { updating = false }
    }
    private fun enter() {
        if (original != null) return
        val parent = view.parent as? ViewGroup ?: return
        original = parent; originalIndex = parent.indexOfChild(view); originalParams = view.layoutParams
        parent.removeView(view)
        view.clipToOutline = false
        session.present(view, ::restore)
        button(true)
    }
    private fun restore() {
        val parent = original ?: return
        (view.parent as? ViewGroup)?.removeView(view)
        parent.addView(view, originalIndex, originalParams)
        original = null; originalParams = null
        view.clipToOutline = true
        button(false)
    }
    fun resume() { if (session.active) enter() }
    fun release(preserve: Boolean) {
        if (preserve && session.active) { restore(); session.waiting() } else exit()
    }
    fun exit() { session.exit() }
}
