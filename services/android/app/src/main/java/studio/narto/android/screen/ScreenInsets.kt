package studio.narto.android.screen

import android.content.Context
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

object ScreenInsets {
    fun apply(context: Context, view: View, pairing: Boolean) {
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val pad = Theme.dp(context, if (pairing) 24 else 18)
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(pad, pad + bars.top, pad, pad + bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(view)
    }
}
