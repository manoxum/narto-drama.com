package studio.narto.android.playback

import android.content.Context
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

@androidx.media3.common.util.UnstableApi
object DecoderPolicy {
    fun renderers(context: Context, software: Boolean): DefaultRenderersFactory {
        val factory = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        if (software) factory.setMediaCodecSelector { mime, secure, tunneling ->
            val decoders = MediaCodecSelector.DEFAULT.getDecoderInfos(mime, secure, tunneling)
            if (secure) decoders else decoders.sortedBy { if (it.softwareOnly) 0 else 1 }
        }
        return factory
    }
}
