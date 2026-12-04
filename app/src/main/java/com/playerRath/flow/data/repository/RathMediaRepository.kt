package com.playerRath.flow.data.repository

import com.playerRath.flow.data.indexer.LocalMediaIndexer
import com.playerRath.flow.data.local.BookmarkDao
import com.playerRath.flow.data.local.FeedbackDao
import com.playerRath.flow.data.local.MediaDao
import com.playerRath.flow.data.local.MediaFeedbackEntity
import com.playerRath.flow.data.local.NoteDao
import com.playerRath.flow.data.local.VideoBookmarkEntity
import com.playerRath.flow.data.local.VideoNoteEntity
import com.playerRath.flow.data.model.FolderGroup
import com.playerRath.flow.data.model.LikeState
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.data.model.MediaType
import com.playerRath.flow.data.recommend.LocalRecommendationEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class RathMediaRepository(
    private val mediaDao: MediaDao,
    private val feedbackDao: FeedbackDao,
    private val noteDao: NoteDao,
    private val bookmarkDao: BookmarkDao,
    private val indexer: LocalMediaIndexer,
) {
    val videosFlow: Flow<List<LocalMediaItem>> = combine(
        mediaDao.observeByType(MediaType.VIDEO),
        feedbackDao.observeAll(),
    ) { items, feedbacks ->
        val feedbackMap = feedbacks.associateBy { it.contentUri }
        items.map { it.toModel(feedbackMap[it.contentUri]) }
    }.flowOn(Dispatchers.Default)

    val rankedVideosFlow: Flow<List<LocalMediaItem>> = videosFlow.map { videos ->
        LocalRecommendationEngine.rankHomeFeed(videos)
    }.flowOn(Dispatchers.Default)

    val audioFlow: Flow<List<LocalMediaItem>> = combine(
        mediaDao.observeByType(MediaType.AUDIO),
        feedbackDao.observeAll(),
    ) { items, feedbacks ->
        val feedbackMap = feedbacks.associateBy { it.contentUri }
        items.map { it.toModel(feedbackMap[it.contentUri]) }
    }.flowOn(Dispatchers.Default)

    val foldersFlow: Flow<List<FolderGroup>> = videosFlow.map { videos ->
        videos.groupBy { it.folderPath }
            .values
            .map { group ->
                val first = group.first()
                FolderGroup(
                    folderName = first.folderName,
                    folderPath = first.folderPath,
                    videoCount = group.size,
                    totalSizeBytes = group.sumOf { it.sizeBytes },
                    thumbnailUri = first.contentUri,
                )
            }
            .sortedByDescending { it.videoCount }
    }

    val historyFlow: Flow<List<LocalMediaItem>> = combine(
        mediaDao.observeAll(),
        feedbackDao.observeHistory(),
    ) { items, history ->
        val itemMap = items.associateBy { it.contentUri }
        history.mapNotNull { fb ->
            itemMap[fb.contentUri]?.toModel(fb)
        }
    }

    val noteCountsFlow: Flow<Map<String, Int>> = noteDao.observeNoteCounts().map { tuples ->
        tuples.associate { it.contentUri to it.count }
    }

    suspend fun refreshLibrary(): Pair<Int, Int> = indexer.refreshAll()

    fun observeFeedback(contentUri: String): Flow<MediaFeedbackEntity?> =
        feedbackDao.observeByUri(contentUri)

    suspend fun setLikeState(item: LocalMediaItem, likeState: LikeState) {
        val existing = feedbackDao.getByUri(item.contentUri)
        val updated = (existing ?: MediaFeedbackEntity(
            contentUri = item.contentUri,
            durationMs = item.durationMs,
            titleSnapshot = item.title,
            folderSnapshot = item.folderName,
            mediaType = item.mediaType,
        )).copy(
            likeState = likeState,
            updatedAt = System.currentTimeMillis(),
        )
        feedbackDao.upsert(updated)
    }

    suspend fun recordPlaybackStart(item: LocalMediaItem) {
        val existing = feedbackDao.getByUri(item.contentUri)
        val now = System.currentTimeMillis()
        val updated = (existing ?: MediaFeedbackEntity(
            contentUri = item.contentUri,
            durationMs = item.durationMs,
            titleSnapshot = item.title,
            folderSnapshot = item.folderName,
            mediaType = item.mediaType,
        )).copy(
            playCount = (existing?.playCount ?: 0) + 1,
            lastPlayedAt = now,
            durationMs = item.durationMs.takeIf { it > 0L } ?: (existing?.durationMs ?: 0L),
            titleSnapshot = item.title,
            folderSnapshot = item.folderName,
            mediaType = item.mediaType,
            updatedAt = now,
        )
        feedbackDao.upsert(updated)
    }

    suspend fun updatePlaybackProgress(
        item: LocalMediaItem,
        positionMs: Long,
        durationMs: Long,
    ) {
        val existing = feedbackDao.getByUri(item.contentUri)
        val now = System.currentTimeMillis()
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.takeIf { it > 0L } ?: (existing?.durationMs ?: item.durationMs)
        val updated = (existing ?: MediaFeedbackEntity(
            contentUri = item.contentUri,
            playCount = 1,
            titleSnapshot = item.title,
            folderSnapshot = item.folderName,
            mediaType = item.mediaType,
        )).copy(
            lastPlayedAt = existing?.lastPlayedAt?.takeIf { it > 0L } ?: now,
            lastPositionMs = safePos,
            durationMs = safeDur,
            updatedAt = now,
        )
        feedbackDao.upsert(updated)
    }

    suspend fun clearHistoryItem(contentUri: String) = feedbackDao.clearHistoryEntry(contentUri)

    suspend fun restoreHistoryItem(item: LocalMediaItem) {
        val existing = feedbackDao.getByUri(item.contentUri)
        if (existing != null) {
            feedbackDao.upsert(
                existing.copy(
                    lastPlayedAt = item.lastPlayedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    lastPositionMs = item.lastPositionMs,
                ),
            )
        }
    }

    suspend fun clearAllHistory(type: MediaType? = null) {
        if (type == null) feedbackDao.clearAllHistory() else feedbackDao.clearHistoryByType(type)
    }

    fun observeNotes(contentUri: String): Flow<List<VideoNoteEntity>> = noteDao.observeForMedia(contentUri)

    suspend fun addNote(contentUri: String, timestampMs: Long, text: String) {
        if (text.isBlank()) return
        noteDao.upsert(
            VideoNoteEntity(
                contentUri = contentUri,
                timestampMs = timestampMs.coerceAtLeast(0L),
                noteText = text.trim(),
            ),
        )
    }

    suspend fun updateNote(id: Long, text: String) {
        if (text.isNotBlank()) noteDao.updateText(id, text.trim())
    }

    suspend fun deleteNote(id: Long) = noteDao.deleteById(id)

    fun observeBookmarks(contentUri: String): Flow<List<VideoBookmarkEntity>> =
        bookmarkDao.observeForMedia(contentUri)

    suspend fun addBookmark(contentUri: String, title: String, positionMs: Long) {
        bookmarkDao.insert(
            VideoBookmarkEntity(
                contentUri = contentUri,
                title = title.ifBlank { "Bookmark" },
                positionMs = positionMs.coerceAtLeast(0L),
            ),
        )
    }

    suspend fun renameBookmark(id: Long, title: String) {
        if (title.isNotBlank()) bookmarkDao.rename(id, title.trim())
    }

    suspend fun deleteBookmark(id: Long) = bookmarkDao.deleteById(id)

    suspend fun resolveMediaByUri(contentUri: String): LocalMediaItem? {
        val item = mediaDao.getByUri(contentUri) ?: return null
        val fb = feedbackDao.getByUri(contentUri)
        return item.toModel(fb)
    }
}
