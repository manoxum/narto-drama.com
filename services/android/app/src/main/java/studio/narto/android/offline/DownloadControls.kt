package studio.narto.android.offline

import android.content.Context
import android.os.Handler
import android.os.Looper
import studio.narto.android.R
import studio.narto.android.model.Detail
import studio.narto.android.model.Episode
import studio.narto.android.screen.Controls

@androidx.media3.common.util.UnstableApi
class DownloadControls(context: Context, detail: Detail, episode: Episode,
    private val store: OfflineStore = OfflineStore(context),
    private val preferences: android.content.SharedPreferences = context.getSharedPreferences("download-settings", Context.MODE_PRIVATE),
    private val wifiAvailable: () -> Boolean = { DownloadPolicy.wifi(context) },
    private val prepare: () -> Unit = { Downloads.preload(context, detail, episode.number) },
    private val now: () -> Long = android.os.SystemClock::elapsedRealtime, info: (Long) -> Unit = {}) {
    private val handler = Handler(Looper.getMainLooper())
    private var released = false
    private val schedule = PreloadSchedule()
    private val window = listOf(episode) + DownloadPolicy.next(detail.episodes, episode.number)
    val button = Controls.icon(context, R.drawable.ic_download, "Baixar para offline") {
        val entry = store.find(detail.series.slug, episode.number)
        if (entry?.pinned == true) Downloads.remove(context, entry)
        else Downloads.enqueue(context, detail, episode.number, true)
    }
    private val changed = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "preload") schedule.reset()
    }
    private val tick = object : Runnable {
        override fun run() {
            if (released) return
            val entry = store.find(detail.series.slug, episode.number)
            button.contentDescription = if (entry?.pinned == true) "Remover download" else "Baixar para offline"
            button.tooltipText = button.contentDescription
            button.setImageResource(if (entry?.state == "ready" && entry.pinned) R.drawable.ic_check else R.drawable.ic_download)
            button.setColorFilter(if (entry?.state == "ready") studio.narto.android.screen.Theme.accent else android.graphics.Color.WHITE)
            val state = when (entry?.state) {
                "ready" -> "${if (entry.pinned) "Guardado offline" else "Pré-carregado"} · ${entry.bytes / (1024 * 1024)} MB"
                "queued" -> "Download na fila"
                "paused" -> "Pré-carregamento pausado"
                "downloading" -> "A baixar · ${entry.bytes / (1024 * 1024)} MB"
                "failed" -> "Download interrompido. Tenta novamente."
                else -> ""
            }
            button.tooltipText = listOf(button.contentDescription.toString(), state).filter { it.isNotBlank() }.joinToString(" · ")
            if (android.os.Build.VERSION.SDK_INT >= 30) button.stateDescription = state
            info(if (entry?.state == "ready") entry.bytes else 0)
            val wifi = wifiAvailable()
            val states = window.map { store.find(detail.series.slug, it.number)?.state }
            if (schedule.prepare(preferences.getBoolean("preload", true), wifi, states, now())) prepare()
            handler.postDelayed(this, 1000)
        }
    }
    init { preferences.registerOnSharedPreferenceChangeListener(changed); tick.run() }
    fun release() { released = true; handler.removeCallbacksAndMessages(null); preferences.unregisterOnSharedPreferenceChangeListener(changed) }
}
