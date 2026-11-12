package studio.narto.android.model

import org.json.JSONArray
import org.json.JSONObject

data class Series(val slug: String, val title: String, val synopsis: String = "", val poster: String = "",
    val tags: List<String> = emptyList(), val episodeCount: Int = 0,
    val year: Int? = null, val audio: String = "", val status: String = "", val views: Long? = null,
    val popularity: Double? = null, val discoveredAt: Long = 0) {
    fun json() = JSONObject().put("slug", slug).put("title", title).put("synopsis", synopsis)
        .put("poster", poster).put("tags", JSONArray(tags)).put("episode_count", episodeCount)
        .put("year", year).put("audio", audio).put("status", status).put("views", views).put("popularity", popularity)
    companion object {
        fun parse(v: JSONObject) = Series(v.getString("slug"), v.getString("title"), v.optString("synopsis"),
            v.optString("poster"), strings(v.optJSONArray("tags")), v.optInt("episode_count"),
            if (v.isNull("year")) null else v.optInt("year"), v.optString("audio"), v.optString("status"),
            if (v.isNull("views")) null else v.optLong("views"), if (v.isNull("popularity")) null else v.optDouble("popularity"))
        fun strings(v: JSONArray?) = (0 until (v?.length() ?: 0)).map { v!!.getString(it) }
    }
}
data class CachedStream(val group: Int, val track: Int)
data class Episode(val number: Int, val title: String, val playable: Boolean, val media: String,
    val subtitle: String, val hls: Boolean, val resolvedAt: Long = 0, val cachedStreams: List<CachedStream> = emptyList()) {
    val canAttemptPlayback: Boolean get() = playable || resolvedAt == 0L
    fun json() = JSONObject().put("number", number).put("title", title).put("playable", playable)
        .put("media", media).put("subtitle", subtitle).put("hls", hls).put("resolved_at", resolvedAt)
        .put("cached_streams", JSONArray(cachedStreams.map { JSONObject().put("group", it.group).put("track", it.track) }))
    companion object {
        fun parse(v: JSONObject) = Episode(v.getInt("number"), v.getString("title"), v.getBoolean("playable"),
            v.getString("media"), v.getString("subtitle"), v.getBoolean("hls"), v.optLong("resolved_at"),
            (0 until (v.optJSONArray("cached_streams")?.length() ?: 0)).map { index ->
                v.getJSONArray("cached_streams").getJSONObject(index).let { CachedStream(it.getInt("group"), it.getInt("track")) }
            })
    }
}
data class Detail(val series: Series, val episodes: List<Episode>)
data class Progress(val slug: String, val episode: Int, val position: Double, val duration: Double,
    val completed: Boolean, val observed: Long)
data class Follow(val slug: String, val followed: Boolean, val observed: Long)
