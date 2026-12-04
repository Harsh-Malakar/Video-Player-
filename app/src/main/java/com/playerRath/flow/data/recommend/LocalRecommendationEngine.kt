package com.playerRath.flow.data.recommend

import com.playerRath.flow.data.model.LikeState
import com.playerRath.flow.data.model.LocalMediaItem
import kotlin.math.abs

/**
 * Pure offline recommendation and ranking engine.
 *
 * - Liking a video boosts similar local videos (same folder, shared filename/title keywords,
 *   series/episode prefix patterns, codec/resolution tags) toward the top of feeds.
 * - Disliking a video applies a steep ranking penalty so disliked items sink to the bottom,
 *   and mildly lowers affinity for identical disliked patterns.
 * - In "Up Next", sequential episodes/parts in the same folder receive an extra priority boost.
 */
object LocalRecommendationEngine {

    private val stopWords = setOf(
        "1080p", "720p", "480p", "2160p", "4k", "8k", "hdr", "uhd", "fhd", "hd",
        "x264", "x265", "h264", "h265", "hevc", "avc", "av1", "vp9", "10bit", "8bit",
        "aac", "ac3", "dts", "flac", "opus", "mp4", "mkv", "avi", "webm", "mov",
        "web", "webrip", "bluray", "bdrip", "dvdrip", "hdrip", "the", "and", "for",
        "with", "from", "part", "video", "movie", "official", "full", "eng", "hin",
    )

    private val episodeRegex = Regex("""(?:s\d{1,2}e(\d{1,3})|ep?\s*(\d{1,3})|\b(\d{1,3})\b)""", RegexOption.IGNORE_CASE)

    fun rankHomeFeed(videos: List<LocalMediaItem>): List<LocalMediaItem> {
        if (videos.isEmpty()) return emptyList()
        val liked = videos.filter { it.likeState == LikeState.LIKED }
        val disliked = videos.filter { it.likeState == LikeState.DISLIKED }
        if (liked.isEmpty() && disliked.isEmpty()) {
            return videos
        }

        val likedFolders = liked.groupingBy { it.folderPath }.eachCount()
        val dislikedFolders = disliked.groupingBy { it.folderPath }.eachCount()
        val likedTokens = liked.flatMap { extractTokens(it) }.groupingBy { it }.eachCount()
        val likedCodecs = liked.mapNotNull { it.codec.takeIf(String::isNotBlank) }.toSet()

        return videos.sortedByDescending { candidate ->
            var score = 0.0
            when (candidate.likeState) {
                LikeState.LIKED -> score += 120.0
                LikeState.DISLIKED -> score -= 10_000.0
                LikeState.NONE -> Unit
            }

            // Folder affinity from liked/disliked videos
            score += (likedFolders[candidate.folderPath] ?: 0) * 32.0
            score -= (dislikedFolders[candidate.folderPath] ?: 0) * 14.0

            // Filename / title token overlap with liked library
            val candTokens = extractTokens(candidate)
            for (token in candTokens) {
                val freq = likedTokens[token] ?: 0
                if (freq > 0) score += (14.0 * freq).coerceAtMost(42.0)
            }

            // Codec / resolution tag similarity
            if (candidate.codec in likedCodecs) score += 8.0

            // Freshness & unwatched tie-breaker
            if (candidate.playCount == 0) score += 6.0
            score += (candidate.dateAddedSec / 1_000_000_000.0)
            score
        }
    }

    fun rankUpNext(
        current: LocalMediaItem,
        allVideos: List<LocalMediaItem>,
    ): List<LocalMediaItem> {
        val candidates = allVideos.filter { it.contentUri != current.contentUri }
        if (candidates.isEmpty()) return emptyList()

        val currentTokens = extractTokens(current)
        val currentSeriesPrefix = extractSeriesPrefix(current.title)
        val currentEpisodeNum = extractEpisodeNumber(current.title) ?: extractEpisodeNumber(current.displayName)

        val liked = candidates.filter { it.likeState == LikeState.LIKED }
        val likedFolders = liked.groupingBy { it.folderPath }.eachCount()
        val likedTokens = liked.flatMap { extractTokens(it) }.groupingBy { it }.eachCount()

        return candidates.sortedByDescending { candidate ->
            var score = 0.0

            // Hard sink for disliked items
            when (candidate.likeState) {
                LikeState.DISLIKED -> score -= 10_000.0
                LikeState.LIKED -> score += 45.0
                LikeState.NONE -> Unit
            }

            // Same folder as current ("Channel")
            if (candidate.folderPath == current.folderPath) {
                score += 55.0
            }

            // Sequential episode / series pattern detection
            val candPrefix = extractSeriesPrefix(candidate.title)
            if (currentSeriesPrefix.isNotEmpty() && candPrefix == currentSeriesPrefix) {
                score += 38.0
                val candEp = extractEpisodeNumber(candidate.title) ?: extractEpisodeNumber(candidate.displayName)
                if (currentEpisodeNum != null && candEp != null) {
                    val diff = candEp - currentEpisodeNum
                    score += when {
                        diff == 1 -> 80.0 // Immediate next episode
                        diff in 2..3 -> 35.0
                        diff > 0 -> 15.0
                        else -> 0.0
                    }
                }
            }

            // Keyword token overlap with current video
            val candTokens = extractTokens(candidate)
            val sharedWithCurrent = currentTokens.intersect(candTokens)
            score += sharedWithCurrent.size * 18.0

            // Liked-profile affinity boost
            score += (likedFolders[candidate.folderPath] ?: 0) * 20.0
            for (token in candTokens) {
                val freq = likedTokens[token] ?: 0
                if (freq > 0) score += (10.0 * freq).coerceAtMost(30.0)
            }

            // Codec & resolution similarity
            if (candidate.codec.isNotBlank() && candidate.codec == current.codec) score += 8.0
            if (candidate.resolutionLabel.isNotBlank() && candidate.resolutionLabel == current.resolutionLabel) score += 5.0

            // Prefer unwatched or unfinished next over already finished videos
            val progress = candidate.progressFraction
            if (progress < 0.85f) score += 12.0 else score -= 8.0

            // Deterministic tie-breaker: closer timestamp / alphabetical
            score -= abs(candidate.dateAddedSec - current.dateAddedSec) / 1e10
            score
        }
    }

    fun extractTokens(item: LocalMediaItem): Set<String> {
        val raw = "${item.title} ${item.displayName.substringBeforeLast('.')} ${item.folderName}"
        return raw.lowercase()
            .split(Regex("""[^a-z0-9]+"""))
            .asSequence()
            .filter { it.length >= 3 && it !in stopWords && !it.all(Char::isDigit) }
            .toSet()
    }

    private fun extractSeriesPrefix(title: String): String {
        val cleaned = title.lowercase()
            .replace(Regex("""s\d{1,2}e\d{1,3}.*"""), "")
            .replace(Regex("""ep?\s*\d{1,3}.*"""), "")
            .replace(Regex("""\d+.*"""), "")
            .replace(Regex("""[^a-z\s]"""), " ")
            .trim()
        return if (cleaned.length >= 3) cleaned else ""
    }

    private fun extractEpisodeNumber(text: String): Int? {
        val match = episodeRegex.find(text) ?: return null
        val group = match.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: return null
        return group.toIntOrNull()
    }
}
