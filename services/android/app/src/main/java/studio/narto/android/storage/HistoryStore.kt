package studio.narto.android.storage

import java.util.UUID
import studio.narto.android.model.Episode
import studio.narto.android.model.Follow
import studio.narto.android.model.Progress

class HistoryStore(private val local: LocalDatabase, private val episodes: EpisodeStore) {
    fun progress(): List<Progress> = local.readableDatabase.rawQuery("SELECT c.slug,e.number,p.position,p.duration,p.completed,p.observed FROM progress p JOIN episodes e ON e.id=p.episode_id JOIN catalog c ON c.id=e.series_id ORDER BY p.observed DESC", null).use {
        buildList { while (it.moveToNext()) add(Progress(it.getString(0), it.getInt(1), it.getDouble(2), it.getDouble(3), it.getInt(4) != 0, it.getLong(5))) }
    }
    fun follows(): List<Follow> = local.readableDatabase.rawQuery("SELECT c.slug,f.followed,f.observed FROM follows f JOIN catalog c ON c.id=f.series_id", null).use {
        buildList { while (it.moveToNext()) add(Follow(it.getString(0), it.getInt(1) != 0, it.getLong(2))) }
    }
    fun record(v: Progress) {
        require(v.position.isFinite() && v.duration.isFinite() && v.duration > 0 && v.duration <= 86400 && v.position in 0.0..v.duration)
        val id = episodes.ensure(v.slug, Episode(v.episode, "Episódio ${v.episode}", false, "", "", false))
        val db = local.writableDatabase
        db.execSQL("INSERT OR IGNORE INTO progress(sid,uid,episode_id,position,duration,completed,observed) VALUES(?,?,?,?,?,?,?)",
            arrayOf<Any>("progress:$id", UUID.randomUUID().toString(), id, v.position, v.duration, if (v.completed) 1 else 0, v.observed))
        db.execSQL("UPDATE progress SET position=?,duration=?,completed=?,observed=? WHERE episode_id=? AND observed<=?",
            arrayOf<Any>(v.position, v.duration, if (v.completed || v.position / v.duration >= .95) 1 else 0, v.observed, id, v.observed))
    }
    fun follow(v: Follow) {
        val id = local.id(v.slug); val db = local.writableDatabase
        db.execSQL("INSERT OR IGNORE INTO follows(sid,uid,series_id,followed,observed) VALUES(?,?,?,?,?)",
            arrayOf<Any>("follow:$id", UUID.randomUUID().toString(), id, if (v.followed) 1 else 0, v.observed))
        db.execSQL("UPDATE follows SET followed=?,observed=? WHERE series_id=? AND observed<=?",
            arrayOf<Any>(if (v.followed) 1 else 0, v.observed, id, v.observed))
    }
    fun resume(slug: String, episode: Int) = progress().firstOrNull { it.slug == slug && it.episode == episode && !it.completed }?.position ?: 0.0
}
