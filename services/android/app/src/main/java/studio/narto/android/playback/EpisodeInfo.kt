package studio.narto.android.playback

import android.app.AlertDialog
import android.content.Context
import android.widget.LinearLayout
import studio.narto.android.model.Detail
import studio.narto.android.model.Episode
import studio.narto.android.offline.DownloadPolicy
import studio.narto.android.offline.OfflineStore
import studio.narto.android.screen.Theme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Presents episode facts only; temporary source addresses never enter the UI. */
class EpisodeInfo(private val context: Context, private val detail: Detail, private val episode: Episode) {
    private var dialog: AlertDialog? = null
    fun show(durationMs: Long, positionMs: Long, width: Int, height: Int) {
        close()
        val download = OfflineStore(context).find(detail.series.slug, episode.number)
        val now = System.currentTimeMillis()
        val expired = download != null && DownloadPolicy.expired(download.pinned, download.watchedAt, now)
        val content = Theme.column(context, 20)
        content.addView(Theme.eyebrow(context, "EPISÓDIO ${episode.number} / ${detail.episodes.size}"))
        content.addView(Theme.text(context, episode.title, 20f).apply { typeface = Theme.weight(Theme.body(context), 600) })
        content.addView(Theme.text(context, detail.series.title, 13f, Theme.muted))
        content.addView(Theme.space(context, 16))
        fun field(label: String, value: String) {
            val row = Theme.row(context).apply { setPadding(0, Theme.dp(context, 6), 0, Theme.dp(context, 6)) }
            row.addView(Theme.text(context, label, 12f, Theme.muted), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Theme.text(context, value, 13f).apply {
                gravity = android.view.Gravity.END; maxWidth = Theme.dp(context, 170)
            })
            content.addView(row)
        }
        fun time(milliseconds: Long): String {
            if (milliseconds <= 0) return "Ainda não disponível"
            val seconds = milliseconds / 1000
            return "${seconds / 60} min ${seconds % 60} s"
        }
        fun date(timestamp: Long) = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-PT")).format(Date(timestamp))
        field("Duração", time(durationMs))
        field("Posição atual", if (positionMs == 0L) "0 min 0 s" else time(positionMs))
        if (width > 0 && height > 0) field("Resolução", "$width × $height")
        field("Tamanho", if (download?.state == "ready" && !expired && download.bytes > 0)
            String.format(Locale.forLanguageTag("pt-PT"), "%.1f MB", download.bytes / (1024.0 * 1024)) else "Após concluir o download")
        field("Offline", when {
            expired -> "Prazo terminado"
            download?.state == "ready" -> if (download.pinned) "Download definitivo" else "Pré-carregado"
            download?.state == "queued" -> "Na fila"
            download?.state == "downloading" -> "A descarregar"
            download?.state == "paused" -> "Pré-carregamento pausado"
            download?.state == "failed" -> "Download interrompido"
            else -> "Sem arquivo local"
        })
        if (download?.completedAt != null && download.completedAt > 0) field("Data do download", date(download.completedAt))
        else if (download != null) field("Última atualização", date(download.updated))
        if (download != null && !download.pinned && download.watchedAt > 0)
            field("Limpeza prevista", date(download.watchedAt + DownloadPolicy.WATCHED_RETENTION_MS))
        if (episode.subtitle.isNotBlank()) field("Legendas", "Português")
        dialog = AlertDialog.Builder(context).setTitle("Informações do episódio")
            .setView(Theme.scroll(context, content)).setPositiveButton("Fechar", null).create().also {
                it.show()
                it.window?.setBackgroundDrawable(Theme.rounded(Theme.panel, Theme.dp(context, 8).toFloat()))
            }
    }
    fun close() { dialog?.dismiss(); dialog = null }
}
