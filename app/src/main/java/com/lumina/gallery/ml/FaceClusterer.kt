package com.lumina.gallery.ml

import android.content.ContentValues
import com.lumina.gallery.data.IndexDb
import com.lumina.gallery.data.toBlob
import com.lumina.gallery.data.toFloats

/**
 * Incremental face clustering on L2-normalised embeddings.
 * Each person keeps a running-mean centroid; a face joins the most similar person
 * when cosine similarity >= threshold, otherwise it seeds a new person.
 */
class FaceClusterer(private val db: IndexDb, private val threshold: Float) {

    private val persons = db.loadPersons()
    private val dirty = HashSet<Long>()

    /** Returns the person id for this embedding (creating a new person when needed). */
    fun assign(emb: FloatArray): Long {
        var best: IndexDb.PersonRow? = null
        var bestSim = -1f
        for (p in persons) {
            val s = FaceEmbedder.dot(p.centroid, emb)
            if (s > bestSim) {
                bestSim = s; best = p
            }
        }
        val target = if (best != null && bestSim >= threshold) best else {
            val id = db.insertPerson(emb.copyOf())
            IndexDb.PersonRow(id, null, emb.copyOf(), 0, 0, 0f, false).also { persons += it }
        }
        // running mean, re-normalised
        val n = target.count.toFloat()
        val c = target.centroid
        for (i in c.indices) c[i] = (c[i] * n + emb[i]) / (n + 1f)
        FaceEmbedder.normalize(c)
        target.count += 1
        dirty += target.id
        return target.id
    }

    fun offerCover(personId: Long, faceId: Long, quality: Float) {
        val p = persons.firstOrNull { it.id == personId } ?: return
        if (p.coverFace == 0L || quality > p.coverQuality) {
            p.coverFace = faceId
            p.coverQuality = quality
            dirty += personId
        }
    }

    fun flush() {
        for (p in persons) if (p.id in dirty) db.updatePerson(p)
        dirty.clear()
    }

    companion object {
        /** Full regroup of every stored embedding. Names of existing people are preserved where possible. */
        fun reclusterAll(db: IndexDb, threshold: Float) {
            val sql = db.writableDatabase
            class Face(val id: Long, val oldPerson: Long, val emb: FloatArray, val quality: Float)

            val faces = ArrayList<Face>()
            sql.rawQuery("SELECT id, person_id, emb, quality FROM faces ORDER BY quality DESC", null).use { c ->
                while (c.moveToNext()) {
                    val emb = c.getBlob(2).toFloats()
                    if (emb.isNotEmpty()) faces += Face(c.getLong(0), c.getLong(1), emb, c.getFloat(3))
                }
            }
            val old = db.loadPersons().associateBy { it.id }

            class Cluster(val centroid: FloatArray, var n: Int, val members: ArrayList<Face> = ArrayList())

            val clusters = ArrayList<Cluster>()
            fun nearest(e: FloatArray): Pair<Int, Float> {
                var bi = -1
                var bs = -1f
                for (i in clusters.indices) {
                    val s = FaceEmbedder.dot(clusters[i].centroid, e)
                    if (s > bs) {
                        bs = s; bi = i
                    }
                }
                return bi to bs
            }
            // pass 1: greedy (high quality faces first => cleaner seeds)
            for (f in faces) {
                val (i, s) = nearest(f.emb)
                if (i >= 0 && s >= threshold) {
                    val cl = clusters[i]
                    for (k in cl.centroid.indices) cl.centroid[k] = (cl.centroid[k] * cl.n + f.emb[k]) / (cl.n + 1)
                    FaceEmbedder.normalize(cl.centroid)
                    cl.n++
                } else clusters += Cluster(f.emb.copyOf(), 1)
            }
            // merge very similar clusters
            // single sweep, larger clusters absorb similar smaller ones
            clusters.sortByDescending { it.n }
            val removed = BooleanArray(clusters.size)
            for (a in clusters.indices) {
                if (removed[a]) continue
                val ca = clusters[a]
                for (b in a + 1 until clusters.size) {
                    if (removed[b]) continue
                    val cb = clusters[b]
                    if (FaceEmbedder.dot(ca.centroid, cb.centroid) >= threshold + 0.06f) {
                        for (k in ca.centroid.indices) ca.centroid[k] = (ca.centroid[k] * ca.n + cb.centroid[k] * cb.n) / (ca.n + cb.n)
                        FaceEmbedder.normalize(ca.centroid)
                        ca.n += cb.n
                        removed[b] = true
                    }
                }
            }
            val kept = clusters.filterIndexed { i, _ -> !removed[i] }
            clusters.clear()
            clusters.addAll(kept)
            // pass 2: assign each face to its best final centroid
            for (f in faces) {
                val (i, _) = nearest(f.emb)
                if (i >= 0) clusters[i].members += f
            }
            sql.beginTransaction()
            try {
                sql.delete("persons", null, null)
                for (cl in clusters) {
                    if (cl.members.isEmpty()) continue
                    // carry over the most common old name / hidden flag
                    val oldIds = cl.members.groupingBy { it.oldPerson }.eachCount().entries.sortedByDescending { it.value }
                    val named = oldIds.firstNotNullOfOrNull { old[it.key]?.name }
                    val hidden = oldIds.firstOrNull()?.let { old[it.key]?.hidden } ?: false
                    val cover = cl.members.maxBy { it.quality }
                    val pid = sql.insert("persons", null, ContentValues().apply {
                        put("name", named)
                        put("centroid", cl.centroid.toBlob())
                        put("count", cl.members.size)
                        put("cover_face", cover.id)
                        put("cover_quality", cover.quality)
                        put("hidden", if (hidden) 1 else 0)
                    })
                    for (m in cl.members) sql.execSQL("UPDATE faces SET person_id=? WHERE id=?", arrayOf(pid, m.id))
                }
                sql.setTransactionSuccessful()
            } finally {
                sql.endTransaction()
            }
        }
    }
}
