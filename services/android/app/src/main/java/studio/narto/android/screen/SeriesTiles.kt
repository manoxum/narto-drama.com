package studio.narto.android.screen

import android.content.Context
import android.graphics.Typeface
import android.widget.*
import android.view.ViewGroup
import android.view.Gravity
import studio.narto.android.R
import studio.narto.android.model.Series

class SeriesTiles(private val context: Context, private val images: Images, private val open: (Series) -> Unit) {
    fun add(parent: LinearLayout, items: List<Series>, resume: Map<String, String>) {
        val width = context.resources.configuration.screenWidthDp
        val columns = if (width >= 700) 4 else if (width >= 500) 3 else 2
        items.chunked(columns).forEach { chunk ->
            val row = Theme.row(context)
            chunk.forEach { series ->
                val card = Theme.column(context).apply { isFocusable = true; contentDescription = series.title }
                val poster = ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP; contentDescription = series.title
                    background = Theme.rounded(Theme.panel, Theme.dp(context, 14).toFloat()); clipToOutline = true
                }
                val height = ((width - 52) / columns * 1.34).toInt()
                val cover = FrameLayout(context)
                cover.addView(poster, FrameLayout.LayoutParams(-1, -1))
                if (series.episodeCount > 0) {
                    val badge = Theme.row(context).apply {
                        val p = Theme.dp(context, 6); setPadding(p, 0, p, 0)
                        background = Theme.rounded(android.graphics.Color.argb(220, 16, 17, 23), Theme.dp(context, 8).toFloat())
                        contentDescription = "${series.episodeCount} episódios"
                    }
                    badge.addView(ImageView(context).apply { setImageResource(R.drawable.ic_play) }, LinearLayout.LayoutParams(Theme.dp(context, 11), Theme.dp(context, 11)))
                    badge.addView(Theme.text(context, series.episodeCount.toString(), 10f))
                    cover.addView(badge, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply {
                        val p = Theme.dp(context, 8); setMargins(p, p, p, p)
                    })
                }
                card.addView(cover, LinearLayout.LayoutParams(-1, Theme.dp(context, height)))
                images.load(series.poster, poster)
                card.addView(Theme.space(context, 7))
                card.addView(Theme.text(context, series.title, 14f).apply {
                    maxLines = 2; minLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                    typeface = Typeface.create(Theme.body(context), Typeface.BOLD)
                })
                resume[series.slug]?.let { card.addView(Theme.text(context, it.replace("Episódio ", "Ep. "), 11f, Theme.muted)) }
                card.setOnClickListener { open(series) }
                row.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, Theme.dp(context, 10), Theme.dp(context, 18)) })
            }
            repeat(columns - chunk.size) { row.addView(Space(context), LinearLayout.LayoutParams(0, 1, 1f)) }
            parent.addView(row, ViewGroup.LayoutParams(-1, -2))
        }
    }
}
