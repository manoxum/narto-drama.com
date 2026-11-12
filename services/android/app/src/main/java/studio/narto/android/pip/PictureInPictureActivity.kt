package studio.narto.android.pip

import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import studio.narto.android.R
import studio.narto.android.playback.PlayerScreen

@androidx.media3.common.util.UnstableApi
abstract class PictureInPictureActivity : ComponentActivity() {
    protected open val picturePlayer: PlayerScreen? get() = null
    private val action = "studio.narto.android.PICTURE_CAPTIONS"
    private val captions = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == action) { picturePlayer?.toggleCaptions(); refreshPictureInPicture() }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(this, captions, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    private fun parameters(): PictureInPictureParams {
        val enabled = picturePlayer?.captionsEnabled != false
        val title = if (enabled) "Desligar legendas" else "Ligar legendas"
        val intent = PendingIntent.getBroadcast(this, 0, Intent(action).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val toggle = RemoteAction(Icon.createWithResource(this, R.drawable.ic_captions), title, title, intent)
        return PictureInPictureParams.Builder().setAspectRatio(picturePlayer?.pictureAspectRatio ?: Rational(16, 9)).setActions(listOf(toggle)).build()
    }
    fun refreshPictureInPicture() { if (isInPictureInPictureMode) setPictureInPictureParams(parameters()) }
    fun openPictureInPicture(): Boolean {
        val player = picturePlayer ?: return false
        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false
        player.pictureInPicture(true)
        val entered = runCatching { enterPictureInPictureMode(parameters()) }.getOrDefault(false)
        if (!entered) player.pictureInPicture(false)
        return entered
    }
    override fun onUserLeaveHint() {
        if (picturePlayer?.shouldPlay() == true && !isInPictureInPictureMode) openPictureInPicture()
        super.onUserLeaveHint()
    }
    override fun onPictureInPictureModeChanged(active: Boolean, configuration: Configuration) {
        super.onPictureInPictureModeChanged(active, configuration)
        if (active || !isFinishing) picturePlayer?.pictureInPicture(active)
    }
    override fun onDestroy() { unregisterReceiver(captions); super.onDestroy() }
}
