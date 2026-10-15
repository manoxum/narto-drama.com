package studio.narto.android.screen

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import studio.narto.android.R

class NavigationBar(context: Context, selected: String, navigate: (String) -> Unit) {
    val root = Theme.row(context).apply {
        setBackgroundColor(Theme.background)
        val p = Theme.dp(context, 5); setPadding(p, p, p, p)
    }
    init {
        listOf(Triple("discover", "Descobrir", R.drawable.ic_home), Triple("list", "Minha lista", R.drawable.ic_heart),
            Triple("history", "Histórico", R.drawable.ic_history), Triple("downloads", "Downloads offline", R.drawable.ic_download)).forEach { (id, label, icon) ->
            val active = id == selected || (id == "discover" && selected == "explore")
            val item = Theme.column(context).apply {
                gravity = Gravity.CENTER
                background = Controls.flatSurface(context)
                isSelected = active; isFocusable = true; isClickable = true
                minimumHeight = Theme.dp(context, 56)
                contentDescription = label; tooltipText = label
                setOnClickListener { navigate(id) }
                addView(Theme.space(context, 6))
                addView(ImageView(context).apply {
                    setImageResource(icon); setColorFilter(if (active) Theme.accent else Theme.muted)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LinearLayout.LayoutParams(Theme.dp(context, 24), Theme.dp(context, 24)))
                addView(Theme.space(context, 8))
                addView(View(context).apply {
                    tag = "tab-underline"
                    background = Theme.rounded(Theme.accent, Theme.dp(context, 2).toFloat())
                    visibility = if (active) View.VISIBLE else View.INVISIBLE
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LinearLayout.LayoutParams(Theme.dp(context, 30), Theme.dp(context, 3)))
            }
            root.addView(item, LinearLayout.LayoutParams(0, Theme.dp(context, 56), 1f).apply {
                val gap = Theme.dp(context, 2); setMargins(gap, 0, gap, 0)
            })
        }
    }
}
