package com.playerRath.flow.ui.screens.home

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.playerRath.flow.data.model.FolderGroup
import com.playerRath.flow.data.model.LikeState
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.ui.components.FlowStackedVideoCard
import com.playerRath.flow.ui.components.FolderChannelCard
import com.playerRath.flow.ui.components.RathFilterChipRow
import com.playerRath.flow.ui.components.RathTopBar
import com.playerRath.flow.util.shareLocalMedia

enum class HomeFilter(val label: String) {
    ALL("All"),
    FOLDERS("Folders"),
    RECENT("Recent"),
    LIKED("Liked"),
}

@Composable
fun HomeScreen(
    rankedVideos: List<LocalMediaItem>,
    recentVideos: List<LocalMediaItem>,
    folders: List<FolderGroup>,
    noteCounts: Map<String, Int>,
    isRefreshing: Boolean,
    bottomContentPadding: Dp,
    selectedFolderPath: String?,
    onSelectFolderPath: (String?) -> Unit,
    onRefresh: () -> Unit,
    onVideoClick: (LocalMediaItem, List<LocalMediaItem>) -> Unit,
    onPlayBackground: (LocalMediaItem, List<LocalMediaItem>) -> Unit,
    onToggleLike: (LocalMediaItem) -> Unit,
    onToggleDislike: (LocalMediaItem) -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val context = LocalContext.current
    var activeFilter by rememberSaveable { mutableStateOf(HomeFilter.ALL) }

    val effectiveFilter = if (selectedFolderPath != null) HomeFilter.FOLDERS else activeFilter

    val displayedVideos = remember(effectiveFilter, selectedFolderPath, rankedVideos, recentVideos) {
        when (effectiveFilter) {
            HomeFilter.ALL -> rankedVideos
            HomeFilter.RECENT -> recentVideos
            HomeFilter.LIKED -> recentVideos.filter { it.likeState == LikeState.LIKED }
            HomeFilter.FOLDERS -> {
                if (selectedFolderPath != null) {
                    recentVideos.filter { it.folderPath == selectedFolderPath }
                } else {
                    emptyList()
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        RathTopBar(
            title = "रथ",
            showLogo = true,
            onSearchClick = onSearchClick,
            onRefreshClick = onRefresh,
            onSettingsClick = onSettingsClick,
        )

        RathFilterChipRow(
            items = HomeFilter.entries,
            selectedItem = effectiveFilter,
            labelOf = { it.label },
            onSelect = { chosen ->
                activeFilter = chosen
                if (chosen != HomeFilter.FOLDERS) {
                    onSelectFolderPath(null)
                }
            },
        )

        if (effectiveFilter == HomeFilter.FOLDERS && selectedFolderPath != null) {
            val folderTitle = folders.firstOrNull { it.folderPath == selectedFolderPath }?.folderName ?: "Folder"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AssistChip(
                    onClick = { onSelectFolderPath(null) },
                    label = { Text("All Folders") },
                    leadingIcon = {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = folderTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                isRefreshing && recentVideos.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                effectiveFilter == HomeFilter.FOLDERS && selectedFolderPath == null -> {
                    if (folders.isEmpty()) {
                        EmptyVideoLibraryState(modifier = Modifier.fillMaxSize())
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 8.dp,
                                bottom = bottomContentPadding + 16.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(folders, key = { it.folderPath }, contentType = { "folder_card" }) { folder ->
                                FolderChannelCard(
                                    folder = folder,
                                    onClick = { onSelectFolderPath(folder.folderPath) },
                                )
                            }
                        }
                    }
                }

                displayedVideos.isEmpty() -> {
                    EmptyVideoLibraryState(
                        message = when (effectiveFilter) {
                            HomeFilter.LIKED -> "No liked videos yet.\nTap Like on any video to boost similar local videos!"
                            else -> "No local videos found on device storage."
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 6.dp,
                            bottom = bottomContentPadding + 16.dp,
                        ),
                    ) {
                        items(displayedVideos, key = { it.contentUri }, contentType = { "video_card" }) { video ->
                            FlowStackedVideoCard(
                                video = video,
                                noteCount = noteCounts[video.contentUri] ?: 0,
                                onClick = { onVideoClick(video, displayedVideos) },
                                onFolderClick = { folderPath ->
                                    activeFilter = HomeFilter.FOLDERS
                                    onSelectFolderPath(folderPath)
                                },
                                onLikeToggle = { onToggleLike(video) },
                                onDislikeToggle = { onToggleDislike(video) },
                                onPlayBackground = { onPlayBackground(video, displayedVideos) },
                                onShare = { shareLocalMedia(context, video) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyVideoLibraryState(
    message: String = "No local videos found on device storage.",
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Outlined.VideoLibrary,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
