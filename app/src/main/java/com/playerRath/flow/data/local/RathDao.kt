package com.playerRath.flow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.playerRath.flow.data.model.LikeState
import com.playerRath.flow.data.model.MediaType
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items WHERE mediaType = :type ORDER BY dateAddedSec DESC")
    fun observeByType(type: MediaType): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items ORDER BY dateAddedSec DESC")
    fun observeAll(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE contentUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): MediaItemEntity?

    @Query("SELECT contentUri FROM media_items WHERE mediaType = :type")
    suspend fun getUrisByType(type: MediaType): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MediaItemEntity>)

    @Query("DELETE FROM media_items WHERE contentUri IN (:uris)")
    suspend fun deleteByUris(uris: List<String>)

    @Transaction
    suspend fun syncMediaByType(type: MediaType, incoming: List<MediaItemEntity>) {
        val existingUris = getUrisByType(type).toSet()
        val incomingUris = incoming.map { it.contentUri }.toSet()
        val stale = (existingUris - incomingUris).toList()
        if (stale.isNotEmpty()) {
            stale.chunked(500).forEach { deleteByUris(it) }
        }
        if (incoming.isNotEmpty()) {
            incoming.chunked(500).forEach { upsertAll(it) }
        }
    }
}

@Dao
interface FeedbackDao {
    @Query("SELECT * FROM media_feedback")
    fun observeAll(): Flow<List<MediaFeedbackEntity>>

    @Query("SELECT * FROM media_feedback WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC")
    fun observeHistory(): Flow<List<MediaFeedbackEntity>>

    @Query("SELECT * FROM media_feedback WHERE contentUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): MediaFeedbackEntity?

    @Query("SELECT * FROM media_feedback WHERE contentUri = :uri LIMIT 1")
    fun observeByUri(uri: String): Flow<MediaFeedbackEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MediaFeedbackEntity)

    @Query("UPDATE media_feedback SET likeState = :likeState, updatedAt = :updatedAt WHERE contentUri = :uri")
    suspend fun updateLikeState(uri: String, likeState: LikeState, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE media_feedback SET lastPlayedAt = 0, lastPositionMs = 0 WHERE contentUri = :uri")
    suspend fun clearHistoryEntry(uri: String)

    @Query("UPDATE media_feedback SET lastPlayedAt = 0, lastPositionMs = 0")
    suspend fun clearAllHistory()

    @Query("UPDATE media_feedback SET lastPlayedAt = 0, lastPositionMs = 0 WHERE mediaType = :type")
    suspend fun clearHistoryByType(type: MediaType)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM video_notes WHERE contentUri = :uri ORDER BY timestampMs ASC, createdAt ASC")
    fun observeForMedia(uri: String): Flow<List<VideoNoteEntity>>

    @Query("SELECT contentUri, COUNT(*) as count FROM video_notes GROUP BY contentUri")
    fun observeNoteCounts(): Flow<List<NoteCountTuple>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: VideoNoteEntity): Long

    @Query("UPDATE video_notes SET noteText = :text, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateText(id: Long, text: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM video_notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

data class NoteCountTuple(
    val contentUri: String,
    val count: Int,
)

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM video_bookmarks WHERE contentUri = :uri ORDER BY positionMs ASC")
    fun observeForMedia(uri: String): Flow<List<VideoBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: VideoBookmarkEntity): Long

    @Query("UPDATE video_bookmarks SET title = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)

    @Query("DELETE FROM video_bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)
}
