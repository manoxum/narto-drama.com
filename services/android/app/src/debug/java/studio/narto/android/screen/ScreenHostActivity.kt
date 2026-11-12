package studio.narto.android.screen

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager

/** Debug-only UI fixture host, isolated from MainActivity's source and sync work. */
@androidx.media3.common.util.UnstableApi
class ScreenHostActivity : studio.narto.android.pip.PictureInPictureActivity() {
    var fixturePlayer: studio.narto.android.playback.PlayerScreen? = null
    override val picturePlayer get() = fixturePlayer
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        setContentView(Theme.column(this))
    }
    override fun setContentView(view: View?) {
        requireNotNull(view)
        val p = Theme.dp(this, 18)
        view.setPadding(p, p, p, p)
        view.setBackgroundColor(Theme.background)
        super.setContentView(view)
    }
}
