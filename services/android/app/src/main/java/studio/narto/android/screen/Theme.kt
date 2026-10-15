package studio.narto.android.screen

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.*
import studio.narto.android.R

object Theme {
    val background = Color.rgb(17, 17, 17)
    val panel = Color.rgb(27, 27, 29)
    val accent = Color.rgb(242, 78, 99)
    val muted = Color.rgb(167, 170, 185)
    private var bodyFont: Typeface? = null
    private var displayFont: Typeface? = null
    fun body(context: Context): Typeface = bodyFont ?: context.resources.getFont(R.font.dm_sans).also { bodyFont = it }
    fun display(context: Context): Typeface = displayFont ?: context.resources.getFont(R.font.cormorant_garamond).also { displayFont = it }
    fun weight(font: Typeface, value: Int) = if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(font, value, false) else Typeface.create(font, if (value >= 600) Typeface.BOLD else Typeface.NORMAL)
    fun dp(context: Context, value: Int) = (context.resources.displayMetrics.density * value).toInt()
    fun rounded(color: Int, radius: Float = 20f, stroke: Boolean = false) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius; if (stroke) setStroke(1, Color.rgb(49, 51, 63))
    }
    fun column(context: Context, padding: Int = 0) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val p = dp(context, padding); setPadding(p, p, p, p)
    }
    fun row(context: Context) = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
    fun text(context: Context, value: String, size: Float = 14f, color: Int = Color.WHITE) = TextView(context).apply {
        text = value; textSize = size; setTextColor(color); typeface = body(context)
        includeFontPadding = false; letterSpacing = .01f; setLineSpacing(dp(context, 3).toFloat(), 1.08f)
        setPadding(0, dp(context, 4), 0, dp(context, 4))
    }
    fun title(context: Context, value: String) = text(context, value, 34f).apply {
        typeface = weight(display(context), 600); letterSpacing = -.02f; setLineSpacing(0f, 1f)
    }
    fun eyebrow(context: Context, value: String) = text(context, value, 11f, accent).apply {
        letterSpacing = .14f; typeface = weight(body(context), 600)
    }
    fun button(context: Context, value: String, primary: Boolean = false, action: () -> Unit) = Button(context).apply {
        text = value; isAllCaps = false; textSize = 14f; setTextColor(Color.WHITE); typeface = Typeface.create(body(context), Typeface.BOLD)
        background = Controls.surface(context, primary); letterSpacing = .02f
        setPadding(dp(context, 14), 0, dp(context, 14), 0); minHeight = dp(context, 52)
        setOnClickListener { action() }
    }
    fun scroll(context: Context, child: View) = ScrollView(context).apply { isFillViewport = true; isVerticalScrollBarEnabled = false; addView(child) }
    fun space(context: Context, size: Int) = View(context).apply { layoutParams = ViewGroup.LayoutParams(1, dp(context, size)) }
}
