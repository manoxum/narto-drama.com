package studio.narto.android.screen

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager

/** Debug-only UI fixture host, isolated from MainActivity's source and sync work. */
class ScreenHostActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        setContentView(Theme.column(this))
    }
    override fun setContentView(view: View) {
        val p = Theme.dp(this, 18)
        view.setPadding(p, p, p, p)
        view.setBackgroundColor(Theme.background)
        super.setContentView(view)
    }
}
