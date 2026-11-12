package studio.narto.android.pip

import android.view.View
import android.widget.LinearLayout
import androidx.media3.ui.PlayerView
import studio.narto.android.playback.SubtitleAppearance

/** Keeps the complete video and subtitle surface in the activity's small window. */
@androidx.media3.common.util.UnstableApi
class PictureLayout(private val root: LinearLayout, private val video: PlayerView) {
    private var visibility: List<Pair<View, Int>>? = null
    private var padding = intArrayOf()
    fun show() {
        if (visibility != null) return
        padding = intArrayOf(root.paddingLeft, root.paddingTop, root.paddingRight, root.paddingBottom)
        visibility = (0 until root.childCount).map { root.getChildAt(it) }.filter { it !== video }.map { it to it.visibility }
        visibility!!.forEach { (view, _) -> view.visibility = View.GONE }
        root.setPadding(0, 0, 0, 0)
        video.useController = false; video.hideController(); video.clipToOutline = false
        val scale = (root.context.getSystemService(android.content.Context.CAPTIONING_SERVICE) as? android.view.accessibility.CaptioningManager)?.fontScale ?: 1f
        video.subtitleView?.setFractionalTextSize(.075f * scale)
    }
    fun restore() {
        val saved = visibility ?: return
        saved.forEach { (view, state) -> view.visibility = state }
        root.setPadding(padding[0], padding[1], padding[2], padding[3])
        video.useController = true; video.clipToOutline = true
        video.subtitleView?.let(SubtitleAppearance::apply)
        visibility = null
    }
}
