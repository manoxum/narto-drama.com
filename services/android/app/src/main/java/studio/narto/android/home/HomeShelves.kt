package studio.narto.android.home

import android.content.Context
import android.view.View
import android.widget.*
import studio.narto.android.R
import studio.narto.android.screen.Controls
import studio.narto.android.screen.Images
import studio.narto.android.screen.Theme

class HomeShelves(private val context: Context, private val images: Images, private val open: (HomeItem) -> Unit) {
    fun add(parent: LinearLayout, shelves: List<HomeShelf>) {
        shelves.forEach { shelf ->
            val section = Theme.column(context).apply { tag = "home:${shelf.title}" }
            val scroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false; isFillViewport = false
                contentDescription = "Carrossel: ${shelf.title}"
            }
            val row = Theme.row(context).apply { gravity = android.view.Gravity.TOP }
            shelf.items.forEach { item ->
                row.addView(HomeCard(context, item, shelf.wide, images, open).root,
                    LinearLayout.LayoutParams(Theme.dp(context, if (shelf.wide) 286 else 108), -2).apply { rightMargin = Theme.dp(context, 10) })
            }
            scroll.addView(row)
            val previous = Controls.icon(context, R.drawable.ic_back, "Anterior: ${shelf.title}") {
                scroll.smoothScrollBy(-scroll.width * 4 / 5, 0)
            }.apply { background = Controls.flatSurface(context) }
            val next = Controls.icon(context, R.drawable.ic_back, "Seguinte: ${shelf.title}") {
                scroll.smoothScrollBy(scroll.width * 4 / 5, 0)
            }.apply { rotation = 180f; background = Controls.flatSurface(context) }
            fun update() {
                previous.isEnabled = scroll.canScrollHorizontally(-1); next.isEnabled = scroll.canScrollHorizontally(1)
                previous.alpha = if (previous.isEnabled) 1f else .25f; next.alpha = if (next.isEnabled) 1f else .25f
            }
            scroll.setOnScrollChangeListener { _: View, _: Int, _: Int, _: Int, _: Int -> update() }
            scroll.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> update() }
            section.addView(Theme.row(context).apply {
                addView(Theme.text(context, shelf.title, 17f).apply { typeface = Theme.weight(Theme.body(context), 600) }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(previous); addView(next)
            })
            section.addView(Theme.space(context, 7)); section.addView(scroll)
            parent.addView(section); parent.addView(Theme.space(context, 22))
        }
    }
}
