package com.lumina.gallery

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.CancellationSignal
import android.util.Log
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.memory.MemoryCache
import coil3.request.Options
import coil3.request.allowHardware
import coil3.video.VideoFrameDecoder
import com.lumina.gallery.data.IndexDb
import com.lumina.gallery.data.MediaRepository
import com.lumina.gallery.data.MediaThumb
import com.lumina.gallery.data.SettingsStore
import com.lumina.gallery.ml.SmartIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlin.math.max

/** Tiny service locator - the app is a single process with a handful of singletons. */
object Graph {
    lateinit var repo: MediaRepository
    lateinit var settings: SettingsStore
    lateinit var smart: SmartIndex

    fun init(app: Application) {
        if (::repo.isInitialized) return
        settings = SettingsStore(app)
        repo = MediaRepository(app)
        smart = SmartIndex(app, IndexDb(app), settings)
    }
}

class LuminaApp : Application(), SingletonImageLoader.Factory, Configuration.Provider {

    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        Graph.smart.refresh()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setMinimumLoggingLevel(Log.INFO).build()

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(MediaThumbFetcher.Factory(context), MediaThumb::class)
                add(MediaThumbKeyer(), MediaThumb::class)
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.30)
                    .strongReferencesEnabled(true)
                    .build()
            }
            .allowHardware(true)
            .build()
}

class MediaThumbKeyer : Keyer<MediaThumb> {
    override fun key(data: MediaThumb, options: Options): String = "t:${data.uri}:${data.px}:${data.version}"
}

/** Uses MediaStore's own thumbnail cache (very fast) rather than decoding full-size originals. */
class MediaThumbFetcher(
    private val data: MediaThumb,
    private val resolver: ContentResolver,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val signal = CancellationSignal()
        val handle = currentCoroutineContext()[Job]?.invokeOnCompletion { if (it != null) signal.cancel() }
        try {
            val bmp: Bitmap = try {
                resolver.loadThumbnail(data.uri, android.util.Size(data.px, data.px), signal)
            } catch (e: Exception) {
                if (signal.isCanceled) throw e
                // Fallback: decode the original with down-sampling.
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, data.uri)) { d, info, _ ->
                    val s = max(info.size.width, info.size.height).toFloat()
                    if (s > data.px) {
                        val f = data.px / s
                        d.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
                    }
                }
            }
            return ImageFetchResult(image = bmp.asImage(), isSampled = true, dataSource = DataSource.DISK)
        } finally {
            handle?.dispose()
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<MediaThumb> {
        override fun create(data: MediaThumb, options: Options, imageLoader: ImageLoader): Fetcher =
            MediaThumbFetcher(data, context.contentResolver)
    }
}
