package com.playerRath.flow.data.model

import androidx.compose.runtime.Immutable

enum class MediaType {
    VIDEO,
    AUDIO,
}

enum class LikeState {
    NONE,
    LIKED,
    DISLIKED,
}

enum class DecoderMode(val label: String, val hwdecValue: String, val badge: String) {
    HW_PLUS("Hardware+ (MediaCodec)", "mediacodec,no", "HW+"),
    HW("Hardware (Copy)", "mediacodec-copy,no", "HW"),
    SW("Software (FFmpeg)", "no", "SW"),
}

enum class AspectMode(val label: String, val aspectRatio: Double?) {
    FIT("Fit", null),
    FILL("Crop / Fill", null),
    STRETCH("Stretch", null),
    RATIO_16_9("16:9", 16.0 / 9.0),
    RATIO_4_3("4:3", 4.0 / 3.0),
}

enum class RepeatMode {
    OFF,
    ONE,
    ALL,
}

enum class TrackType {
    VIDEO,
    AUDIO,
    SUBTITLE,
}

@Immutable
data class TrackInfo(
    val id: Int,
    val type: TrackType,
    val title: String,
    val lang: String,
    val codec: String,
    val isSelected: Boolean,
    val isDefault: Boolean = false,
    val isExternal: Boolean = false,
    val isAlbumArt: Boolean = false,
    val channelCount: Int = 0,
    val sampleRate: Int = 0,
) {
    fun displayTitle(): String {
        val parts = buildList {
            if (title.isNotBlank()) add(title)
            if (lang.isNotBlank() && !title.equals(lang, ignoreCase = true)) {
                add(lang.uppercase())
            }
            if (codec.isNotBlank()) add(codec.uppercase())
            if (channelCount > 0) add("${channelCount}ch")
            if (isExternal) add("External")
        }
        return if (parts.isEmpty()) "Track #$id" else parts.joinToString(" • ")
    }
}

@Immutable
data class ChapterItem(
    val index: Int,
    val title: String,
    val startSeconds: Float,
)

@Immutable
data class LocalMediaItem(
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
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String = "",
    val codec: String = "",
    val artist: String = "",
    val album: String = "",
    val albumId: Long = 0L,
    val bitrate: Int = 0,
    // Enriched feedback/history state
    val likeState: LikeState = LikeState.NONE,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val lastPositionMs: Long = 0L,
) {
    val durationSeconds: Int get() = (durationMs / 1000L).toInt().coerceAtLeast(0)

    val progressFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val resolutionLabel: String
        get() = when {
            height >= 2160 || width >= 3840 -> "4K"
            height >= 1440 || width >= 2560 -> "1440p"
            height >= 1080 || width >= 1920 -> "1080p"
            height >= 720 || width >= 1280 -> "720p"
            height >= 480 -> "480p"
            height > 0 -> "${height}p"
            else -> ""
        }

    val albumArtUri: String?
        get() = if (mediaType == MediaType.AUDIO && albumId > 0L) {
            "content://media/external/audio/albumart/$albumId"
        } else {
            null
        }
}

@Immutable
data class FolderGroup(
    val folderName: String,
    val folderPath: String,
    val videoCount: Int,
    val totalSizeBytes: Long,
    val thumbnailUri: String?,
)

@Immutable
data class MediaTechnicalInfo(
    val videoCodec: String = "",
    val audioCodec: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val fps: Double = 0.0,
    val hwdecCurrent: String = "",
    val bitrateBps: Long = 0L,
)
