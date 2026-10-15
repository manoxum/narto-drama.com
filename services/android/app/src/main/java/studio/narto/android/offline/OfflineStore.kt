package studio.narto.android.offline

import android.content.Context
import org.json.JSONObject
import studio.narto.android.model.Episode

data class Download(val slug: String, val episode: Episode, val pinned: Boolean, val state: String,
    val bytes: Long, val updated: Long, val watchedAt: Long = 0, val completedAt: Long = 0)
class OfflineStore(context: Context, name: String = "offline-downloads") {
    private val preferences = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)
    fun key(slug: String, number: Int) = "$slug:$number"
    fun protected(cacheKey: String) = preferences.getString(cacheKey.substringBefore('|'), null)?.let {
        runCatching { JSONObject(it).let { v -> v.optBoolean("pinned") || v.optString("state") == "downloading" } }.getOrDefault(false)
    } ?: false
    fun expired(cacheKey: String) = synchronized(guard) {
        val key = cacheKey.substringBefore('|')
        preferences.getString(key, null)?.let { raw ->
            val data = JSONObject(raw)
            if (!data.optBoolean("pinned")) preferences.edit().putString(key, data.put("state", "expired").put("bytes", 0).toString()).commit()
        }
    }
    private fun decode(raw: String): Download? = runCatching {
        val v = JSONObject(raw)
        Download(v.getString("slug"), Episode.parse(v.getJSONObject("episode")), v.getBoolean("pinned"),
            v.getString("state"), v.optLong("bytes"), v.getLong("updated"), v.optLong("watched_at"), v.optLong("completed_at"))
    }.getOrNull()
    fun entries(): List<Download> = preferences.all.values.filterIsInstance<String>().mapNotNull(::decode)
    fun find(slug: String, number: Int) = preferences.getString(key(slug, number), null)?.let(::decode)
    fun ready(slug: String, number: Int) = find(slug, number)?.takeIf {
        it.state == "ready" && !DownloadPolicy.expired(it.pinned, it.watchedAt, System.currentTimeMillis())
    }?.episode
    fun watched(slug: String, number: Int, now: Long): Boolean = synchronized(guard) {
        val key = key(slug, number)
        val raw = preferences.getString(key, null) ?: return@synchronized false
        val value = JSONObject(raw)
        if (value.optBoolean("pinned") || value.optLong("watched_at") > 0) return@synchronized false
        preferences.edit().putString(key, value.put("watched_at", now).toString()).commit()
    }
    fun observe(changed: () -> Unit): () -> Unit {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> changed() }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    fun save(slug: String, episode: Episode, pinned: Boolean, state: String, bytes: Long = 0, existingOnly: Boolean = false) = synchronized(guard) {
        val old = find(slug, episode.number)
        if (existingOnly && old == null) return@synchronized
        val completedAt = when {
            state == "queued" && old?.state !in listOf("queued", "downloading") -> 0
            (old?.completedAt ?: 0) > 0 -> old!!.completedAt
            state == "ready" && old?.state != "ready" -> System.currentTimeMillis()
            else -> 0
        }
        val value = JSONObject().put("slug", slug).put("episode", episode.json()).put("pinned", pinned || old?.pinned == true)
            .put("state", state).put("bytes", bytes).put("updated", System.currentTimeMillis()).put("watched_at", old?.watchedAt ?: 0)
            .put("completed_at", completedAt)
        preferences.edit().putString(key(slug, episode.number), value.toString()).commit()
    }
    fun remove(slug: String, number: Int) = synchronized(guard) { preferences.edit().remove(key(slug, number)).commit() }
    companion object { private val guard = Any() }
}
