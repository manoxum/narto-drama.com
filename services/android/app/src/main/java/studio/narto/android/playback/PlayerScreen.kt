package studio.narto.android.playback

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.StreamKey
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.datasource.DataSource
import androidx.media3.ui.PlayerView
import androidx.media3.ui.PlayerControlView
import studio.narto.android.model.Detail
import studio.narto.android.model.Episode
import studio.narto.android.model.Progress
import studio.narto.android.screen.Theme
import studio.narto.android.screen.Controls
import studio.narto.android.R
import studio.narto.android.offline.MediaStorage

@androidx.media3.common.util.UnstableApi
class PlayerScreen(private val context: Context, private val detail: Detail, private val episode: Episode, resume: Double,
    private val save: (Progress) -> Unit, close: () -> Unit, private val play: (Int) -> Unit,
    private val renew: () -> Unit, private val autoplay: Boolean = true,
    dataSource: DataSource.Factory = MediaStorage.factory(context, detail.series.slug, episode.number, playback = true),
    private val recovery: RecoveryBudget = RecoveryBudget(), offline: Boolean = true,
    presentation: FullscreenSession = FullscreenSession(context)) {
    val root = Theme.column(context, 12)
    private val handler = Handler(Looper.getMainLooper())
    private var released = false
    private val settings = PlaybackSettings(context) { enabled ->
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled).build()
    }
    private lateinit var fullscreen: Fullscreen
    private lateinit var picture: studio.narto.android.pip.PictureLayout
    private var pictureFullscreen = false
    private var downloads: studio.narto.android.offline.DownloadControls? = null
    private var offlineRecovery: studio.narto.android.offline.OfflineRecovery? = null
    private val caption = Theme.eyebrow(context, "EPISÓDIO ${episode.number} / ${detail.episodes.size} · — MB").apply {
        letterSpacing = .06f; maxLines = 2
    }
    private val status = PlaybackStatus(context, renew)
    private val info = EpisodeInfo(context, detail, episode)
    private val player = ExoPlayer.Builder(context, DecoderPolicy.renderers(context, recovery.softwareFallback))
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource)).build()
    private val ticker = object : Runnable {
        override fun run() { if (!released) { recovery.progress(player.currentPosition); flush(); handler.postDelayed(this, 15000) } }
    }
    init {
        root.setBackgroundColor(Theme.background)
        val header = Theme.row(context)
        header.addView(Controls.icon(context, R.drawable.ic_back, "Voltar à série", action = close))
        header.addView(Theme.column(context).apply {
            setPadding(Theme.dp(context, 12), 0, 0, 0)
            addView(Theme.text(context, detail.series.title, 14f).apply {
                typeface = Theme.weight(Theme.body(context), 600); maxLines = 2
            })
            addView(caption)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(Controls.icon(context, R.drawable.ic_info, "Informações do episódio") {
            info.show(player.duration, player.currentPosition, player.videoFormat?.width ?: 0, player.videoFormat?.height ?: 0)
        })
        root.addView(header); root.addView(Theme.space(context, 12))
        val previous = detail.episodes.lastOrNull { it.number < episode.number && it.canAttemptPlayback }
        val next = detail.episodes.firstOrNull { it.number > episode.number && it.canAttemptPlayback }
        val view = SwipePlayerView(context) { direction ->
            val target = if (direction > 0) next else previous
            if (!released && target != null) play(target.number)
        }.apply {
            this.player = this@PlayerScreen.player; keepScreenOn = true
            setShowSubtitleButton(true); setShowNextButton(false); setShowPreviousButton(false)
            subtitleView?.let(SubtitleAppearance::apply)
            contentDescription = "Leitor do episódio ${episode.number}"
            background = Theme.rounded(android.graphics.Color.BLACK, Theme.dp(context, 8).toFloat())
            clipToOutline = true; elevation = Theme.dp(context, 2).toFloat()
            controllerShowTimeoutMs = 2500
            setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility ->
                if (visibility == android.view.View.VISIBLE && isControllerFullyVisible && player?.isPlaying == true)
                    showController()
            })
            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
            overlayFrameLayout?.addView(status.root, android.widget.FrameLayout.LayoutParams(-1, -1))
        }
        fullscreen = Fullscreen(context, view, presentation, "EPISÓDIO ${episode.number} / ${detail.episodes.size}")
        root.addView(view, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(Theme.space(context, 12))
        if (offline) {
            downloads = studio.narto.android.offline.DownloadControls(context, detail, episode) { bytes ->
                val size = if (bytes > 0) String.format(java.util.Locale.forLanguageTag("pt-PT"), "%.1f MB", bytes / (1024.0 * 1024)) else "— MB"
                caption.text = "EPISÓDIO ${episode.number} / ${detail.episodes.size} · $size"
            }
            offlineRecovery = studio.narto.android.offline.OfflineRecovery(context, detail.series.slug, episode, recover = {
                if (!released) { flush(); renew() }
            })
        }
        val controls = PlaybackControls(context, previous?.let { { play(it.number) } }, next?.let { { play(it.number) } },
            renew, player::setPlaybackSpeed, downloads?.button, settings::show)
        root.addView(controls.root)
        picture = studio.narto.android.pip.PictureLayout(root, view)
        (context as? studio.narto.android.pip.PictureInPictureActivity)?.let { activity ->
            header.addView(Controls.icon(context, R.drawable.ic_pip, "Janela flutuante") { activity.openPictureInPicture() })
        }
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_BUFFERING -> status.loading()
                    Player.STATE_READY, Player.STATE_ENDED -> status.ready()
                }
                if (state == Player.STATE_ENDED) { flush(true); if (settings.autoNext && next != null) play(next.number) }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // Rearm hiding even if playback starts during Media3's controller show animation.
                if (isPlaying && view.findViewById<PlayerControlView>(androidx.media3.ui.R.id.exo_controller).isVisible)
                    view.showController()
                if (!isPlaying) flush()
            }
            override fun onPlayerError(error: PlaybackException) {
                val networkError = error.errorCode in setOf(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
                val decoderError = error.errorCode in setOf(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, PlaybackException.ERROR_CODE_DECODING_FAILED)
                if ((networkError && recovery.request(player.currentPosition)) || (decoderError && recovery.decoderFailure())) {
                    flush(); status.loading(true)
                    handler.postDelayed({ if (!released) renew() }, 1000)
                } else {
                    status.failed()
                }
            }
        })
        val item = MediaItem.Builder().setMediaId("${detail.series.slug}:${episode.number}").setUri(episode.media).setMimeType(if (episode.hls) MimeTypes.APPLICATION_M3U8 else MimeTypes.VIDEO_MP4)
        if (episode.cachedStreams.isNotEmpty()) item.setStreamKeys(episode.cachedStreams.map { StreamKey(it.group, it.track) })
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !settings.subtitles).build()
        if (episode.subtitle.isNotBlank()) item.setSubtitleConfigurations(listOf(MediaItem.SubtitleConfiguration.Builder(Uri.parse(episode.subtitle))
            .setMimeType(if (episode.subtitle.substringBefore("?").endsWith(".srt", true)) MimeTypes.APPLICATION_SUBRIP else MimeTypes.TEXT_VTT)
            .setLabel("Legendas").setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()))
        player.setMediaItem(item.build(), (resume * 1000).toLong()); player.prepare(); player.playWhenReady = autoplay
        handler.postDelayed(ticker, 15000)
    }
    fun flush(completed: Boolean = false) {
        if (released) return
        val duration = player.duration / 1000.0
        if (duration <= 0 || duration > 86400) return
        val position = (player.currentPosition / 1000.0).coerceIn(0.0, duration)
        if (position < 0.5) return
        if (completed || position / duration >= .95) studio.narto.android.offline.OfflineRetention.watched(context, detail.series.slug, episode.number)
        save(Progress(detail.series.slug, episode.number, position, duration, completed, System.currentTimeMillis()))
    }
    val pictureAspectRatio: android.util.Rational get() {
        val size = player.videoSize
        return if (size.width > 0 && size.height > 0 && size.width.toFloat() / size.height in .42f..2.39f)
            android.util.Rational(size.width, size.height) else android.util.Rational(16, 9)
    }
    val captionsEnabled get() = settings.subtitles
    fun toggleCaptions() { settings.subtitles = !settings.subtitles }
    fun pictureInPicture(active: Boolean) {
        if (active) {
            if (!pictureFullscreen) pictureFullscreen = fullscreen.active
            fullscreen.exit(); picture.show()
        } else {
            picture.restore()
            if (pictureFullscreen) { pictureFullscreen = false; fullscreen.enter() }
        }
    }
    fun resumeFullscreen() {
        if ((context as? android.app.Activity)?.isInPictureInPictureMode == true) pictureInPicture(true)
        else fullscreen.resume()
    }
    fun shouldPlay() = !released && player.playWhenReady
    fun pause() { if (!released) { flush(); player.pause() } }
    fun release(preserveFullscreen: Boolean = false) {
        if (released) return
        flush(); released = true
        picture.restore(); downloads?.release(); offlineRecovery?.release(); settings.close(); info.close()
        fullscreen.release(preserveFullscreen); handler.removeCallbacksAndMessages(null); player.release()
        MediaStorage.deactivate(detail.series.slug, episode.number)
        studio.narto.android.offline.Downloads.cleanup(context)
    }
}
