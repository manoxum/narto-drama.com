package studio.narto.android.screen

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout

/** Shared touch targets and accessible names for icon-led actions. */
object Controls {
    fun surface(context: Context, primary: Boolean = false, selected: Boolean = false) = RippleDrawable(
        ColorStateList.valueOf(Color.argb(45, 255, 255, 255)),
        Theme.rounded(if (primary) Theme.accent else if (selected) Color.rgb(55, 32, 43) else Theme.panel, Theme.dp(context, 8).toFloat(), !primary),
        Theme.rounded(Color.WHITE, Theme.dp(context, 8).toFloat()))

    fun flatSurface(context: Context) = RippleDrawable(ColorStateList.valueOf(Color.argb(35, 255, 255, 255)),
        null, Theme.rounded(Color.WHITE, Theme.dp(context, 6).toFloat()))

    private fun configure(view: View, label: String, action: () -> Unit) {
        view.contentDescription = label; view.tooltipText = label
        view.isFocusable = true; view.minimumHeight = Theme.dp(view.context, 48)
        view.setOnClickListener { action() }
    }

    fun icon(context: Context, icon: Int, label: String, selected: Boolean = false, action: () -> Unit) = ImageButton(context).apply {
        setImageResource(icon); imageTintList = ColorStateList(
            arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
            intArrayOf(Theme.muted, if (selected) Theme.accent else Color.WHITE))
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val inset = Theme.dp(context, 13); setPadding(inset, inset, inset, inset)
        background = surface(context, selected = selected); minimumWidth = Theme.dp(context, 48)
        layoutParams = LinearLayout.LayoutParams(Theme.dp(context, 48), Theme.dp(context, 48))
        configure(this, label, action)
    }

    fun action(context: Context, icon: Int, label: String, primary: Boolean = false, action: () -> Unit) = Theme.row(context).apply {
        gravity = Gravity.CENTER; background = surface(context, primary)
        val p = Theme.dp(context, 16); setPadding(p, Theme.dp(context, 12), p, Theme.dp(context, 12))
        addView(ImageView(context).apply {
            setImageResource(icon); setColorFilter(Color.WHITE); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(Theme.dp(context, 22), Theme.dp(context, 22)))
        addView(Theme.text(context, label, 14f).apply {
            typeface = Theme.weight(Theme.body(context), 600); letterSpacing = .01f
            setPadding(Theme.dp(context, 10), 0, 0, 0); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        configure(this, label, action)
    }
}
