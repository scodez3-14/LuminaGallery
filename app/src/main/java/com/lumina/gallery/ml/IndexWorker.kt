package com.lumina.gallery.ml

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import androidx.core.app.NotificationCompat
import androidx.exifinterface.media.ExifInterface
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.lumina.gallery.Graph
import com.lumina.gallery.R
import com.lumina.gallery.data.FaceBox
import com.lumina.gallery.data.IndexDb
import com.lumina.gallery.data.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Background, fully on-device AI pass:
 *  - ML Kit image labeling   -> searchable "Things" (food, beach, dog, ...)
 *  - ML Kit face detection   -> face boxes
 *  - MobileFaceNet (LiteRT)  -> face embeddings -> people clustering
 *  - EXIF GPS                -> places
 * Nothing ever leaves the device.
 */
class IndexWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.Default) {
        val smart = Graph.smart
        val repo = Graph.repo
        try {
            runCatching { setForeground(foregroundInfo(0, 0)) }
                .onFailure { Log.w(TAG, "foreground not allowed, continuing in background: ${it.message}") }

            if (!repo.loaded.value) repo.reloadNow()
            var passes = 0
            do {
                val startVersion = repo.version.value
                runPass()
                passes++
            } while (repo.version.value != startVersion && passes < 3 && !isStopped)
            Result.success()
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Log.e(TAG, "indexing failed", t)
            Result.retry()
        } finally {
            smart.setProgress(IndexProgress(false))
            smart.refreshNow()
        }
    }

    private suspend fun runPass() {
        val ctx = applicationContext
        val smart = Graph.smart
        val db = smart.db
        val settings = Graph.settings.settings.value
        val media = Graph.repo.media.value
        val known = db.indexedModifiedMap()
        val present = HashSet<Long>(media.size * 2)
        media.forEach { present += it.id }
        db.removeMedia(known.keys.filter { it !in present })

        val todo = media.filter { known[it.id] != it.dateModified }
        if (todo.isEmpty()) {
            smart.refreshNow()
            return
        }
        Log.i(TAG, "Indexing ${todo.size} of ${media.size} items")

        val labeler = ImageLabeling.getClient(
            ImageLabelerOptions.Builder().setConfidenceThreshold(0.72f).build()
        )
        val detector = FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                .setMinFaceSize(0.06f)
                .build()
        )
        val embedder = if (settings.faceGrouping) runCatching { FaceEmbedder(ctx) }
            .onFailure { Log.e(TAG, "embedder init", it) }.getOrNull() else null
        val clusterer = FaceClusterer(db, settings.faceSensitivity)
        val faceBmp = embedder?.let { Bitmap.createBitmap(it.inputSize, it.inputSize, Bitmap.Config.ARGB_8888) }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

        try {
            todo.forEachIndexed { index, item ->
                kotlin.coroutines.coroutineContext.ensureActive()
                if (isStopped) return
                if (index % 8 == 0) {
                    smart.setProgress(IndexProgress(true, index, todo.size, "Understanding your photos"))
                    if (index % 40 == 0) runCatching { setForeground(foregroundInfo(index, todo.size)) }
                }
                val bmp = decode(item) ?: run {
                    db.saveResult(item.id, item.dateModified, emptyList(), emptyList(), null, null)
                    return@forEachIndexed
                }
                try {
                    val input = InputImage.fromBitmap(bmp, 0)
                    val labels = runCatching { labeler.process(input).await() }.getOrNull()
                        ?.map { it.text to it.confidence }
                        ?.take(6) ?: emptyList()

                    val faceRows = ArrayList<IndexDb.FaceRow>()
                    if (!item.isVideo) {
                        val faces = runCatching { detector.process(input).await() }.getOrNull() ?: emptyList()
                        for (f in faces.take(12)) {
                            val r = f.boundingBox
                            val w = r.width().toFloat()
                            val h = r.height().toFloat()
                            if (w < 40 || h < 40) continue
                            val yaw = abs(f.headEulerAngleY)
                            val box = FaceBox(
                                (r.left / bmp.width.toFloat()).coerceIn(0f, 1f),
                                (r.top / bmp.height.toFloat()).coerceIn(0f, 1f),
                                (r.right / bmp.width.toFloat()).coerceIn(0f, 1f),
                                (r.bottom / bmp.height.toFloat()).coerceIn(0f, 1f),
                            )
                            val areaFrac = (w * h) / (bmp.width.toFloat() * bmp.height)
                            val quality = min(1f, areaFrac * 6f) * (1f - min(yaw, 60f) / 60f) + min(w, 300f) / 3000f
                            var personId = 0L
                            var emb = FloatArray(0)
                            if (embedder != null && faceBmp != null && yaw < 38f && w >= 56) {
                                alignCrop(bmp, f.boundingBox.exactCenterX(), f.boundingBox.exactCenterY(), max(w, h) * 1.08f, f.headEulerAngleZ, faceBmp, paint)
                                emb = embedder.embed(faceBmp)
                                personId = clusterer.assign(emb)
                            }
                            faceRows += IndexDb.FaceRow(box, quality, emb, personId)
                        }
                    }
                    val gps = if (!item.isVideo) readGps(item) else null
                    val ids = db.saveResult(item.id, item.dateModified, labels, faceRows, gps?.first, gps?.second)
                    ids.forEachIndexed { i, faceId ->
                        val row = faceRows[i]
                        if (row.personId > 0) clusterer.offerCover(row.personId, faceId, row.quality)
                    }
                } finally {
                    bmp.recycle()
                }
                if (index > 0 && index % 60 == 0) {
                    clusterer.flush()
                    smart.refreshNow()
                }
            }
            clusterer.flush()
            if (embedder != null) {
                smart.setProgress(IndexProgress(true, todo.size, todo.size, "Grouping people"))
                FaceClusterer.reclusterAll(db, settings.faceSensitivity)
            }
        } finally {
            runCatching { labeler.close() }
            runCatching { detector.close() }
            runCatching { embedder?.close() }
            faceBmp?.recycle()
        }
        smart.refreshNow()
    }

    private fun decode(item: MediaItem): Bitmap? = runCatching {
        val cr = applicationContext.contentResolver
        if (item.isVideo) {
            cr.loadThumbnail(item.uri, Size(512, 512), null).copy(Bitmap.Config.ARGB_8888, false)
        } else {
            val src = ImageDecoder.createSource(cr, item.uri)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val w = info.size.width
                val h = info.size.height
                val target = 1280
                val largest = max(w, h)
                if (largest > target) {
                    val scale = target.toFloat() / largest
                    decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                }
            }.let { if (it.config != Bitmap.Config.ARGB_8888) it.copy(Bitmap.Config.ARGB_8888, false) else it }
        }
    }.onFailure { Log.w(TAG, "decode failed for ${item.id}: ${it.message}") }.getOrNull()

    /** Rotates by the head roll, crops a square around the face and scales it into [out]. */
    private fun alignCrop(src: Bitmap, cx: Float, cy: Float, side: Float, roll: Float, out: Bitmap, paint: Paint) {
        val size = out.width.toFloat()
        val m = Matrix().apply {
            postTranslate(-cx, -cy)
            postRotate(-roll)
            postScale(size / side, size / side)
            postTranslate(size / 2f, size / 2f)
        }
        val canvas = Canvas(out)
        canvas.drawColor(android.graphics.Color.BLACK)
        canvas.drawBitmap(src, m, paint)
    }

    private fun readGps(item: MediaItem): Pair<Double, Double>? {
        if (!(item.mime.contains("jpeg") || item.mime.contains("jpg") || item.mime.contains("heic") || item.mime.contains("heif") || item.mime.contains("webp") || item.mime.contains("dng"))) return null
        return runCatching {
            val uri = MediaStore.setRequireOriginal(item.uri)
            applicationContext.contentResolver.openInputStream(uri)?.use { s ->
                ExifInterface(s).latLong?.let { it[0] to it[1] }
            }
        }.getOrNull()?.takeIf { abs(it.first) > 0.0001 || abs(it.second) > 0.0001 }
    }

    private fun foregroundInfo(done: Int, total: Int): ForegroundInfo {
        val ctx = applicationContext
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "On-device AI indexing", NotificationManager.IMPORTANCE_MIN).apply {
                    description = "Shows progress while Lumina organises your library privately on this device"
                    setShowBadge(false)
                }
            )
        }
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Organising your library")
            .setContentText(if (total > 0) "$done of $total · private, on-device" else "Private, on-device")
            .setProgress(total, done, total == 0)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(NOTIF_ID, n)
    }

    companion object {
        private const val TAG = "LuminaIndex"
        private const val CHANNEL = "ai_index"
        private const val NOTIF_ID = 4242
    }
}
