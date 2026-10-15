package studio.narto.android.home

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import studio.narto.android.R
import studio.narto.android.screen.Images
import studio.narto.android.screen.Theme

class HomeCard(context: Context, item: HomeItem, wide: Boolean, images: Images, open: (HomeItem) -> Unit) {
    val root = Theme.column(context)
    init {
        root.isFocusable = true; root.isClickable = true
        val action = if (item.offline != null) "Assistir offline" else if (item.episode != null) "Continuar" else "Ver"
        root.contentDescription = "$action ${item.series.title}${if (item.caption.isNotEmpty()) ": ${item.caption}" else ""}"
        root.setOnClickListener { open(item) }
        val poster = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setBackgroundColor(Theme.panel)
        }
        val cover = FrameLayout(context).apply {
            background = Theme.rounded(Theme.panel, Theme.dp(context, 8).toFloat()); clipToOutline = true
            addView(poster, FrameLayout.LayoutParams(-1, -1))
        }
        HomePoster.bind(poster, item.series.poster, images)
        val title = Theme.text(context, item.series.title, if (wide) 15f else 12f).apply {
            typeface = Theme.weight(Theme.body(context), 600); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val caption = Theme.text(context, item.caption.ifBlank { item.series.tags.take(2).joinToString(" · ") }, 11f, Theme.muted).apply {
            maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        if (wide) {
            cover.addView(View(context).apply { background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, Color.argb(235, 0, 0, 0)))
            }, FrameLayout.LayoutParams(-1, -1))
            cover.addView(Theme.column(context, 12).apply {
                setPadding(Theme.dp(context, 12), Theme.dp(context, 12), Theme.dp(context, 50), Theme.dp(context, 14))
                addView(title); addView(caption)
            }, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            cover.addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_play); setColorFilter(Color.WHITE)
                val p = Theme.dp(context, 9); setPadding(p, p, p, p)
                background = Theme.rounded(Color.argb(100, 0, 0, 0), Theme.dp(context, 20).toFloat())
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, FrameLayout.LayoutParams(Theme.dp(context, 38), Theme.dp(context, 38), Gravity.BOTTOM or Gravity.END).apply {
                rightMargin = Theme.dp(context, 12); bottomMargin = Theme.dp(context, 15)
            })
            item.fraction?.let { fraction ->
                cover.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 1000; progress = (fraction * 1000).toInt(); progressTintList = android.content.res.ColorStateList.valueOf(Theme.accent)
                    contentDescription = "${(fraction * 100).toInt()}% visto"
                }, FrameLayout.LayoutParams(-1, Theme.dp(context, 4), Gravity.BOTTOM))
            }
        } else {
            val badge = Theme.text(context, if (item.offline != null) "Ep. ${item.episode}" else "${item.series.episodeCount.takeIf { it > 0 } ?: "—"} ep.", 10f).apply {
                val p = Theme.dp(context, 5); setPadding(p, p, p, p)
                background = Theme.rounded(Color.argb(225, 16, 17, 23), Theme.dp(context, 4).toFloat())
            }
            cover.addView(badge, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { leftMargin = Theme.dp(context, 6); bottomMargin = Theme.dp(context, 6) })
            item.offline?.let { entry ->
                cover.addView(View(context).apply {
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        if (entry.pinned) setColor(Color.rgb(108, 216, 182)) else { setColor(Color.TRANSPARENT); setStroke(Theme.dp(context, 2), Color.rgb(119, 182, 246)) }
                    }
                }, FrameLayout.LayoutParams(Theme.dp(context, 9), Theme.dp(context, 9), Gravity.TOP or Gravity.END).apply { topMargin = Theme.dp(context, 8); rightMargin = Theme.dp(context, 8) })
            }
        }
        root.addView(cover, LinearLayout.LayoutParams(-1, Theme.dp(context, if (wide) 162 else 154)))
        if (!wide) { root.addView(Theme.space(context, 5)); root.addView(title); root.addView(caption) }
    }
}
