package studio.narto.android.offline

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import studio.narto.android.R
import studio.narto.android.screen.Controls
import studio.narto.android.screen.Theme

class DownloadCard(context: Context, item: DownloadItem, open: (Download) -> Unit, remove: (Download) -> Unit) {
    val root = Theme.row(context).apply {
        background = Theme.rounded(Theme.panel, Theme.dp(context, 8).toFloat())
        val p = Theme.dp(context, 10); setPadding(p, p, p, p)
    }
    private var entry = item.entry
    private val dot = View(context).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    private val size = Theme.text(context, "", 11f, Theme.muted)
    private val state = Theme.text(context, "", 11f)
    private val play = Controls.icon(context, R.drawable.ic_play, "Assistir episódio ${entry.episode.number} offline") { open(entry) }.apply {
        background = Controls.flatSurface(context); setColorFilter(Theme.accent)
    }
    private val progress = ProgressBar(context).apply {
        indeterminateTintList = android.content.res.ColorStateList.valueOf(Theme.accent)
        contentDescription = "A descarregar o episódio ${entry.episode.number}"
    }
    private val progressSlot = FrameLayout(context).apply {
        addView(progress, FrameLayout.LayoutParams(Theme.dp(context, 20), Theme.dp(context, 20), Gravity.CENTER))
    }
    init {
        val number = FrameLayout(context).apply {
            background = Theme.rounded(Theme.background, Theme.dp(context, 6).toFloat())
            addView(Theme.text(context, entry.episode.number.toString(), 22f).apply {
                gravity = Gravity.CENTER; typeface = Theme.weight(Theme.body(context), 600)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, FrameLayout.LayoutParams(-1, -1))
            addView(dot, FrameLayout.LayoutParams(Theme.dp(context, 6), Theme.dp(context, 6), Gravity.BOTTOM or Gravity.END).apply {
                val p = Theme.dp(context, 6); setMargins(p, p, p, p)
            })
        }
        root.addView(number, LinearLayout.LayoutParams(Theme.dp(context, 40), Theme.dp(context, 60)))
        root.addView(Theme.column(context).apply {
            setPadding(Theme.dp(context, 10), 0, Theme.dp(context, 4), 0)
            addView(Theme.text(context, "Episódio ${entry.episode.number}", 13f).apply { typeface = Theme.weight(Theme.body(context), 600) })
            addView(size); addView(state)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(play)
        root.addView(progressSlot, LinearLayout.LayoutParams(Theme.dp(context, 32), Theme.dp(context, 48)))
        root.addView(Controls.icon(context, R.drawable.ic_trash, "Remover episódio ${entry.episode.number}") { remove(entry) }.apply {
            background = Controls.flatSurface(context); setColorFilter(Theme.muted)
        })
        update(item.entry)
    }
    fun update(value: Download) {
        entry = value
        val ready = value.state == "ready"
        size.text = if (value.bytes > 0) downloadSize(value.bytes) else "Por concluir"
        state.text = when (value.state) {
            "ready" -> if (value.pinned) "Guardado" else "Temporário"
            "queued" -> "Na fila"
            "downloading" -> "A descarregar"
            "paused" -> "Em pausa"
            "failed" -> "Interrompido"
            "Sem espaço" -> "Sem espaço"
            else -> "Indisponível"
        }
        val color = if (ready) { if (value.pinned) Color.rgb(108, 216, 182) else Color.rgb(119, 182, 246) }
            else if (value.state in listOf("failed", "Sem espaço")) Theme.accent else Theme.muted
        state.setTextColor(color)
        state.tooltipText = if (ready && !value.pinned) "Pré-carregado: removido 48h após assistir." else state.text
        dot.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            if (ready && !value.pinned) { setColor(Color.TRANSPARENT); setStroke(Theme.dp(root.context, 1), color) }
            else setColor(color)
        }
        play.visibility = if (ready) View.VISIBLE else View.GONE
        progressSlot.visibility = if (value.state == "downloading") View.VISIBLE else View.GONE
    }
}
