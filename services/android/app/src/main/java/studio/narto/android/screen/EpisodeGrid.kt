package studio.narto.android.screen

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import studio.narto.android.model.Detail
import studio.narto.android.offline.OfflineStore
import studio.narto.android.detail.EpisodeAvailability

/** Dots distinguish complete pinned files from complete temporary preloads. */
class EpisodeGrid(context: Context, detail: Detail, selected: Int?, private val store: OfflineStore = OfflineStore(context), play: (Int) -> Unit) {
    val root = Theme.column(context)
    private val cells = mutableMapOf<Int, Pair<FrameLayout, View>>()
    private var stop: (() -> Unit)? = null
    init {
        val width = 64 * context.resources.configuration.fontScale.coerceAtLeast(1f)
        val columns = ((context.resources.configuration.screenWidthDp - 44) / width).toInt().coerceIn(2, 5)
        detail.episodes.chunked(columns).forEach { chunk ->
            val row = Theme.row(context)
            chunk.forEach { episode ->
                val cell = FrameLayout(context).apply {
                    minimumHeight = Theme.dp(context, 48)
                    background = Controls.surface(context, selected = selected == episode.number)
                    isFocusable = true; isClickable = true; setOnClickListener { play(episode.number) }
                    addView(Theme.text(context, episode.number.toString(), 16f).apply {
                        gravity = Gravity.CENTER; typeface = Theme.weight(Theme.body(context), 700)
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }, FrameLayout.LayoutParams(-1, -1))
                }
                val dot = View(context).apply {
                    tag = "offline-dot"
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                cell.addView(dot, FrameLayout.LayoutParams(Theme.dp(context, 8), Theme.dp(context, 8), Gravity.BOTTOM or Gravity.END).apply {
                    val inset = Theme.dp(context, 8); setMargins(inset, inset, inset, inset)
                })
                cells[episode.number] = cell to dot
                row.addView(cell, LinearLayout.LayoutParams(0, Theme.dp(context, 56), 1f).apply {
                    val gap = Theme.dp(context, 3); setMargins(gap, gap, gap, gap)
                })
            }
            repeat(columns - chunk.size) { row.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f)) }
            root.addView(row)
        }
        fun update() {
            val entries = store.entries().filter { it.slug == detail.series.slug }.associateBy { it.episode.number }
            detail.episodes.forEach { episode ->
                val (cell, dot) = cells.getValue(episode.number)
                val entry = entries[episode.number]
                val state = EpisodeAvailability.read(episode, entry, System.currentTimeMillis())
                dot.visibility = if (state.offline) View.VISIBLE else View.INVISIBLE
                dot.isSelected = state.pinned
                dot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (entry?.pinned == true) setColor(Color.rgb(108, 216, 182))
                    else { setColor(Color.TRANSPARENT); setStroke(Theme.dp(context, 2), Color.rgb(119, 182, 246)) }
                }
                cell.contentDescription = state.description
                cell.tooltipText = cell.contentDescription
                cell.isEnabled = state.enabled
                cell.alpha = if (cell.isEnabled) 1f else .35f
            }
        }
        update()
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) { update(); stop = store.observe { root.post { update() } } }
            override fun onViewDetachedFromWindow(view: View) { stop?.invoke(); stop = null }
        })
    }
}
