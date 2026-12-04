package com.playerRath.flow.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.playerRath.flow.data.local.VideoBookmarkEntity
import com.playerRath.flow.data.local.VideoNoteEntity
import com.playerRath.flow.data.model.AspectMode
import com.playerRath.flow.data.model.ChapterItem
import com.playerRath.flow.data.model.DecoderMode
import com.playerRath.flow.data.model.TrackInfo
import com.playerRath.flow.util.formatDurationMs
import com.playerRath.flow.util.formatDurationSeconds
import java.util.Locale

@Composable
fun ChaptersBookmarksSheet(
    chapters: List<ChapterItem>,
    bookmarks: List<VideoBookmarkEntity>,
    currentPositionSec: Double,
    currentChapterIndex: Int,
    onSeekToChapter: (Int) -> Unit,
    onSeekToSeconds: (Double) -> Unit,
    onAddBookmark: (String, Long) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var showBookmarkDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Chapters & Bookmarks",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                FilledTonalButton(onClick = { showBookmarkDialog = true }) {
                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pin ${formatDurationSeconds(currentPositionSec.toInt())}")
                }
            }

            Spacer(Modifier.height(12.dp))

            if (chapters.isEmpty() && bookmarks.isEmpty()) {
                Text(
                    text = "This video has no embedded chapters yet. Pin a bookmark at the current timestamp above!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (bookmarks.isNotEmpty()) {
                        item {
                            Text(
                                text = "Pinned Bookmarks",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        items(bookmarks, key = { "bm_${it.id}" }) { bm ->
                            Surface(
                                onClick = {
                                    onSeekToSeconds(bm.positionMs / 1000.0)
                                    onDismiss()
                                },
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = formatDurationMs(bm.positionMs),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = bm.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete bookmark")
                                    }
                                }
                            }
                        }
                    }

                    if (chapters.isNotEmpty()) {
                        item {
                            Text(
                                text = "Embedded Chapters (${chapters.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(chapters, key = { "ch_${it.index}" }) { ch ->
                            val isActive = ch.index == currentChapterIndex
                            Surface(
                                onClick = {
                                    onSeekToChapter(ch.index)
                                    onDismiss()
                                },
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = if (isActive) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = formatDurationSeconds(ch.startSeconds.toInt()),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = ch.title,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBookmarkDialog) {
        var title by remember { mutableStateOf("Pin at ${formatDurationSeconds(currentPositionSec.toInt())}") }
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            title = { Text("Add Bookmark") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Bookmark label") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddBookmark(title, (currentPositionSec * 1000.0).toLong())
                        showBookmarkDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedSheet(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f, 4.0f)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Playback Speed",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = String.format(Locale.US, "%.2fx", speed),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
            Slider(
                value = speed,
                onValueChange = { onSpeedChange(((it * 20).toInt() / 20f).coerceIn(0.25f, 4.0f)) },
                valueRange = 0.25f..4.0f,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEach { p ->
                    FilterChip(
                        selected = kotlin.math.abs(speed - p) < 0.02f,
                        onClick = { onSpeedChange(p) },
                        label = { Text("${p}x") },
                    )
                }
            }
        }
    }
}

@Composable
fun AudioSubtitleTracksSheet(
    audioTracks: List<TrackInfo>,
    subtitleTracks: List<TrackInfo>,
    selectedAudioId: Int,
    selectedSubId: Int,
    audioDelaySec: Double,
    subDelaySec: Double,
    subScale: Double,
    onSelectAudio: (Int) -> Unit,
    onSelectSubtitle: (Int) -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onAudioDelayChange: (Double) -> Unit,
    onSubDelayChange: (Double) -> Unit,
    onSubScaleChange: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Audio & Subtitles",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )

            Text(
                text = "Audio Tracks",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (audioTracks.isEmpty()) {
                Text("No audio tracks detected", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                audioTracks.forEach { track ->
                    TrackOptionCard(
                        title = track.displayTitle(),
                        selected = track.id == selectedAudioId,
                        onClick = { onSelectAudio(track.id) },
                    )
                }
            }

            DelayControlRow(
                label = "Audio Delay",
                valueText = String.format(Locale.US, "%+.1fs", audioDelaySec),
                onMinus = { onAudioDelayChange(audioDelaySec - 0.1) },
                onReset = { onAudioDelayChange(0.0) },
                onPlus = { onAudioDelayChange(audioDelaySec + 0.1) },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Subtitles",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                FilledTonalButton(onClick = onPickExternalSubtitle) {
                    Icon(Icons.Outlined.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Load .srt/.ass")
                }
            }

            TrackOptionCard(
                title = "Off (No subtitles)",
                selected = selectedSubId <= 0,
                onClick = { onSelectSubtitle(-1) },
            )
            subtitleTracks.forEach { track ->
                TrackOptionCard(
                    title = track.displayTitle(),
                    selected = track.id == selectedSubId,
                    onClick = { onSelectSubtitle(track.id) },
                )
            }

            DelayControlRow(
                label = "Subtitle Delay",
                valueText = String.format(Locale.US, "%+.1fs", subDelaySec),
                onMinus = { onSubDelayChange(subDelaySec - 0.1) },
                onReset = { onSubDelayChange(0.0) },
                onPlus = { onSubDelayChange(subDelaySec + 0.1) },
            )

            DelayControlRow(
                label = "Subtitle Scale",
                valueText = String.format(Locale.US, "%.2fx", subScale),
                onMinus = { onSubScaleChange(subScale - 0.1) },
                onReset = { onSubScaleChange(1.0) },
                onPlus = { onSubScaleChange(subScale + 0.1) },
            )
        }
    }
}

@Composable
private fun TrackOptionCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                ),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DelayControlRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onReset: () -> Unit,
    onPlus: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onMinus) { Text("-0.1") }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.clickable(onClick = onReset).padding(horizontal = 6.dp),
                )
                TextButton(onClick = onPlus) { Text("+0.1") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DecoderAspectSheet(
    decoderMode: DecoderMode,
    hwdecActive: String,
    aspectMode: AspectMode,
    videoZoom: Double,
    sleepTimerRemainingSec: Int,
    onSelectDecoder: (DecoderMode) -> Unit,
    onSelectAspect: (AspectMode) -> Unit,
    onResetZoom: () -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Decoder & Display (mpv)",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            if (hwdecActive.isNotBlank()) {
                Text(
                    text = "Active backend: $hwdecActive",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            DecoderMode.entries.forEach { mode ->
                val selected = mode == decoderMode
                Surface(
                    onClick = { onSelectDecoder(mode) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                            Text("hwdec=${mode.hwdecValue}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Text(
                text = "Aspect Ratio",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AspectMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == aspectMode,
                        onClick = { onSelectAspect(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }

            if (kotlin.math.abs(videoZoom) > 0.02) {
                FilledTonalButton(onClick = onResetZoom) {
                    Text(String.format(Locale.US, "Reset Zoom (%.0f%%)", (1.0 + videoZoom) * 100))
                }
            }

            Text(
                text = "Sleep Timer",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(0 to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m").forEach { (mins, label) ->
                    FilterChip(
                        selected = (mins == 0 && sleepTimerRemainingSec == 0) ||
                            (mins > 0 && sleepTimerRemainingSec in ((mins - 1) * 60 + 1)..(mins * 60)),
                        onClick = { onSetSleepTimer(mins) },
                        label = { Text(label) },
                    )
                }
            }
        }
    }
}

@Composable
fun TimestampedNotesSheet(
    notes: List<VideoNoteEntity>,
    currentPositionMs: Long,
    onAddNote: (Long, String) -> Unit,
    onUpdateNote: (Long, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onSeekToMs: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draftText by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<VideoNoteEntity?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Local Notes (${notes.size})",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "Personal timestamped annotations stored offline on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("Add note at ${formatDurationMs(currentPositionMs)}...") },
                    modifier = Modifier.weight(1f),
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                )
                Button(
                    onClick = {
                        if (draftText.isNotBlank()) {
                            onAddNote(currentPositionMs, draftText)
                            draftText = ""
                        }
                    },
                    enabled = draftText.isNotBlank(),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add note")
                }
            }

            Spacer(Modifier.height(14.dp))

            if (notes.isEmpty()) {
                Text(
                    text = "No notes yet for this video.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(notes, key = { it.id }) { note ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Surface(
                                    onClick = {
                                        onSeekToMs(note.timestampMs)
                                        onDismiss()
                                    },
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = formatDurationMs(note.timestampMs),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = note.noteText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { editingNote = note },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onDeleteNote(note.id) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingNote?.let { target ->
        var updated by remember(target.id) { mutableStateOf(target.noteText) }
        AlertDialog(
            onDismissRequest = { editingNote = null },
            title = { Text("Edit Note (${formatDurationMs(target.timestampMs)})") },
            text = {
                OutlinedTextField(
                    value = updated,
                    onValueChange = { updated = it },
                    maxLines = 4,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateNote(target.id, updated)
                        editingNote = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingNote = null }) { Text("Cancel") }
            },
        )
    }
}
