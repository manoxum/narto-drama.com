package studio.narto.android.home

import android.graphics.Rect
import android.view.View
import android.view.ViewTreeObserver
import android.widget.ImageView
import studio.narto.android.screen.Images

/** Horizontal shelves request covers only after they enter the viewport. */
object HomePoster {
    fun bind(view: ImageView, url: String, images: Images) {
        var loaded = false
        val draw = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!loaded && view.getGlobalVisibleRect(Rect())) {
                    loaded = true; images.load(url, view)
                    view.viewTreeObserver.removeOnPreDrawListener(this)
                }
                return true
            }
        }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) { if (!loaded) view.viewTreeObserver.addOnPreDrawListener(draw) }
            override fun onViewDetachedFromWindow(view: View) { view.viewTreeObserver.removeOnPreDrawListener(draw) }
        })
    }
}
