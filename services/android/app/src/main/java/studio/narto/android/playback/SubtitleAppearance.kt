package studio.narto.android.playback

import android.graphics.Color
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import studio.narto.android.screen.Theme

@androidx.media3.common.util.UnstableApi
internal object SubtitleAppearance {
    fun apply(view: SubtitleView) {
        view.setStyle(CaptionStyleCompat(Color.WHITE, Color.TRANSPARENT, Color.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_OUTLINE, Color.rgb(17, 17, 19),
            Theme.weight(Theme.body(view.context), 500)))
        // Source windows and spans must not put an opaque box behind the text again.
        view.setApplyEmbeddedStyles(false)
        view.setUserDefaultTextSize()
    }
}
