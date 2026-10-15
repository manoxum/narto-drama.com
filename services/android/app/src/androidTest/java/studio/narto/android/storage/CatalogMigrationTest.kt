package studio.narto.android.storage

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class CatalogMigrationTest {
    @Test fun versionOneUpgradesWithoutReplacingIdentityProgressOrFollows() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        val uid = UUID.randomUUID().toString()
        try {
            SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile?.mkdirs() }, null).use { db ->
                db.execSQL("CREATE TABLE catalog(id INTEGER PRIMARY KEY,sid TEXT UNIQUE NOT NULL,uid TEXT UNIQUE NOT NULL,slug TEXT UNIQUE NOT NULL,data TEXT NOT NULL,updated INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE episodes(id INTEGER PRIMARY KEY,sid TEXT UNIQUE NOT NULL,uid TEXT UNIQUE NOT NULL,series_id INTEGER NOT NULL REFERENCES catalog(id),number INTEGER NOT NULL,data TEXT NOT NULL,expires INTEGER NOT NULL,UNIQUE(series_id,number))")
                db.execSQL("CREATE TABLE progress(id INTEGER PRIMARY KEY,sid TEXT UNIQUE NOT NULL,uid TEXT UNIQUE NOT NULL,episode_id INTEGER UNIQUE NOT NULL REFERENCES episodes(id),position REAL NOT NULL,duration REAL NOT NULL,completed INTEGER NOT NULL,observed INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE follows(id INTEGER PRIMARY KEY,sid TEXT UNIQUE NOT NULL,uid TEXT UNIQUE NOT NULL,series_id INTEGER UNIQUE NOT NULL REFERENCES catalog(id),followed INTEGER NOT NULL,observed INTEGER NOT NULL)")
                db.execSQL("INSERT INTO catalog VALUES(9,'series:story',?,'story','{\"slug\":\"story\",\"title\":\"(Dubbing) Story (2025)\"}',12345)", arrayOf(uid))
                db.execSQL("INSERT INTO episodes VALUES(13,'episode:story:1',?,9,1,'{}',0)", arrayOf(UUID.randomUUID().toString()))
                db.execSQL("INSERT INTO progress VALUES(17,'progress:story:1',?,13,30,100,0,12345)", arrayOf(UUID.randomUUID().toString()))
                db.execSQL("INSERT INTO follows VALUES(19,'follow:story',?,9,1,12345)", arrayOf(UUID.randomUUID().toString()))
                db.version = 1
            }
            LocalDatabase(context, name).use { local ->
                val series = local.catalog().single()
                assertEquals(2025, series.year); assertEquals("dubbed", series.audio); assertEquals(12345L, series.discoveredAt)
                assertEquals(9L, local.id("story"))
                local.save(listOf(series.copy(year = null, audio = "", tags = listOf("Romance"))))
                assertEquals(2025, local.series("story")!!.year); assertEquals("dubbed", local.series("story")!!.audio)
                assertEquals(12345L, local.series("story")!!.discoveredAt)
                local.readableDatabase.rawQuery("SELECT uid FROM catalog WHERE id=9", null).use { assertTrue(it.moveToFirst()); assertEquals(uid, it.getString(0)) }
                local.readableDatabase.rawQuery("SELECT id,position FROM progress", null).use { assertTrue(it.moveToFirst()); assertEquals(17L,it.getLong(0)); assertEquals(30.0,it.getDouble(1),.001) }
                local.readableDatabase.rawQuery("SELECT id,followed FROM follows", null).use { assertTrue(it.moveToFirst()); assertEquals(19L,it.getLong(0)); assertEquals(1,it.getInt(1)) }
            }
        } finally { context.deleteDatabase(name) }
    }
}
