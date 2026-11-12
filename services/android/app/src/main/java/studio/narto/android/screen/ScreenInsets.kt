package studio.narto.android.screen

import android.content.Context
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

object ScreenInsets {
    fun apply(context: Context, view: View, pairing: Boolean) {
        val pad = Theme.dp(context, if (pairing) 24 else 18)
        // Establish the page gutter even when replacing an already attached root:
        // some devices do not deliver new window insets until the bars change.
        view.setPadding(pad, pad, pad, pad)
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            if ((context as? android.app.Activity)?.isInPictureInPictureMode == true) v.setPadding(0, 0, 0, 0)
            else v.setPadding(pad, pad + bars.top, pad, pad + bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(view)
    }
}
