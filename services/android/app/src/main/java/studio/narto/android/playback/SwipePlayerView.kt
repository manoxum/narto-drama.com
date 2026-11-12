package studio.narto.android.playback

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.SeekBar
import androidx.media3.ui.PlayerView
import androidx.media3.ui.TimeBar
import studio.narto.android.screen.Theme

/** Intercepts vertical drags on the video while leaving Media3 controls intact. */
@androidx.media3.common.util.UnstableApi
class SwipePlayerView(context: Context, private val changeEpisode: (Int) -> Unit) : PlayerView(context) {
    private val swipe = EpisodeSwipe(Theme.dp(context, 56).toFloat())
    private var claimed = false
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                claimed = false
                swipe.cancel()
                if (!hitsControl(this, event.x, event.y)) swipe.begin(event.x, event.y)
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> swipe.cancel()
            MotionEvent.ACTION_MOVE -> if (event.pointerCount == 1 && swipe.move(event.x, event.y)) {
                claimed = true
                parent?.requestDisallowInterceptTouchEvent(true)
            }
        }
        val handled = super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            val direction = swipe.end(event.x, event.y)
            claimed = false
            if (direction != 0) changeEpisode(direction)
        }
        if (event.actionMasked == MotionEvent.ACTION_CANCEL) claimed = false
        return handled
    }
    override fun onInterceptTouchEvent(event: MotionEvent) = claimed || super.onInterceptTouchEvent(event)
    override fun onTouchEvent(event: MotionEvent) = if (claimed) true else super.onTouchEvent(event)
    private fun hitsControl(view: View, x: Float, y: Float): Boolean {
        if (view.visibility != View.VISIBLE || x < 0 || y < 0 || x >= view.width || y >= view.height) return false
        if (view is Button || view is ImageButton || view is SeekBar || view is TimeBar) return true
        if (view is ViewGroup) for (index in 0 until view.childCount) {
            val child = view.getChildAt(index)
            if (hitsControl(child, x + view.scrollX - child.left, y + view.scrollY - child.top)) return true
        }
        return false
    }
}
