package com.lumina.gallery.ui

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.provider.MediaStore
import android.text.format.Formatter
import androidx.compose.runtime.Immutable
import androidx.exifinterface.media.ExifInterface
import com.lumina.gallery.data.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
data class ExifInfo(
    val camera: String? = null,
    val lens: String? = null,
    val aperture: String? = null,
    val shutter: String? = null,
    val iso: String? = null,
    val focalLength: String? = null,
    val gps: String? = null,
)

object MediaActions {
    private val fullDateFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy · h:mm a", Locale.getDefault())
    private val shortDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

    fun formatFullDate(epochMs: Long): String =
        runCatching { fullDateFmt.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())) }.getOrDefault("")

    fun formatShortDate(epochMs: Long): String =
        runCatching { shortDateFmt.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())) }.getOrDefault("")

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    fun formatSize(context: Context, bytes: Long): String = Formatter.formatShortFileSize(context, bytes)

    fun share(context: Context, items: List<MediaItem>) {
        if (items.isEmpty()) return
        val intent = if (items.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items[0].mime
                putExtra(Intent.EXTRA_STREAM, items[0].uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val mime = if (items.all { !it.isVideo }) "image/*" else if (items.all { it.isVideo }) "video/*" else "*/*"
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(items.map { it.uri }))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, if (items.size == 1) "Share" else "Share ${items.size} items"))
    }

    fun createTrashIntentSender(context: Context, items: List<MediaItem>, trashed: Boolean): IntentSender? =
        runCatching {
            MediaStore.createTrashRequest(context.contentResolver, items.map { it.uri }, trashed).intentSender
        }.getOrNull()

    fun createDeleteIntentSender(context: Context, items: List<MediaItem>): IntentSender? =
        runCatching {
            MediaStore.createDeleteRequest(context.contentResolver, items.map { it.uri }).intentSender
        }.getOrNull()

    fun createFavoriteIntentSender(context: Context, items: List<MediaItem>, favorite: Boolean): IntentSender? =
        runCatching {
            MediaStore.createFavoriteRequest(context.contentResolver, items.map { it.uri }, favorite).intentSender
        }.getOrNull()

    suspend fun setWallpaper(context: Context, item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                wm.setStream(stream)
            }
            true
        }.getOrDefault(false)
    }

    suspend fun readExif(context: Context, item: MediaItem): ExifInfo = withContext(Dispatchers.IO) {
        if (item.isVideo) return@withContext ExifInfo()
        runCatching {
            val uri = runCatching { MediaStore.setRequireOriginal(item.uri) }.getOrDefault(item.uri)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val e = ExifInterface(stream)
                val make = e.getAttribute(ExifInterface.TAG_MAKE)?.trim()
                val model = e.getAttribute(ExifInterface.TAG_MODEL)?.trim()
                val camera = when {
                    !model.isNullOrBlank() && !make.isNullOrBlank() && !model.startsWith(make, true) -> "$make $model"
                    !model.isNullOrBlank() -> model
                    else -> make
                }
                val fNum = e.getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0)
                val aperture = if (fNum > 0) String.format(Locale.US, "f/%.1f", fNum) else null
                val exp = e.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0)
                val shutter = when {
                    exp <= 0.0 -> null
                    exp >= 1.0 -> String.format(Locale.US, "%.1fs", exp)
                    else -> "1/${(1.0 / exp).toInt()}s"
                }
                val iso = e.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { "ISO $it" }
                val fl = e.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0)
                val focal = if (fl > 0) String.format(Locale.US, "%.1f mm", fl) else null
                val ll = e.latLong
                val gps = ll?.let { String.format(Locale.US, "%.4f, %.4f", it[0], it[1]) }
                ExifInfo(
                    camera = camera,
                    lens = e.getAttribute(ExifInterface.TAG_LENS_MODEL),
                    aperture = aperture,
                    shutter = shutter,
                    iso = iso,
                    focalLength = focal,
                    gps = gps,
                )
            } ?: ExifInfo()
        }.getOrDefault(ExifInfo())
    }
}
