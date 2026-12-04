package com.playerRath.flow.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.data.model.MediaType
import com.playerRath.flow.ui.components.FlowCompactVideoRow
import com.playerRath.flow.ui.components.RathFilterChipRow
import com.playerRath.flow.ui.components.RathTopBar
import com.playerRath.flow.ui.screens.music.MusicCoverArt
import com.playerRath.flow.util.formatDurationMs
import com.playerRath.flow.util.formatDurationSeconds
import com.playerRath.flow.util.formatRelativeTimestampMs

enum class HistoryFilter(val label: String) {
    ALL("All"),
    VIDEO("Videos"),
    AUDIO("Music"),
}

@Composable
fun HistoryScreen(
    historyItems: List<LocalMediaItem>,
    bottomContentPadding: Dp,
    onItemClick: (LocalMediaItem, List<LocalMediaItem>) -> Unit,
    onRemoveItem: (LocalMediaItem) -> Unit,
    onClearAll: (MediaType?) -> Unit,
    onSettingsClick: () -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmClearDialog by remember { mutableStateOf(false) }

    val displayed = remember(historyItems, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        historyItems.filter { item ->
            val typeOk = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.VIDEO -> item.mediaType == MediaType.VIDEO
                HistoryFilter.AUDIO -> item.mediaType == MediaType.AUDIO
            }
            val queryOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.folderName.lowercase().contains(q) ||
                item.artist.lowercase().contains(q)
            typeOk && queryOk
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        RathTopBar(
            title = "History",
            showLogo = true,
            onSettingsClick = onSettingsClick,
            extraActions = {
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        enabled = historyItems.isNotEmpty(),
                    ) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "History options")
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Clear all history") },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                            onClick = {
                                menuOpen = false
                                confirmClearDialog = true
                            },
                        )
                    }
                }
            },
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search watch & listen history") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )

        RathFilterChipRow(
            items = HistoryFilter.entries,
            selectedItem = filter,
            labelOf = { it.label },
            onSelect = { filter = it },
        )

        if (displayed.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (historyItems.isEmpty()) {
                            "Your local playback history is empty.\nVideos and songs you play will appear here with resume support."
                        } else {
                            "No matching items in history."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = bottomContentPadding + 16.dp),
            ) {
                items(displayed, key = { it.contentUri }, contentType = { it.mediaType.name }) { item ->
                    val resumeHint = buildString {
                        if (item.lastPositionMs > 2000L) {
                            append("Resume ${formatDurationMs(item.lastPositionMs)}")
                        } else {
                            append("${item.playCount.coerceAtLeast(1)} play${if (item.playCount == 1) "" else "s"}")
                        }
                        val whenPlayed = formatRelativeTimestampMs(item.lastPlayedAt)
                        if (whenPlayed.isNotBlank()) {
                            append(" • $whenPlayed")
                        }
                    }

                    if (item.mediaType == MediaType.VIDEO) {
                        FlowCompactVideoRow(
                            video = item,
                            subtitleOverride = resumeHint,
                            onClick = { onItemClick(item, displayed.filter { it.mediaType == MediaType.VIDEO }) },
                            trailingAction = {
                                IconButton(onClick = { onRemoveItem(item) }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove from history",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                        )
                    } else {
                        AudioHistoryRow(
                            item = item,
                            subtitle = "${item.artist} • $resumeHint",
                            onClick = { onItemClick(item, displayed.filter { it.mediaType == MediaType.AUDIO }) },
                            onRemove = { onRemoveItem(item) },
                        )
                    }
                }
            }
        }
    }

    if (confirmClearDialog) {
        AlertDialog(
            onDismissRequest = { confirmClearDialog = false },
            title = { Text("Clear playback history?") },
            text = { Text("This clears saved resume positions and timestamps. Your likes and notes stay intact.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearDialog = false
                        onClearAll(
                            when (filter) {
                                HistoryFilter.VIDEO -> MediaType.VIDEO
                                HistoryFilter.AUDIO -> MediaType.AUDIO
                                HistoryFilter.ALL -> null
                            },
                        )
                    },
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun AudioHistoryRow(
    item: LocalMediaItem,
    subtitle: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MusicCoverArt(albumArtUri = item.albumArtUri, size = 54.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$subtitle • ${formatDurationSeconds(item.durationSeconds)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
            }
        }
        if (item.progressFraction > 0.01f) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(item.progressFraction)
                        .height(2.5.dp)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}
