package com.playerRath.flow.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.playerRath.flow.data.model.LikeState
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.data.model.MediaType

@Entity(
    tableName = "media_items",
    indices = [
        Index(value = ["mediaType"]),
        Index(value = ["folderName"]),
        Index(value = ["dateAddedSec"]),
    ],
)
data class MediaItemEntity(
    @PrimaryKey
    val contentUri: String,
    val mediaStoreId: Long,
    val filePath: String,
    val title: String,
    val displayName: String,
    val mediaType: MediaType,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val folderName: String,
    val folderPath: String,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val codec: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val bitrate: Int,
) {
    fun toModel(feedback: MediaFeedbackEntity?): LocalMediaItem = LocalMediaItem(
        contentUri = contentUri,
        mediaStoreId = mediaStoreId,
        filePath = filePath,
        title = title,
        displayName = displayName,
        mediaType = mediaType,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        dateAddedSec = dateAddedSec,
        dateModifiedSec = dateModifiedSec,
        folderName = folderName,
        folderPath = folderPath,
        width = width,
        height = height,
        mimeType = mimeType,
        codec = codec,
        artist = artist,
        album = album,
        albumId = albumId,
        bitrate = bitrate,
        likeState = feedback?.likeState ?: LikeState.NONE,
        playCount = feedback?.playCount ?: 0,
        lastPlayedAt = feedback?.lastPlayedAt ?: 0L,
        lastPositionMs = feedback?.lastPositionMs ?: 0L,
    )
}

@Entity(tableName = "media_feedback")
data class MediaFeedbackEntity(
    @PrimaryKey
    val contentUri: String,
    val likeState: LikeState = LikeState.NONE,
    val updatedAt: Long = System.currentTimeMillis(),
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val titleSnapshot: String = "",
    val folderSnapshot: String = "",
    val mediaType: MediaType = MediaType.VIDEO,
)

@Entity(
    tableName = "video_notes",
    indices = [Index(value = ["contentUri"])],
)
data class VideoNoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val contentUri: String,
    val timestampMs: Long,
    val noteText: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "video_bookmarks",
    indices = [Index(value = ["contentUri"])],
)
data class VideoBookmarkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val contentUri: String,
    val title: String,
    val positionMs: Long,
    val createdAt: Long = System.currentTimeMillis(),
)
