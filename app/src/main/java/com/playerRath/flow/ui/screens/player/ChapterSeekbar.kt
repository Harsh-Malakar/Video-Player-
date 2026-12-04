package com.playerRath.flow.ui.screens.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.playerRath.flow.data.local.VideoBookmarkEntity
import com.playerRath.flow.data.model.ChapterItem
import com.playerRath.flow.player.PlaybackProgress
import com.playerRath.flow.util.formatDurationSeconds
import kotlinx.coroutines.flow.StateFlow

/**
 * REX-Player style chapter-aware seekbar with isolated progress collection so time ticks
 * only recompose the seekbar itself.
 */
@Composable
fun ChapterSeekbar(
    progressFlow: StateFlow<PlaybackProgress>,
    chapters: List<ChapterItem>,
    bookmarks: List<VideoBookmarkEntity>,
    currentChapterIndex: Int,
    onSeekToSeconds: (Double) -> Unit,
    onOpenChapters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    val safeDuration = progress.durationSec.toFloat().coerceAtLeast(1f)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubSec by remember { mutableFloatStateOf(0f) }

    val activePos = if (isScrubbing) scrubSec else progress.positionSec.toFloat().coerceIn(0f, safeDuration)
    val latestDur by rememberUpdatedState(safeDuration)
    val primaryColor = MaterialTheme.colorScheme.primary
    val bookmarkColor = MaterialTheme.colorScheme.tertiary

    val currentChapter = remember(chapters, currentChapterIndex, activePos.toInt()) {
        chapters.getOrNull(currentChapterIndex)
            ?: chapters.lastOrNull { it.startSeconds <= activePos + 0.5f }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${formatDurationSeconds(activePos.toInt())} / ${formatDurationSeconds(safeDuration.toInt())}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
                if (currentChapter != null) {
                    Surface(
                        onClick = onOpenChapters,
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "${currentChapter.title} ›",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        onSeekToSeconds((frac * latestDur).toDouble())
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            isScrubbing = true
                            val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            scrubSec = frac * latestDur
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            scrubSec = frac * latestDur
                        },
                        onDragEnd = {
                            onSeekToSeconds(scrubSec.toDouble())
                            isScrubbing = false
                        },
                        onDragCancel = {
                            isScrubbing = false
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
            ) {
                val centerY = size.height / 2f
                val w = size.width
                val trackHeight = if (isScrubbing) 5.dp.toPx() else 3.5.dp.toPx()

                drawLine(
                    color = Color.White.copy(alpha = 0.30f),
                    start = Offset(0f, centerY),
                    end = Offset(w, centerY),
                    strokeWidth = trackHeight,
                    cap = StrokeCap.Round,
                )

                val progressX = ((activePos / safeDuration).coerceIn(0f, 1f)) * w
                drawLine(
                    color = primaryColor,
                    start = Offset(0f, centerY),
                    end = Offset(progressX, centerY),
                    strokeWidth = trackHeight,
                    cap = StrokeCap.Round,
                )

                chapters.forEach { chapter ->
                    val frac = (chapter.startSeconds / safeDuration).coerceIn(0f, 1f)
                    if (frac > 0.01f && frac < 0.99f) {
                        val x = frac * w
                        drawLine(
                            color = Color.Black.copy(alpha = 0.85f),
                            start = Offset(x, centerY - trackHeight * 0.9f),
                            end = Offset(x, centerY + trackHeight * 0.9f),
                            strokeWidth = 2.5.dp.toPx(),
                        )
                    }
                }

                bookmarks.forEach { bm ->
                    val frac = ((bm.positionMs / 1000f) / safeDuration).coerceIn(0f, 1f)
                    val x = frac * w
                    drawCircle(
                        color = bookmarkColor,
                        radius = 4.dp.toPx(),
                        center = Offset(x, centerY),
                    )
                }

                drawCircle(
                    color = primaryColor,
                    radius = if (isScrubbing) 8.5.dp.toPx() else 6.5.dp.toPx(),
                    center = Offset(progressX, centerY),
                )
            }
        }
    }
}
