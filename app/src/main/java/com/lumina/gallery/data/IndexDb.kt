package com.lumina.gallery.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.nio.ByteBuffer
import java.nio.ByteOrder

class IndexDb(context: Context) : SQLiteOpenHelper(context, "lumina_index.db", null, 2) {

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE media_index(
                media_id INTEGER PRIMARY KEY,
                modified INTEGER NOT NULL,
                face_count INTEGER NOT NULL DEFAULT 0,
                lat REAL, lon REAL)"""
        )
        db.execSQL("CREATE TABLE labels(media_id INTEGER NOT NULL, label TEXT NOT NULL, conf REAL NOT NULL)")
        db.execSQL("CREATE INDEX idx_labels_media ON labels(media_id)")
        db.execSQL("CREATE INDEX idx_labels_label ON labels(label)")
        db.execSQL(
            """CREATE TABLE faces(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                media_id INTEGER NOT NULL,
                l REAL, t REAL, r REAL, b REAL,
                quality REAL NOT NULL DEFAULT 0,
                emb BLOB NOT NULL,
                person_id INTEGER NOT NULL DEFAULT 0)"""
        )
        db.execSQL("CREATE INDEX idx_faces_media ON faces(media_id)")
        db.execSQL("CREATE INDEX idx_faces_person ON faces(person_id)")
        db.execSQL(
            """CREATE TABLE persons(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT,
                centroid BLOB NOT NULL,
                count INTEGER NOT NULL DEFAULT 0,
                cover_face INTEGER NOT NULL DEFAULT 0,
                cover_quality REAL NOT NULL DEFAULT 0,
                hidden INTEGER NOT NULL DEFAULT 0)"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        listOf("media_index", "labels", "faces", "persons").forEach { db.execSQL("DROP TABLE IF EXISTS $it") }
        onCreate(db)
    }

    // ---------------------------------------------------------------- media index

    fun indexedModifiedMap(): HashMap<Long, Long> {
        val map = HashMap<Long, Long>()
        readableDatabase.rawQuery("SELECT media_id, modified FROM media_index", null).use { c ->
            while (c.moveToNext()) map[c.getLong(0)] = c.getLong(1)
        }
        return map
    }

    fun removeMedia(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.chunked(500).forEach { chunk ->
                val inList = chunk.joinToString(",")
                db.execSQL("DELETE FROM media_index WHERE media_id IN ($inList)")
                db.execSQL("DELETE FROM labels WHERE media_id IN ($inList)")
                db.execSQL("DELETE FROM faces WHERE media_id IN ($inList)")
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    class FaceRow(val box: FaceBox, val quality: Float, val emb: FloatArray, val personId: Long)

    fun saveResult(
        mediaId: Long,
        modified: Long,
        labels: List<Pair<String, Float>>,
        faces: List<FaceRow>,
        lat: Double?,
        lon: Double?,
    ): List<Long> {
        val db = writableDatabase
        val faceIds = ArrayList<Long>()
        db.beginTransaction()
        try {
            db.delete("labels", "media_id=?", arrayOf(mediaId.toString()))
            db.delete("faces", "media_id=?", arrayOf(mediaId.toString()))
            db.insertWithOnConflict("media_index", null, ContentValues().apply {
                put("media_id", mediaId)
                put("modified", modified)
                put("face_count", faces.size)
                if (lat != null && lon != null) {
                    put("lat", lat); put("lon", lon)
                }
            }, SQLiteDatabase.CONFLICT_REPLACE)
            for ((label, conf) in labels) {
                db.insert("labels", null, ContentValues().apply {
                    put("media_id", mediaId); put("label", label); put("conf", conf)
                })
            }
            for (f in faces) {
                faceIds += db.insert("faces", null, ContentValues().apply {
                    put("media_id", mediaId)
                    put("l", f.box.left); put("t", f.box.top); put("r", f.box.right); put("b", f.box.bottom)
                    put("quality", f.quality)
                    put("emb", f.emb.toBlob())
                    put("person_id", f.personId)
                })
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return faceIds
    }

    // ---------------------------------------------------------------- persons

    class PersonRow(
        val id: Long, var name: String?, var centroid: FloatArray, var count: Int,
        var coverFace: Long, var coverQuality: Float, var hidden: Boolean,
    )

    fun loadPersons(): MutableList<PersonRow> {
        val out = ArrayList<PersonRow>()
        readableDatabase.rawQuery(
            "SELECT id, name, centroid, count, cover_face, cover_quality, hidden FROM persons", null
        ).use { c ->
            while (c.moveToNext()) out += PersonRow(
                c.getLong(0), c.getString(1), c.getBlob(2).toFloats(), c.getInt(3),
                c.getLong(4), c.getFloat(5), c.getInt(6) == 1
            )
        }
        return out
    }

    fun insertPerson(centroid: FloatArray): Long = writableDatabase.insert("persons", null, ContentValues().apply {
        put("centroid", centroid.toBlob()); put("count", 0)
    })

    fun updatePerson(p: PersonRow) {
        writableDatabase.update("persons", ContentValues().apply {
            put("name", p.name)
            put("centroid", p.centroid.toBlob())
            put("count", p.count)
            put("cover_face", p.coverFace)
            put("cover_quality", p.coverQuality)
            put("hidden", if (p.hidden) 1 else 0)
        }, "id=?", arrayOf(p.id.toString()))
    }

    fun renamePerson(id: Long, name: String?) {
        writableDatabase.update("persons", ContentValues().apply { put("name", name) }, "id=?", arrayOf(id.toString()))
    }

    fun setPersonHidden(id: Long, hidden: Boolean) {
        writableDatabase.update("persons", ContentValues().apply { put("hidden", if (hidden) 1 else 0) }, "id=?", arrayOf(id.toString()))
    }

    /** Moves every face of [from] into [into] and deletes [from]. */
    fun mergePersons(into: Long, from: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("UPDATE faces SET person_id=? WHERE person_id=?", arrayOf(into, from))
            db.delete("persons", "id=?", arrayOf(from.toString()))
            db.execSQL("UPDATE persons SET count=(SELECT COUNT(*) FROM faces WHERE person_id=?) WHERE id=?", arrayOf(into, into))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun setFacePerson(faceId: Long, personId: Long) {
        writableDatabase.execSQL("UPDATE faces SET person_id=? WHERE id=?", arrayOf(personId, faceId))
    }

    fun clearAll() {
        val db = writableDatabase
        listOf("media_index", "labels", "faces", "persons").forEach { db.delete(it, null, null) }
    }

    // ---------------------------------------------------------------- snapshot for UI

    class Snapshot(
        val indexedCount: Int,
        val labelsByMedia: Map<Long, List<String>>,
        val labelGroups: List<LabelGroup>,
        val persons: List<Person>,
        val mediaByPerson: Map<Long, List<Long>>,
        val personsByMedia: Map<Long, List<Long>>,
        val faceCountByMedia: Map<Long, Int>,
        val locations: Map<Long, Pair<Double, Double>>,
    )

    fun snapshot(): Snapshot {
        val db = readableDatabase
        var indexed = 0
        val faceCount = HashMap<Long, Int>()
        val locations = HashMap<Long, Pair<Double, Double>>()
        db.rawQuery("SELECT media_id, face_count, lat, lon FROM media_index", null).use { c ->
            while (c.moveToNext()) {
                indexed++
                val fc = c.getInt(1)
                if (fc > 0) faceCount[c.getLong(0)] = fc
                if (!c.isNull(2) && !c.isNull(3)) locations[c.getLong(0)] = c.getDouble(2) to c.getDouble(3)
            }
        }
        val labelsByMedia = HashMap<Long, MutableList<String>>()
        val labelCount = HashMap<String, Int>()
        val labelCover = HashMap<String, Pair<Long, Float>>()
        db.rawQuery("SELECT media_id, label, conf FROM labels", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val label = c.getString(1)
                val conf = c.getFloat(2)
                labelsByMedia.getOrPut(id) { ArrayList(4) }.add(label)
                labelCount[label] = (labelCount[label] ?: 0) + 1
                val cur = labelCover[label]
                if (cur == null || conf > cur.second) labelCover[label] = id to conf
            }
        }
        val groups = labelCount.entries
            .filter { it.value >= 2 }
            .sortedByDescending { it.value }
            .map { LabelGroup(it.key, it.value, labelCover[it.key]!!.first) }

        val faceBoxes = HashMap<Long, Pair<Long, FaceBox>>()
        val mediaByPerson = HashMap<Long, MutableList<Long>>()
        val personsByMedia = HashMap<Long, MutableList<Long>>()
        db.rawQuery("SELECT id, media_id, l, t, r, b, person_id FROM faces WHERE person_id > 0", null).use { c ->
            while (c.moveToNext()) {
                val faceId = c.getLong(0)
                val mediaId = c.getLong(1)
                val pid = c.getLong(6)
                faceBoxes[faceId] = mediaId to FaceBox(c.getFloat(2), c.getFloat(3), c.getFloat(4), c.getFloat(5))
                val list = mediaByPerson.getOrPut(pid) { ArrayList() }
                if (list.lastOrNull() != mediaId) list.add(mediaId)
                personsByMedia.getOrPut(mediaId) { ArrayList(2) }.add(pid)
            }
        }
        val persons = ArrayList<Person>()
        db.rawQuery("SELECT id, name, cover_face, hidden FROM persons", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val media = mediaByPerson[id] ?: continue
                val cover = faceBoxes[c.getLong(2)]
                    ?: faceBoxes.entries.firstOrNull { it.value.first == media.first() }?.value
                    ?: continue
                persons += Person(
                    id = id,
                    name = c.getString(1),
                    faceCount = media.distinct().size,
                    coverMediaId = cover.first,
                    coverBox = cover.second,
                    hidden = c.getInt(3) == 1,
                )
            }
        }
        persons.sortWith(compareByDescending<Person> { it.name != null }.thenByDescending { it.faceCount })
        return Snapshot(
            indexedCount = indexed,
            labelsByMedia = labelsByMedia,
            labelGroups = groups,
            persons = persons,
            mediaByPerson = mediaByPerson.mapValues { it.value.distinct() },
            personsByMedia = personsByMedia,
            faceCountByMedia = faceCount,
            locations = locations,
        )
    }

    fun facesForMedia(mediaId: Long): List<Pair<Long, FaceBox>> {
        val out = ArrayList<Pair<Long, FaceBox>>()
        readableDatabase.rawQuery("SELECT person_id, l, t, r, b FROM faces WHERE media_id=?", arrayOf(mediaId.toString())).use { c ->
            while (c.moveToNext()) out += c.getLong(0) to FaceBox(c.getFloat(1), c.getFloat(2), c.getFloat(3), c.getFloat(4))
        }
        return out
    }

    /** All face embeddings (id, personId, embedding) - used by the re-clustering pass. */
    fun allFaces(): List<Triple<Long, Long, FloatArray>> {
        val out = ArrayList<Triple<Long, Long, FloatArray>>()
        readableDatabase.rawQuery("SELECT id, person_id, emb FROM faces", null).use { c ->
            while (c.moveToNext()) out += Triple(c.getLong(0), c.getLong(1), c.getBlob(2).toFloats())
        }
        return out
    }

    fun deletePerson(id: Long) {
        writableDatabase.delete("persons", "id=?", arrayOf(id.toString()))
    }
}

fun FloatArray.toBlob(): ByteArray {
    val bb = ByteBuffer.allocate(size * 4).order(ByteOrder.LITTLE_ENDIAN)
    for (f in this) bb.putFloat(f)
    return bb.array()
}

fun ByteArray.toFloats(): FloatArray {
    val bb = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)
    return FloatArray(size / 4) { bb.getFloat() }
}
