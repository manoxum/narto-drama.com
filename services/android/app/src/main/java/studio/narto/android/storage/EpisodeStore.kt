package studio.narto.android.storage

import org.json.JSONObject
import java.util.UUID
import studio.narto.android.model.Detail
import studio.narto.android.model.Episode

class EpisodeStore(private val local: LocalDatabase) {
    fun save(detail: Detail) {
        val db = local.writableDatabase; db.beginTransaction()
        try {
            local.save(listOf(detail.series))
            detail.episodes.forEach { ensure(detail.series.slug, it, System.currentTimeMillis() + 20 * 60 * 1000, true) }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun ensure(slug: String, episode: Episode, expires: Long = 0, replace: Boolean = false): Long {
        val db = local.writableDatabase; val series = local.id(slug)
        db.execSQL("INSERT OR IGNORE INTO episodes(sid,uid,series_id,number,data,expires) VALUES(?,?,?,?,?,?)",
            arrayOf<Any>("episode:$slug:${episode.number}", UUID.randomUUID().toString(), series, episode.number, episode.json().toString(), expires))
        if (replace) db.execSQL("UPDATE episodes SET data=?,expires=? WHERE series_id=? AND number=?",
            arrayOf<Any>(episode.json().toString(), expires, series, episode.number))
        return db.rawQuery("SELECT id FROM episodes WHERE series_id=? AND number=?", arrayOf(series.toString(), episode.number.toString())).use {
            require(it.moveToFirst()); it.getLong(0)
        }
    }
    fun freshEpisode(slug: String, number: Int): Episode? = local.readableDatabase.rawQuery(
        "SELECT e.data,e.expires FROM episodes e JOIN catalog c ON c.id=e.series_id WHERE c.slug=? AND e.number=?",
        arrayOf(slug, number.toString())).use {
        if (!it.moveToFirst() || it.getLong(1) <= System.currentTimeMillis()) null
        else Episode.parse(JSONObject(it.getString(0))).takeIf { ep -> ep.resolvedAt > System.currentTimeMillis() - 20 * 60 * 1000 }
    }
    fun detail(slug: String, fresh: Boolean = false): Detail? {
        val series = local.series(slug) ?: return null
        val episodes = local.readableDatabase.rawQuery("SELECT e.data,e.expires FROM episodes e JOIN catalog c ON c.id=e.series_id WHERE c.slug=? ORDER BY e.number", arrayOf(slug)).use {
            buildList {
                while (it.moveToNext()) {
                    if (fresh && it.getLong(1) < System.currentTimeMillis()) return null
                    add(Episode.parse(JSONObject(it.getString(0))))
                }
            }
        }
        return if (episodes.isEmpty()) null else Detail(series, episodes)
    }
}
