package studio.narto.android.detail

import android.content.Context
import android.content.SharedPreferences
import android.view.View
import android.widget.LinearLayout
import studio.narto.android.R
import studio.narto.android.model.*
import studio.narto.android.offline.OfflineStore
import studio.narto.android.screen.*

class DetailEpisodes(private val context: Context, private val detail: Detail, private val resume: Progress?, private val images: Images,
    private val play: (Int) -> Unit, private val store: OfflineStore = OfflineStore(context),
    private val preferences: SharedPreferences = context.getSharedPreferences("episode-display", Context.MODE_PRIVATE)) {
    val root = Theme.column(context)
    private val body = Theme.column(context)
    private var descending = preferences.getBoolean("descending", false)
    private var grid = preferences.getBoolean("grid", false)
    private var limit = 24
    private var rows = emptyList<EpisodeRow>()
    private var stop: (() -> Unit)? = null
    private val order = Controls.icon(context, R.drawable.ic_sort, "Mostrar mais recentes primeiro") {
        descending = !descending; preferences.edit().putBoolean("descending", descending).apply(); limit = 24; render()
    }.apply { background = Controls.flatSurface(context) }
    private val mode = Controls.icon(context, R.drawable.ic_grid, "Mostrar grelha de episódios") {
        grid = !grid; preferences.edit().putBoolean("grid", grid).apply(); limit = 24; render()
    }.apply { background = Controls.flatSurface(context) }
    init {
        root.addView(Theme.row(context).apply {
            addView(Theme.text(context, "Episódios · ${detail.episodes.size}", 18f).apply { typeface = Theme.weight(Theme.body(context), 600) }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(order); addView(mode)
        })
        root.addView(Theme.space(context, 8)); root.addView(body); render()
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) { update(); stop = store.observe { root.post { update() } } }
            override fun onViewDetachedFromWindow(view: View) { stop?.invoke(); stop = null }
        })
    }
    private fun render() {
        order.contentDescription = if (descending) "Mostrar mais antigos primeiro" else "Mostrar mais recentes primeiro"; order.tooltipText = order.contentDescription
        mode.setImageResource(if (grid) R.drawable.ic_list else R.drawable.ic_grid)
        mode.contentDescription = if (grid) "Mostrar lista de episódios" else "Mostrar grelha de episódios"; mode.tooltipText = mode.contentDescription
        body.removeAllViews(); rows = emptyList()
        val sorted = detail.episodes.sortedBy { it.number }.let { if (descending) it.reversed() else it }.take(limit)
        if (grid) body.addView(EpisodeGrid(context, detail.copy(episodes = sorted), resume?.episode, store, play).root)
        else {
            rows = sorted.map { EpisodeRow(context, detail.series, it, resume, images, play) }
            rows.forEach { body.addView(it.root) }; update()
        }
        if (limit < detail.episodes.size) body.addView(Theme.button(context, "Ver mais episódios") { limit += 24; render() })
    }
    private fun update() {
        val entries = store.entries().filter { it.slug == detail.series.slug }.associateBy { it.episode.number }
        rows.forEach { row -> row.update(entries[row.number]) }
    }
}
