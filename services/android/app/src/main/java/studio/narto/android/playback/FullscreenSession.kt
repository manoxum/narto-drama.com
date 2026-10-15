package studio.narto.android.playback

import android.app.Dialog
import android.content.Context
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Owns the immersive window across episode changes and source renewals. */
class FullscreenSession(private val context: Context) {
    private var dialog: Dialog? = null
    private var frame: FrameLayout? = null
    private var restore: (() -> Unit)? = null
    val active get() = dialog != null
    fun present(view: View, onExit: () -> Unit) {
        restore = onExit
        if (dialog == null) {
            frame = FrameLayout(context).apply { setBackgroundColor(android.graphics.Color.BLACK) }
            dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen).also { full ->
                full.setContentView(frame!!)
                full.setOnDismissListener {
                    dialog = null; frame = null
                    val callback = restore; restore = null; callback?.invoke()
                }
                full.show()
                full.window?.let { window ->
                    window.setLayout(-1, -1); window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    WindowCompat.setDecorFitsSystemWindows(window, false)
                    WindowInsetsControllerCompat(window, window.decorView).apply {
                        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        hide(WindowInsetsCompat.Type.systemBars())
                    }
                }
            }
        }
        frame!!.removeAllViews()
        frame!!.addView(view, FrameLayout.LayoutParams(-1, -1))
    }
    fun waiting() {
        restore = null
        frame?.apply {
            removeAllViews()
            addView(PlaybackStatus(context) {}.root, FrameLayout.LayoutParams(-1, -1))
        }
    }
    fun exit() {
        val full = dialog ?: return
        dialog = null; frame = null
        full.setOnDismissListener(null)
        val callback = restore; restore = null; callback?.invoke()
        if (full.isShowing && full.window?.decorView?.parent != null) full.dismiss()
    }
}
