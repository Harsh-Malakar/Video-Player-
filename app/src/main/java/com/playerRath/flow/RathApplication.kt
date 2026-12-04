package com.playerRath.flow

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.memory.MemoryCache
import coil3.request.Options
import coil3.video.VideoFrameDecoder
import com.playerRath.flow.data.indexer.LocalMediaIndexer
import com.playerRath.flow.data.local.RathDatabase
import com.playerRath.flow.data.preferences.RathPreferences
import com.playerRath.flow.data.repository.RathMediaRepository
import com.playerRath.flow.player.RathPlaybackManager
import `is`.xyz.mpv.FastThumbnails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath
import java.io.File

data class VideoThumbRequest(
    val contentUri: String,
    val filePath: String,
)

private class VideoThumbFetcher(
    private val context: Context,
    private val request: VideoThumbRequest,
) : Fetcher {
    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(request.contentUri)
        var bitmap: Bitmap? = null

        // 1. Fast OS-cached MediaStore thumbnail on Android 10+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            bitmap = runCatching {
                context.contentResolver.loadThumbnail(uri, Size(480, 270), null)
            }.getOrNull()
        }

        // 2. Fallback to libmpv FastThumbnails C++ extractor if filePath exists
        if (bitmap == null && request.filePath.isNotBlank() && File(request.filePath).exists()) {
            bitmap = runCatching {
                if (!FastThumbnails.isInitialized()) {
                    FastThumbnails.initialize(context)
                }
                FastThumbnails.generate(request.filePath, 4.0, 480, true)
            }.getOrNull()
        }

        // 3. Last-resort MediaMetadataRetriever scaled frame
        if (bitmap == null) {
            bitmap = runCatching {
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, uri)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        mmr.getScaledFrameAtTime(4_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 480, 270)
                    } else {
                        mmr.getFrameAtTime(4_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }
                } finally {
                    mmr.release()
                }
            }.getOrNull()
        }

        bitmap?.let {
            ImageFetchResult(
                image = it.asImage(),
                isSampled = true,
                dataSource = DataSource.DISK,
            )
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<VideoThumbRequest> {
        override fun create(data: VideoThumbRequest, options: Options, imageLoader: ImageLoader): Fetcher =
            VideoThumbFetcher(context.applicationContext, data)
    }
}

class RathContainer(context: Context) {
    val database: RathDatabase = RathDatabase.getInstance(context)
    val preferences: RathPreferences = RathPreferences(context)
    val indexer: LocalMediaIndexer = LocalMediaIndexer(context, database.mediaDao())
    val repository: RathMediaRepository = RathMediaRepository(
        mediaDao = database.mediaDao(),
        feedbackDao = database.feedbackDao(),
        noteDao = database.noteDao(),
        bookmarkDao = database.bookmarkDao(),
        indexer = indexer,
    )
    val playbackManager: RathPlaybackManager = RathPlaybackManager(
        appContext = context.applicationContext,
        repository = repository,
        preferences = preferences,
    )
}

class RathApplication : Application(), SingletonImageLoader.Factory {
    lateinit var container: RathContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = RathContainer(this)
    }

    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("rath_thumb_cache").toOkioPath())
                    .maxSizeBytes(128L * 1024 * 1024)
                    .build()
            }
            .components {
                add(VideoThumbFetcher.Factory(context))
                add(VideoFrameDecoder.Factory())
            }
            .build()
}
