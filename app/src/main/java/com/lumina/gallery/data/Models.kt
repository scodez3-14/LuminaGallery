package com.lumina.gallery.data

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val mime: String,
    /** Milliseconds since epoch (falls back to date_modified/added when date_taken missing). */
    val date: Long,
    val dateModified: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val bucketId: Long,
    val bucketName: String,
    val relativePath: String,
    val isVideo: Boolean,
    val systemFavorite: Boolean,
    val orientation: Int,
) {
    /** Width/height after applying rotation. */
    val displayWidth: Int get() = if (orientation == 90 || orientation == 270) height else width
    val displayHeight: Int get() = if (orientation == 90 || orientation == 270) width else height
    val aspect: Float
        get() = if (displayWidth > 0 && displayHeight > 0) displayWidth.toFloat() / displayHeight else 1f

    val isScreenshot: Boolean
        get() = relativePath.contains("Screenshot", ignoreCase = true) ||
            bucketName.contains("Screenshot", ignoreCase = true)
    val isCamera: Boolean
        get() = relativePath.startsWith("DCIM/Camera", ignoreCase = true) ||
            bucketName.equals("Camera", ignoreCase = true)
    val isGif: Boolean get() = mime == "image/gif"
}

@Immutable
data class Album(
    val id: Long,
    val name: String,
    val relativePath: String,
    val cover: MediaItem,
    val count: Int,
    val videoCount: Int,
    val latest: Long,
)

/** A thumbnail request understood by our custom Coil fetcher (uses the MediaStore thumbnail cache). */
@Immutable
data class MediaThumb(val uri: Uri, val px: Int, val version: Long)

fun MediaItem.thumb(px: Int) = MediaThumb(uri, px, dateModified)

@Immutable
data class Person(
    val id: Long,
    val name: String?,
    val faceCount: Int,
    val coverMediaId: Long,
    val coverBox: FaceBox,
    val hidden: Boolean,
)

@Immutable
data class FaceBox(val left: Float, val top: Float, val right: Float, val bottom: Float)

@Immutable
data class LabelGroup(val label: String, val count: Int, val coverId: Long)

@Immutable
data class Memory(
    val key: String,
    val title: String,
    val subtitle: String,
    val kind: MemoryKind,
    val items: List<MediaItem>,
) {
    val cover: MediaItem get() = items.first()
}

enum class MemoryKind { OnThisDay, YearsAgo, Trip, Rediscover, RecentHighlights, Person, Season, Weekend }
