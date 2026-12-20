package com.lumina.gallery.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MediaRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _media = MutableStateFlow<List<MediaItem>>(emptyList())
    val media: StateFlow<List<MediaItem>> = _media.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _albums = MutableStateFlow<List<Album>>(emptyList())
    val albums: StateFlow<List<Album>> = _albums.asStateFlow()

    private val _trash = MutableStateFlow<List<MediaItem>>(emptyList())
    val trash: StateFlow<List<MediaItem>> = _trash.asStateFlow()

    /** Monotonic counter bumped each time MediaStore changes (used to re-trigger indexing). */
    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    private var observer: ContentObserver? = null
    private var reloadJob: Job? = null

    fun start() {
        if (observer == null) {
            observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = scheduleReload()
                override fun onChange(selfChange: Boolean, uri: Uri?) = scheduleReload()
            }
            runCatching {
                context.contentResolver.registerContentObserver(
                    MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), true, observer!!
                )
            }
        }
        scheduleReload(0)
    }

    @OptIn(FlowPreview::class)
    fun scheduleReload(debounceMs: Long = 600) {
        reloadJob?.cancel()
        reloadJob = scope.launch {
            if (debounceMs > 0) delay(debounceMs)
            reloadNow()
        }
    }

    suspend fun reloadNow() = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        val list = runCatching { queryMedia(trashed = false) }.onFailure {
            Log.e(TAG, "query failed", it)
        }.getOrDefault(emptyList())
        _media.value = list
        _albums.value = buildAlbums(list)
        _loaded.value = true
        _version.value = _version.value + 1
        Log.i(TAG, "Loaded ${list.size} media in ${System.currentTimeMillis() - t0}ms")
        refreshTrash()
    }

    suspend fun refreshTrash() = withContext(Dispatchers.IO) {
        _trash.value = runCatching { queryMedia(trashed = true) }.getOrDefault(emptyList())
    }

    private fun buildAlbums(list: List<MediaItem>): List<Album> {
        val groups = LinkedHashMap<Long, MutableList<MediaItem>>()
        for (m in list) groups.getOrPut(m.bucketId) { ArrayList() }.add(m)
        return groups.map { (id, items) ->
            val first = items.first() // list already sorted by date desc
            Album(
                id = id,
                name = first.bucketName.ifBlank { "Internal" },
                relativePath = first.relativePath,
                cover = first,
                count = items.size,
                videoCount = items.count { it.isVideo },
                latest = first.date,
            )
        }
    }

    private fun queryMedia(trashed: Boolean): List<MediaItem> {
        val cr: ContentResolver = context.contentResolver
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.DURATION,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.MediaColumns.IS_FAVORITE,
            MediaStore.MediaColumns.ORIENTATION,
        )
        val selection =
            "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (${MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE}, ${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO}) AND ${MediaStore.MediaColumns.SIZE} > 0"
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putString(
                ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )
            putInt(
                MediaStore.QUERY_ARG_MATCH_TRASHED,
                if (trashed) MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE
            )
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
        }
        val out = ArrayList<MediaItem>(4096)
        cr.query(collection, projection, args, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(projection[0])
            val iName = c.getColumnIndexOrThrow(projection[1])
            val iMime = c.getColumnIndexOrThrow(projection[2])
            val iTaken = c.getColumnIndexOrThrow(projection[3])
            val iMod = c.getColumnIndexOrThrow(projection[4])
            val iAdded = c.getColumnIndexOrThrow(projection[5])
            val iSize = c.getColumnIndexOrThrow(projection[6])
            val iW = c.getColumnIndexOrThrow(projection[7])
            val iH = c.getColumnIndexOrThrow(projection[8])
            val iDur = c.getColumnIndexOrThrow(projection[9])
            val iBucket = c.getColumnIndexOrThrow(projection[10])
            val iBucketName = c.getColumnIndexOrThrow(projection[11])
            val iPath = c.getColumnIndexOrThrow(projection[12])
            val iType = c.getColumnIndexOrThrow(projection[13])
            val iFav = c.getColumnIndexOrThrow(projection[14])
            val iOri = c.getColumnIndexOrThrow(projection[15])
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val isVideo = c.getInt(iType) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val base = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val modified = c.getLong(iMod) * 1000L
                val taken = if (c.isNull(iTaken)) 0L else c.getLong(iTaken)
                val added = c.getLong(iAdded) * 1000L
                val date = when {
                    taken > 0 -> taken
                    modified > 0 -> modified
                    else -> added
                }
                out += MediaItem(
                    id = id,
                    uri = ContentUris.withAppendedId(base, id),
                    name = c.getString(iName) ?: "",
                    mime = c.getString(iMime) ?: if (isVideo) "video/*" else "image/*",
                    date = date,
                    dateModified = modified,
                    size = c.getLong(iSize),
                    width = c.getInt(iW),
                    height = c.getInt(iH),
                    durationMs = if (isVideo) c.getLong(iDur) else 0L,
                    bucketId = c.getLong(iBucket),
                    bucketName = c.getString(iBucketName) ?: "",
                    relativePath = c.getString(iPath) ?: "",
                    isVideo = isVideo,
                    systemFavorite = c.getInt(iFav) == 1,
                    orientation = if (c.isNull(iOri)) 0 else c.getInt(iOri),
                )
            }
        }
        // Sort by the "real" capture date, newest first.
        out.sortWith(compareByDescending<MediaItem> { it.date }.thenByDescending { it.id })
        return out
    }

    companion object {
        private const val TAG = "LuminaRepo"
    }
}
