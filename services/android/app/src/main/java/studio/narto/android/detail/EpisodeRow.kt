package studio.narto.android.detail

import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.*
import studio.narto.android.model.*
import studio.narto.android.offline.Download
import studio.narto.android.screen.Controls
import studio.narto.android.screen.Images
import studio.narto.android.screen.Theme
import studio.narto.android.home.HomePoster

class EpisodeRow(context: Context, series: Series, private val episode: Episode, progress: Progress?, images: Images, play: (Int) -> Unit) {
    val number get() = episode.number
    val root = Theme.row(context).apply {
        tag = "episode-row:${episode.number}"; background = Controls.flatSurface(context)
        isFocusable = true; isClickable = true; setOnClickListener { play(episode.number) }
        minimumHeight = Theme.dp(context, 76)
        val p = Theme.dp(context, 5); setPadding(0, p, 0, p)
    }
    private val dot = View(context).apply { tag = "offline-dot"; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    init {
        val poster = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; background = Theme.rounded(Theme.panel, Theme.dp(context, 6).toFloat()); clipToOutline = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        HomePoster.bind(poster, series.poster, images)
        root.addView(poster, LinearLayout.LayoutParams(Theme.dp(context, 100), Theme.dp(context, 64)))
        root.addView(Theme.column(context).apply {
            setPadding(Theme.dp(context, 12), 0, Theme.dp(context, 8), 0)
            val title = if (episode.title.isBlank() || episode.title.matches(Regex("(?i)(epis[oó]dio|episode)\\s*${episode.number}"))) "Episódio ${episode.number}" else "${episode.number}. ${episode.title}"
            addView(Theme.text(context, title, 13f).apply { typeface = Theme.weight(Theme.body(context), 600); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
            if (progress?.episode == episode.number) addView(Theme.text(context, if (progress.completed || progress.position / progress.duration.coerceAtLeast(1.0) >= .95) "Assistido" else "${kotlin.math.ceil((progress.duration - progress.position).coerceAtLeast(0.0) / 60).toInt()} min restantes", 11f, Theme.muted))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(dot, LinearLayout.LayoutParams(Theme.dp(context, 8), Theme.dp(context, 8)).apply { rightMargin = Theme.dp(context, 8) })
    }
    fun update(entry: Download?) {
        val state = EpisodeAvailability.read(episode, entry, System.currentTimeMillis())
        root.contentDescription = state.description; root.tooltipText = state.description
        root.isEnabled = state.enabled; root.alpha = if (state.enabled) 1f else .35f
        dot.visibility = if (state.offline) View.VISIBLE else View.INVISIBLE
        dot.isSelected = state.pinned
        dot.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            if (state.pinned) setColor(Color.rgb(108, 216, 182)) else { setColor(Color.TRANSPARENT); setStroke(Theme.dp(root.context, 2), Color.rgb(119, 182, 246)) }
        }
    }
}
