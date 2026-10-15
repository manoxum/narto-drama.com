package studio.narto.android.playback

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupMenu
import studio.narto.android.R
import studio.narto.android.screen.Controls
import studio.narto.android.screen.Theme

class PlaybackControls(context: Context, previous: (() -> Unit)?, next: (() -> Unit)?, renew: () -> Unit,
    speed: (Float) -> Unit, download: View? = null, settings: (() -> Unit)? = null) {
    val root = Theme.row(context).apply {
        background = Theme.rounded(Theme.panel, Theme.dp(context, 8).toFloat(), true)
        val p = Theme.dp(context, 4); setPadding(0, p, 0, p)
    }
    init {
        fun add(view: View) {
            view.background = Controls.flatSurface(context)
            root.addView(view, LinearLayout.LayoutParams(0, Theme.dp(context, 48), 1f))
        }
        add(Controls.icon(context, R.drawable.ic_previous, "Episódio anterior") { previous?.invoke() }.apply {
            isEnabled = previous != null; alpha = if (isEnabled) 1f else .35f
        })
        val speedButton = Controls.icon(context, R.drawable.ic_speed, "Velocidade de reprodução") {}
        add(speedButton)
        speedButton.setOnClickListener {
            PopupMenu(context, speedButton).apply {
                val values = listOf(1f, 1.25f, 1.5f, 2f)
                val labels = listOf("1×", "1,25×", "1,5×", "2×")
                values.indices.forEach { index -> menu.add(0, index, index, labels[index]) }
                setOnMenuItemClickListener { item ->
                    speed(values[item.itemId]); speedButton.contentDescription = "Velocidade: ${item.title}"
                    speedButton.tooltipText = speedButton.contentDescription; true
                }
                show()
            }
        }
        add(Controls.icon(context, R.drawable.ic_refresh, "Renovar ligação do vídeo", action = renew))
        download?.let(::add)
        settings?.let { add(Controls.icon(context, R.drawable.ic_settings, "Configurações do leitor", action = it)) }
        add(Controls.icon(context, R.drawable.ic_next, "Próximo episódio") { next?.invoke() }.apply {
            isEnabled = next != null; alpha = if (isEnabled) 1f else .35f
        })
    }
}
