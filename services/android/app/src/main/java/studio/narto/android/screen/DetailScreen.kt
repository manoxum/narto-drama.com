package studio.narto.android.screen

import android.content.Context
import android.widget.*
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import studio.narto.android.R
import studio.narto.android.model.Detail
import studio.narto.android.model.Progress
import studio.narto.android.detail.*
import studio.narto.android.offline.OfflineStore

class DetailScreen(context: Context, detail: Detail, followed: Boolean, resume: Progress?, images: Images,
    close: () -> Unit, follow: () -> Unit, play: (Int) -> Unit,
    share: () -> Unit = { SeriesShare.send(context, detail.series) }, store: OfflineStore = OfflineStore(context),
    preferences: android.content.SharedPreferences = context.getSharedPreferences("episode-display", Context.MODE_PRIVATE),
    refresh: (() -> Unit)? = null) {
    val root = Theme.column(context).apply { setBackgroundColor(Theme.background) }
    init {
        val reload = SwipeRefreshLayout(context).apply {
            isEnabled = refresh != null
            setColorSchemeColors(Theme.accent)
            setProgressBackgroundColorSchemeColor(Theme.panel)
            setOnRefreshListener { refresh?.invoke() }
        }
        root.addView(Theme.row(context).apply {
            addView(Controls.icon(context, R.drawable.ic_back, "Voltar", action = close).apply { background = Controls.flatSurface(context) })
            addView(Space(context), LinearLayout.LayoutParams(0, 1, 1f))
            if (refresh != null) addView(Controls.icon(context, R.drawable.ic_refresh, "Atualizar série", action = {
                if (!reload.isRefreshing) { reload.isRefreshing = true; refresh() }
            }).apply { background = Controls.flatSurface(context) })
            addView(Controls.icon(context, R.drawable.ic_open_source, "Abrir no Narto Drama", action = {
                SeriesSource.open(context, detail.series)
            }).apply { background = Controls.flatSurface(context) })
            addView(Controls.icon(context, R.drawable.ic_share, "Partilhar série", action = share).apply { background = Controls.flatSurface(context) })
        })
        val content = Theme.column(context)
        content.addView(Theme.space(context, 10))
        content.addView(DetailHero(context, detail.series, images).root)
        content.addView(Theme.space(context, 12))
        val actions = Theme.row(context)
        val first = studio.narto.android.playback.ContinueEpisode.choose(detail.episodes, resume)
        if (first != null) actions.addView(Controls.action(context, R.drawable.ic_play,
            if (resume == null) "Assistir" else if (resume.completed && first.number == resume.episode) "Rever" else "Continuar · Ep. ${first.number}", true) { play(first.number) }.apply {
                contentDescription = "Reproduzir episódio ${first.number}"; tooltipText = contentDescription
            }, LinearLayout.LayoutParams(0, -2, 1f))
        else actions.addView(Theme.text(context, "Vídeo indisponível", 14f, Theme.accent), LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(Controls.icon(context, if (followed) R.drawable.ic_check else R.drawable.ic_bookmark,
            if (followed) "Retirar da minha lista" else "Guardar na minha lista", followed, follow).apply { background = Controls.flatSurface(context) },
            LinearLayout.LayoutParams(Theme.dp(context, 48), Theme.dp(context, 48)).apply { leftMargin = Theme.dp(context, 10) })
        content.addView(actions); content.addView(Theme.space(context, 16))
        if (detail.series.synopsis.isNotBlank()) content.addView(Synopsis(context, detail.series.synopsis).root)
        content.addView(Theme.space(context, 16))
        content.addView(DetailEpisodes(context, detail, resume, images, play, store, preferences).root)
        content.addView(Theme.space(context, 20))
        val scroll = Theme.scroll(context, content)
        reload.addView(scroll)
        reload.setOnChildScrollUpCallback { _, _ -> scroll.canScrollVertically(-1) }
        root.addView(reload, LinearLayout.LayoutParams(-1, 0, 1f))
    }
}
