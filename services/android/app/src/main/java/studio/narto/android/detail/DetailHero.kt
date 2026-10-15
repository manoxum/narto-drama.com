package studio.narto.android.detail

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*
import studio.narto.android.model.Series
import studio.narto.android.screen.Images
import studio.narto.android.screen.Theme

class DetailHero(context: Context, series: Series, images: Images) {
    val root = FrameLayout(context).apply {
        background = Theme.rounded(Theme.panel, Theme.dp(context, 8).toFloat()); clipToOutline = true
        layoutParams = LinearLayout.LayoutParams(-1, Theme.dp(context, 340))
    }
    init {
        val poster = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        root.addView(poster, FrameLayout.LayoutParams(-1, -1)); images.load(series.poster, poster)
        root.addView(android.view.View(context).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, Color.argb(180, 17, 17, 17), Theme.background))
        }, FrameLayout.LayoutParams(-1, -1))
        root.addView(Theme.column(context, 14).apply {
            addView(Theme.text(context, series.title, 25f).apply { typeface = Theme.weight(Theme.body(context), 700); maxLines = 4; ellipsize = android.text.TextUtils.TruncateAt.END })
            val audio = mapOf("dubbed" to "Dublado", "subtitled" to "Legendado", "original" to "Áudio original")[series.audio]
            val state = mapOf("completed" to "Completo", "ongoing" to "Em lançamento")[series.status]
            val metadata = (series.tags + listOfNotNull(series.year?.toString(), audio, state)).joinToString(" · ")
            if (metadata.isNotBlank()) addView(Theme.text(context, metadata, 12f, Theme.muted).apply { maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END })
        }, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
    }
}
