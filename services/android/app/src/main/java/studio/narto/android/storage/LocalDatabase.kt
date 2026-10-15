package studio.narto.android.storage

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID
import org.json.JSONObject
import studio.narto.android.model.Series
import studio.narto.android.source.SourceMetadata

class LocalDatabase(context: Context, name: String = "narto.db") : SQLiteOpenHelper(context, name, null, 2) {
    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true); db.enableWriteAheadLogging() }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE catalog(id INTEGER PRIMARY KEY, sid TEXT UNIQUE NOT NULL, uid TEXT UNIQUE NOT NULL, slug TEXT UNIQUE NOT NULL, data TEXT NOT NULL, updated INTEGER NOT NULL, discovered INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE episodes(id INTEGER PRIMARY KEY, sid TEXT UNIQUE NOT NULL, uid TEXT UNIQUE NOT NULL, series_id INTEGER NOT NULL REFERENCES catalog(id), number INTEGER NOT NULL, data TEXT NOT NULL, expires INTEGER NOT NULL, UNIQUE(series_id,number))")
        db.execSQL("CREATE TABLE progress(id INTEGER PRIMARY KEY, sid TEXT UNIQUE NOT NULL, uid TEXT UNIQUE NOT NULL, episode_id INTEGER UNIQUE NOT NULL REFERENCES episodes(id), position REAL NOT NULL, duration REAL NOT NULL, completed INTEGER NOT NULL, observed INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE follows(id INTEGER PRIMARY KEY, sid TEXT UNIQUE NOT NULL, uid TEXT UNIQUE NOT NULL, series_id INTEGER UNIQUE NOT NULL REFERENCES catalog(id), followed INTEGER NOT NULL, observed INTEGER NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) { db.execSQL("ALTER TABLE catalog ADD COLUMN discovered INTEGER NOT NULL DEFAULT 0"); db.execSQL("UPDATE catalog SET discovered=updated") }
    }
    fun id(slug: String): Long = readableDatabase.rawQuery("SELECT id FROM catalog WHERE slug=?", arrayOf(slug)).use {
        require(it.moveToFirst()); it.getLong(0)
    }
    fun series(slug: String): Series? = readableDatabase.rawQuery("SELECT data,discovered FROM catalog WHERE slug=?", arrayOf(slug)).use {
        if (it.moveToFirst()) SourceMetadata.title(Series.parse(JSONObject(it.getString(0))).copy(discoveredAt = it.getLong(1))) else null
    }
    fun catalog(): List<Series> = readableDatabase.rawQuery("SELECT data,discovered FROM catalog ORDER BY discovered DESC, id", null).use {
        buildList { while (it.moveToNext()) add(SourceMetadata.title(Series.parse(JSONObject(it.getString(0))).copy(discoveredAt = it.getLong(1)))) }
    }
    fun save(items: List<Series>, authoritative: Boolean = true) {
        val db = writableDatabase; db.beginTransaction()
        try {
            items.forEach { v ->
                db.execSQL("INSERT OR IGNORE INTO catalog(sid,uid,slug,data,updated,discovered) VALUES(?,?,?,?,?,?)",
                    arrayOf<Any>("series:${v.slug}", UUID.randomUUID().toString(), v.slug, v.json().toString(), System.currentTimeMillis(), System.currentTimeMillis()))
                if (authoritative) {
                    val old = series(v.slug)
                    val merged = v.copy(synopsis = v.synopsis.ifBlank { old?.synopsis.orEmpty() },
                        year = v.year ?: old?.year, audio = v.audio.ifBlank { old?.audio.orEmpty() }, status = v.status.ifBlank { old?.status.orEmpty() },
                        views = v.views ?: old?.views, popularity = v.popularity ?: old?.popularity,
                        tags = v.tags.ifEmpty { old?.tags.orEmpty() }, poster = v.poster.ifBlank { old?.poster.orEmpty() }, episodeCount = maxOf(v.episodeCount, old?.episodeCount ?: 0))
                    db.execSQL("UPDATE catalog SET data=?,updated=? WHERE slug=?", arrayOf<Any>(merged.json().toString(), System.currentTimeMillis(), v.slug))
                }
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
}
