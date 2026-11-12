package studio.narto.android.playback

import kotlin.math.abs

/** One deliberate vertical drag produces at most one episode change. */
class EpisodeSwipe(private val threshold: Float) {
    private var startX = 0f
    private var startY = 0f
    private var active = false
    fun begin(x: Float, y: Float) { startX = x; startY = y; active = true }
    fun cancel() { active = false }
    fun move(x: Float, y: Float): Boolean {
        if (!active) return false
        val dx = abs(x - startX); val dy = abs(y - startY)
        if (dx > threshold * 2 / 7 && dx >= dy) cancel()
        return active && dy >= threshold && dy > dx * 1.5f
    }
    fun end(x: Float, y: Float): Int {
        val direction = if (move(x, y)) { if (y < startY) 1 else -1 } else 0
        cancel()
        return direction
    }
}
