package studio.narto.android.offline

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.exoplayer.hls.playlist.*
import okhttp3.Request
import studio.narto.android.model.Episode
import studio.narto.android.model.CachedStream
import studio.narto.android.playback.MediaClient
import studio.narto.android.source.SourceFailure
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@androidx.media3.common.util.UnstableApi
object PublicHls {
    private fun playlist(raw: String): HlsPlaylist {
        val bytes = MediaClient.create().newCall(Request.Builder().url(raw).build()).execute().use { response ->
            if (!response.isSuccessful) throw SourceFailure("Não foi possível preparar o download.")
            response.body!!.byteStream().use { input ->
                val output = ByteArrayOutputStream(); val buffer = ByteArray(8192)
                while (output.size() <= 1024 * 1024) {
                    val count = input.read(buffer, 0, minOf(buffer.size, 1024 * 1024 + 1 - output.size()))
                    if (count < 0) break
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        }
        if (bytes.size > 1024 * 1024) throw SourceFailure("Playlist demasiado grande.")
        return HlsPlaylistParser().parse(Uri.parse(raw), ByteArrayInputStream(bytes))
    }
    private fun validate(media: HlsMediaPlaylist) {
        if (!media.hasEndTag || media.protectionSchemes != null || media.segments.size > 1000 || media.durationUs > 3600000000L ||
            media.segments.any { it.fullSegmentEncryptionKeyUri != null || it.drmInitData != null })
            throw SourceFailure("Este vídeo não permite download público offline.")
    }
    fun prepare(episode: Episode): Episode {
        when (val root = playlist(episode.media)) {
            is HlsMediaPlaylist -> { validate(root); return episode }
            is HlsMultivariantPlaylist -> {
                if (root.sessionKeyDrmInitData.isNotEmpty()) throw SourceFailure("Mídia protegida não permite download.")
                val ordered = root.variants.withIndex().sortedBy { it.value.format.peakBitrate }
                val selected = ordered.lastOrNull { it.value.format.peakBitrate in 1..3000000 && it.value.format.width <= 720 }
                    ?: ordered.firstOrNull() ?: throw SourceFailure("Sem vídeo compatível para baixar.")
                val video = playlist(selected.value.url.toString()) as? HlsMediaPlaylist
                    ?: throw SourceFailure("Playlist de vídeo incompatível.")
                validate(video)
                val keys = mutableListOf(CachedStream(HlsMultivariantPlaylist.GROUP_INDEX_VARIANT, selected.index))
                val audios = root.audios.withIndex().filter { it.value.groupId == selected.value.audioGroupId }
                val audio = audios.firstOrNull { it.value.format.selectionFlags and C.SELECTION_FLAG_DEFAULT != 0 } ?: audios.firstOrNull()
                if (audio != null) {
                    val media = playlist(audio.value.url.toString()) as? HlsMediaPlaylist ?: throw SourceFailure("Playlist de áudio incompatível.")
                    validate(media)
                    if (video.segments.size + media.segments.size > 1000) throw SourceFailure("Demasiados segmentos para baixar.")
                    keys.add(CachedStream(HlsMultivariantPlaylist.GROUP_INDEX_AUDIO, audio.index))
                }
                return episode.copy(cachedStreams = keys)
            }
        }
        throw SourceFailure("Playlist incompatível com downloads.")
    }
}
