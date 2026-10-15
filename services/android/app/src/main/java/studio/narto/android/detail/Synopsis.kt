package studio.narto.android.detail

import android.content.Context
import android.widget.LinearLayout
import studio.narto.android.R
import studio.narto.android.screen.Controls
import studio.narto.android.screen.Theme

class Synopsis(context: Context, value: String) {
    val root = Theme.column(context)
    private var expanded = false
    private val text = Theme.text(context, value, 14f, Theme.muted).apply {
        tag = "synopsis-summary"; maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END
    }
    init {
        root.addView(text)
        val toggle = Controls.icon(context, R.drawable.ic_back, "Expandir sinopse") {}.apply {
            rotation = 270f; background = Controls.flatSurface(context)
            setOnClickListener {
                expanded = !expanded; text.maxLines = if (expanded) Int.MAX_VALUE else 3
                rotation = if (expanded) 90f else 270f
                contentDescription = if (expanded) "Recolher sinopse" else "Expandir sinopse"
                tooltipText = contentDescription
            }
        }
        root.addView(toggle, LinearLayout.LayoutParams(Theme.dp(context, 48), Theme.dp(context, 48)).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL })
    }
}
