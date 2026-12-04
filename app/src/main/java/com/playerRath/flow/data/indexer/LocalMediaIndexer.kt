package com.playerRath.flow.data.indexer

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import com.playerRath.flow.data.local.MediaDao
import com.playerRath.flow.data.local.MediaItemEntity
import com.playerRath.flow.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LocalMediaIndexer(
    private val context: Context,
    private val mediaDao: MediaDao,
) {
    companion object {
        private const val TAG = "LocalMediaIndexer"
    }

    suspend fun refreshAll(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val videos = scanVideos()
        val audios = scanAudio()
        mediaDao.syncMediaByType(MediaType.VIDEO, videos)
        mediaDao.syncMediaByType(MediaType.AUDIO, audios)
        videos.size to audios.size
    }

    suspend fun refreshVideos(): Int = withContext(Dispatchers.IO) {
        val videos = scanVideos()
        mediaDao.syncMediaByType(MediaType.VIDEO, videos)
        videos.size
    }

    suspend fun refreshAudio(): Int = withContext(Dispatchers.IO) {
        val audios = scanAudio()
        mediaDao.syncMediaByType(MediaType.AUDIO, audios)
        audios.size
    }

    private fun scanVideos(): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.DATA)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Video.Media.BITRATE)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"
        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val addedCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val modCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                } else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Video.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val size = cursor.getLongOrDefault(sizeCol, 0L)
                    if (size <= 0L) continue
                    val filePath = cursor.getStringOrEmpty(dataCol)
                    val displayName = cursor.getStringOrEmpty(nameCol)
                        .ifBlank { File(filePath).name }
                        .ifBlank { "Video_$id" }
                    val rawTitle = cursor.getStringOrEmpty(titleCol)
                    val title = cleanTitle(rawTitle, displayName)
                    val parentFile = filePath.takeIf { it.isNotBlank() }?.let { File(it).parentFile }
                    val folderName = cursor.getStringOrEmpty(bucketCol)
                        .ifBlank { parentFile?.name.orEmpty() }
                        .ifBlank { "Device Storage" }
                    val folderPath = parentFile?.absolutePath ?: folderName
                    val mime = cursor.getStringOrEmpty(mimeCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id,
                    ).toString()

                    result.add(
                        MediaItemEntity(
                            contentUri = contentUri,
                            mediaStoreId = id,
                            filePath = filePath,
                            title = title,
                            displayName = displayName,
                            mediaType = MediaType.VIDEO,
                            durationMs = cursor.getLongOrDefault(durCol, 0L),
                            sizeBytes = size,
                            dateAddedSec = cursor.getLongOrDefault(addedCol, 0L),
                            dateModifiedSec = cursor.getLongOrDefault(modCol, 0L),
                            folderName = folderName,
                            folderPath = folderPath,
                            width = cursor.getIntOrDefault(widthCol, 0),
                            height = cursor.getIntOrDefault(heightCol, 0),
                            mimeType = mime,
                            codec = inferVideoCodec(displayName, mime),
                            artist = "",
                            album = "",
                            albumId = 0L,
                            bitrate = cursor.getIntOrDefault(bitrateCol, 0),
                        ),
                    )
                }
            }
        }.onFailure {
            Log.e(TAG, "Failed to query videos from MediaStore", it)
        }
        return result
    }

    private fun scanAudio(): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 15000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val addedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val modCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val size = cursor.getLongOrDefault(sizeCol, 0L)
                    val duration = cursor.getLongOrDefault(durCol, 0L)
                    if (size <= 0L || duration <= 0L) continue
                    val filePath = cursor.getStringOrEmpty(dataCol)
                    val displayName = cursor.getStringOrEmpty(nameCol)
                        .ifBlank { File(filePath).name }
                        .ifBlank { "Track_$id" }
                    val rawTitle = cursor.getStringOrEmpty(titleCol)
                    val title = cleanTitle(rawTitle, displayName)
                    val parentFile = filePath.takeIf { it.isNotBlank() }?.let { File(it).parentFile }
                    val folderName = parentFile?.name.orEmpty().ifBlank { "Music" }
                    val folderPath = parentFile?.absolutePath ?: folderName
                    val mime = cursor.getStringOrEmpty(mimeCol)
                    val rawArtist = cursor.getStringOrEmpty(artistCol)
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") folderName else rawArtist
                    val rawAlbum = cursor.getStringOrEmpty(albumCol)
                    val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") folderName else rawAlbum
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    ).toString()

                    result.add(
                        MediaItemEntity(
                            contentUri = contentUri,
                            mediaStoreId = id,
                            filePath = filePath,
                            title = title,
                            displayName = displayName,
                            mediaType = MediaType.AUDIO,
                            durationMs = duration,
                            sizeBytes = size,
                            dateAddedSec = cursor.getLongOrDefault(addedCol, 0L),
                            dateModifiedSec = cursor.getLongOrDefault(modCol, 0L),
                            folderName = folderName,
                            folderPath = folderPath,
                            width = 0,
                            height = 0,
                            mimeType = mime,
                            codec = inferAudioCodec(displayName, mime),
                            artist = artist,
                            album = album,
                            albumId = cursor.getLongOrDefault(albumIdCol, 0L),
                            bitrate = cursor.getIntOrDefault(bitrateCol, 0),
                        ),
                    )
                }
            }
        }.onFailure {
            Log.e(TAG, "Failed to query audio from MediaStore", it)
        }
        return result
    }

    private fun cleanTitle(rawTitle: String, displayName: String): String {
        val baseName = displayName.substringBeforeLast('.')
        return if (rawTitle.isBlank() || rawTitle.equals("<unknown>", ignoreCase = true)) {
            baseName.ifBlank { displayName }
        } else {
            rawTitle
        }
    }

    private fun inferVideoCodec(name: String, mime: String): String {
        val lower = name.lowercase()
        return when {
            lower.contains("av1") -> "AV1"
            lower.contains("hevc") || lower.contains("x265") || lower.contains("h265") || lower.contains("h.265") -> "HEVC"
            lower.contains("x264") || lower.contains("h264") || lower.contains("h.264") || lower.contains("avc") -> "H.264"
            lower.contains("vp9") -> "VP9"
            mime.contains("matroska") || lower.endsWith(".mkv") -> "MKV"
            mime.contains("webm") || lower.endsWith(".webm") -> "WEBM"
            mime.contains("mp4") || lower.endsWith(".mp4") -> "MP4"
            else -> displayNameExtension(name)
        }
    }

    private fun inferAudioCodec(name: String, mime: String): String {
        val ext = displayNameExtension(name)
        return when {
            ext == "FLAC" || mime.contains("flac") -> "FLAC"
            ext == "OPUS" || mime.contains("opus") -> "OPUS"
            ext == "OGG" || mime.contains("ogg") -> "OGG"
            ext == "M4A" || ext == "AAC" || mime.contains("aac") || mime.contains("mp4") -> "AAC"
            ext == "WAV" || mime.contains("wav") -> "WAV"
            ext == "MP3" || mime.contains("mpeg") -> "MP3"
            ext == "ALAC" -> "ALAC"
            ext.isNotBlank() -> ext
            else -> "AUDIO"
        }
    }

    private fun displayNameExtension(name: String): String =
        name.substringAfterLast('.', "").uppercase().take(6).ifBlank { "VIDEO" }

    private fun Cursor.getStringOrEmpty(index: Int): String =
        if (index >= 0 && !isNull(index)) getString(index).orEmpty() else ""

    private fun Cursor.getLongOrDefault(index: Int, default: Long): Long =
        if (index >= 0 && !isNull(index)) getLong(index) else default

    private fun Cursor.getIntOrDefault(index: Int, default: Int): Int =
        if (index >= 0 && !isNull(index)) getInt(index) else default
}
