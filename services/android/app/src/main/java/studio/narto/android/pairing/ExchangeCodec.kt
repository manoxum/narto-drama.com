package studio.narto.android.pairing

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import studio.narto.android.model.Follow
import studio.narto.android.model.Progress
import studio.narto.android.model.Series
import studio.narto.android.storage.LocalDatabase
import studio.narto.android.storage.HistoryStore

object ExchangeCodec {
    fun snapshot(local: LocalDatabase, progress: List<Progress>, follows: List<Follow>): JSONObject {
        val titles = local.catalog().associateBy { it.slug }
        fun title(slug: String) = JSONObject().put("slug", slug).put("title", titles[slug]?.title ?: slug)
        val p = progress.map { title(it.slug).put("episode", it.episode).put("position", it.position)
            .put("duration", it.duration).put("completed", it.completed).put("observed_at", Instant.ofEpochMilli(it.observed).toString()) }
        val f = follows.map { title(it.slug).put("followed", it.followed).put("observed_at", Instant.ofEpochMilli(it.observed).toString()) }
        return JSONObject().put("progress", JSONArray(p)).put("follows", JSONArray(f))
    }
    fun merge(body: JSONObject, local: LocalDatabase, history: HistoryStore) {
        val progress = body.getJSONArray("progress"); val follows = body.getJSONArray("follows")
        require(progress.length() <= 5000 && follows.length() <= 5000)
        val db = local.writableDatabase; db.beginTransaction()
        try {
            fun ensure(v: JSONObject): String {
                val slug = v.getString("slug")
                require(slug.matches(Regex("[a-z0-9][a-z0-9-]{0,199}")))
                local.save(listOf(Series(slug, v.getString("title"))), false)
                return slug
            }
            for (i in 0 until progress.length()) {
                val v = progress.getJSONObject(i); val slug = ensure(v)
                val number = v.getInt("episode"); require(number in 1..10000)
                history.record(Progress(slug, number, v.getDouble("position"), v.getDouble("duration"),
                    v.getBoolean("completed"), Instant.parse(v.getString("observed_at")).toEpochMilli()))
            }
            for (i in 0 until follows.length()) {
                val v = follows.getJSONObject(i)
                history.follow(Follow(ensure(v), v.getBoolean("followed"), Instant.parse(v.getString("observed_at")).toEpochMilli()))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
}
