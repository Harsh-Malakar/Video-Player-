package com.playerRath.flow.ui.screens.music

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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.playerRath.flow.data.model.LikeState
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.ui.components.RathFilterChipRow
import com.playerRath.flow.ui.components.RathTopBar
import com.playerRath.flow.util.formatDurationSeconds

enum class MusicFilter(val label: String) {
    ALL("All Tracks"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    LIKED("Liked"),
}

@Composable
fun MusicScreen(
    tracks: List<LocalMediaItem>,
    currentlyPlayingUri: String?,
    isRefreshing: Boolean,
    bottomContentPadding: Dp,
    onRefresh: () -> Unit,
    onTrackClick: (LocalMediaItem, List<LocalMediaItem>) -> Unit,
    onShuffleAll: (List<LocalMediaItem>) -> Unit,
    onToggleLike: (LocalMediaItem) -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    var activeFilter by rememberSaveable { mutableStateOf(MusicFilter.ALL) }
    var selectedGroup by rememberSaveable { mutableStateOf<String?>(null) }

    val filteredTracks = remember(activeFilter, selectedGroup, tracks) {
        when (activeFilter) {
            MusicFilter.ALL -> tracks
            MusicFilter.LIKED -> tracks.filter { it.likeState == LikeState.LIKED }
            MusicFilter.ALBUMS -> if (selectedGroup != null) tracks.filter { it.album == selectedGroup } else tracks
            MusicFilter.ARTISTS -> if (selectedGroup != null) tracks.filter { it.artist == selectedGroup } else tracks
            MusicFilter.FOLDERS -> if (selectedGroup != null) tracks.filter { it.folderName == selectedGroup } else tracks
        }
    }

    val groupedHeaders = remember(activeFilter, tracks) {
        when (activeFilter) {
            MusicFilter.ALBUMS -> tracks.groupBy { it.album }.entries.sortedByDescending { it.value.size }
            MusicFilter.ARTISTS -> tracks.groupBy { it.artist }.entries.sortedByDescending { it.value.size }
            MusicFilter.FOLDERS -> tracks.groupBy { it.folderName }.entries.sortedByDescending { it.value.size }
            else -> emptyList()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        RathTopBar(
            title = "Music",
            showLogo = true,
            onSearchClick = onSearchClick,
            onRefreshClick = onRefresh,
            onSettingsClick = onSettingsClick,
        )

        RathFilterChipRow(
            items = MusicFilter.entries,
            selectedItem = activeFilter,
            labelOf = { it.label },
            onSelect = {
                activeFilter = it
                selectedGroup = null
            },
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (tracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No local audio files found (.mp3, .flac, .m4a, .opus).",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else if (selectedGroup == null && groupedHeaders.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 8.dp,
                        bottom = bottomContentPadding + 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(groupedHeaders, key = { it.key }) { (groupName, groupTracks) ->
                        Surface(
                            onClick = { selectedGroup = groupName },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MusicCoverArt(
                                    albumArtUri = groupTracks.firstOrNull { it.albumArtUri != null }?.albumArtUri,
                                    size = 50.dp,
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = groupName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${groupTracks.size} track${if (groupTracks.size == 1) "" else "s"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { onTrackClick(groupTracks.first(), groupTracks) },
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play group")
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding + 16.dp),
                ) {
                    if (selectedGroup != null) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = selectedGroup.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                FilledTonalButton(onClick = { selectedGroup = null }) {
                                    Text("All ${activeFilter.label}")
                                }
                            }
                        }
                    }

                    if (filteredTracks.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { onTrackClick(filteredTracks.first(), filteredTracks) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play All (${filteredTracks.size})")
                                }
                                FilledTonalButton(
                                    onClick = { onShuffleAll(filteredTracks) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle")
                                }
                            }
                        }
                    }

                    items(filteredTracks, key = { it.contentUri }, contentType = { "music_track" }) { track ->
                        val isPlayingThis = track.contentUri == currentlyPlayingUri
                        MusicTrackRow(
                            track = track,
                            isCurrent = isPlayingThis,
                            onClick = { onTrackClick(track, filteredTracks) },
                            onToggleLike = { onToggleLike(track) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MusicTrackRow(
    track: LocalMediaItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
) {
    Surface(
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.background
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.Center) {
                MusicCoverArt(albumArtUri = track.albumArtUri, size = 52.dp)
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Playing",
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (track.codec.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            Text(
                                text = track.codec,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Text(
                        text = "${track.artist} • ${track.folderName} • ${formatDurationSeconds(track.durationSeconds)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(onClick = onToggleLike) {
                Icon(
                    imageVector = if (track.likeState == LikeState.LIKED) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Like track",
                    tint = if (track.likeState == LikeState.LIKED) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun MusicCoverArt(
    albumArtUri: String?,
    size: Dp,
    cornerRadius: Dp = 12.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(size * 0.45f),
        )
        if (albumArtUri != null) {
            AsyncImage(
                model = albumArtUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
