package studio.narto.android.playback

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.widget.Switch
import studio.narto.android.screen.Theme

/** Preferences belong to the session, never to an individual episode view. */
@androidx.media3.common.util.UnstableApi
class PlaybackSettings(private val context: Context, private val captionsChanged: (Boolean) -> Unit = {}) {
    private val playback = context.getSharedPreferences("playback-settings", Context.MODE_PRIVATE)
    private val downloads = context.getSharedPreferences("download-settings", Context.MODE_PRIVATE)
    private var dialog: AlertDialog? = null
    var autoNext: Boolean
        get() = playback.getBoolean("auto-next", true)
        set(value) { playback.edit().putBoolean("auto-next", value).apply() }
    var preload: Boolean
        get() = downloads.getBoolean("preload", true)
        set(value) {
            downloads.edit().putBoolean("preload", value).apply()
            if (!value) studio.narto.android.offline.Downloads.pausePreload(context.applicationContext)
        }
    var subtitles: Boolean
        get() = playback.getBoolean("subtitles", true)
        set(value) { playback.edit().putBoolean("subtitles", value).apply(); captionsChanged(value) }
    fun show() {
        close()
        val content = Theme.column(context, 20)
        fun option(label: String, checked: Boolean, change: (Boolean) -> Unit) = Switch(context).apply {
            text = label; contentDescription = label; textSize = 14f; setTextColor(android.graphics.Color.WHITE)
            typeface = Theme.body(context); minHeight = Theme.dp(context, 56); isChecked = checked
            thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(Theme.accent, Theme.muted))
            trackTintList = ColorStateList.valueOf(Theme.panel)
            setOnCheckedChangeListener { _, value -> change(value) }
        }
        content.addView(option("Avançar automaticamente", autoNext) { autoNext = it })
        content.addView(option("Legendas", subtitles) { subtitles = it })
        content.addView(option("Pré-carregar próximos 5", preload) { preload = it })
        content.addView(Theme.text(context, "Pré-carregamento apenas em Wi-Fi. Os downloads manuais continuam disponíveis.", 12f, Theme.muted))
        dialog = AlertDialog.Builder(context).setTitle("Configurações do leitor").setView(content)
            .setPositiveButton("Concluído", null).create().also { it.show() }
    }
    fun close() { dialog?.dismiss(); dialog = null }
}
