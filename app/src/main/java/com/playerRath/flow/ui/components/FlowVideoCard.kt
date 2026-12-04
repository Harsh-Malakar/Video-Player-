package com.playerRath.flow.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.playerRath.flow.VideoThumbRequest
import com.playerRath.flow.data.model.FolderGroup
import com.playerRath.flow.data.model.LikeState
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.ui.theme.LocalRathExtendedColors
import com.playerRath.flow.ui.theme.cardTitle
import com.playerRath.flow.ui.theme.cardTitleSmall
import com.playerRath.flow.util.folderAvatarColor
import com.playerRath.flow.util.formatDurationSeconds
import com.playerRath.flow.util.formatFileSize
import com.playerRath.flow.util.formatRelativeDateSec

/**
 * Flow-Tube style 16:9 Video Thumbnail with rounded corners, duration badge, optional codec badge,
 * and red watch-progress bar along the bottom edge.
 */
@Composable
fun RathVideoThumbnail(
    video: LocalMediaItem,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    showCodecBadge: Boolean = true,
) {
    val context = LocalContext.current
    val extColors = LocalRathExtendedColors.current
    val model = remember(video.contentUri) {
        ImageRequest.Builder(context)
            .data(VideoThumbRequest(video.contentUri, video.filePath))
            .memoryCacheKey("vthumb_${video.contentUri}")
            .diskCacheKey("vthumb_${video.contentUri}")
            .size(480, 270)
            .crossfade(false)
            .build()
    }

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        AsyncImage(
            model = model,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Top-start resolution/codec badge
        if (showCodecBadge && (video.resolutionLabel.isNotBlank() || video.codec.isNotBlank())) {
            val badgeText = listOf(video.resolutionLabel, video.codec)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        // Bottom-end duration badge (Flow-Tube signature pill)
        if (video.durationSeconds > 0) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
            ) {
                Text(
                    text = formatDurationSeconds(video.durationSeconds),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        // Bottom watch progress bar
        if (video.progressFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.28f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(video.progressFraction)
                        .height(3.dp)
                        .background(extColors.progressRed),
                )
            }
        }
    }
}

@Composable
fun FolderChannelAvatar(
    folderName: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val bgColor = remember(folderName) { Color(folderAvatarColor(folderName)) }
    val initial = folderName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "F"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
        )
    }
}

/**
 * Flow-Tube style stacked 16:9 Video Card for Home feed.
 */
@Composable
fun FlowStackedVideoCard(
    video: LocalMediaItem,
    onClick: () -> Unit,
    onFolderClick: ((String) -> Unit)? = null,
    onLikeToggle: (() -> Unit)? = null,
    onDislikeToggle: (() -> Unit)? = null,
    onPlayBackground: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    noteCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(bottom = 14.dp),
    ) {
        RathVideoThumbnail(
            video = video,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            FolderChannelAvatar(
                folderName = video.folderName,
                size = 40.dp,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .then(
                        if (onFolderClick != null) {
                            Modifier
                                .clip(CircleShape)
                                .clickable { onFolderClick(video.folderPath) }
                        } else Modifier,
                    ),
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(3.dp))

                val sizeText = formatFileSize(context, video.sizeBytes)
                val dateText = formatRelativeDateSec(video.dateAddedSec)
                val playsText = if (video.playCount > 0) "${video.playCount} plays" else null
                val metaParts = listOfNotNull(
                    video.folderName,
                    sizeText,
                    dateText.takeIf { it.isNotBlank() },
                    playsText,
                )
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (video.likeState != LikeState.NONE || noteCount > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (video.likeState == LikeState.LIKED) {
                            MiniStatusTag(
                                icon = Icons.Filled.ThumbUp,
                                text = "Liked",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        } else if (video.likeState == LikeState.DISLIKED) {
                            MiniStatusTag(
                                icon = Icons.Filled.ThumbDown,
                                text = "Low priority",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (noteCount > 0) {
                            MiniStatusTag(
                                icon = Icons.Outlined.StickyNote2,
                                text = "$noteCount note${if (noteCount == 1) "" else "s"}",
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    if (onPlayBackground != null) {
                        DropdownMenuItem(
                            text = { Text("Play in background") },
                            leadingIcon = { Icon(Icons.Outlined.Headphones, null) },
                            onClick = {
                                menuExpanded = false
                                onPlayBackground()
                            },
                        )
                    }
                    if (onLikeToggle != null) {
                        DropdownMenuItem(
                            text = { Text(if (video.likeState == LikeState.LIKED) "Remove Like" else "Like (Boost similar)") },
                            leadingIcon = {
                                Icon(
                                    if (video.likeState == LikeState.LIKED) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                    null,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onLikeToggle()
                            },
                        )
                    }
                    if (onDislikeToggle != null) {
                        DropdownMenuItem(
                            text = { Text(if (video.likeState == LikeState.DISLIKED) "Remove Dislike" else "Dislike (Sink in feed)") },
                            leadingIcon = {
                                Icon(
                                    if (video.likeState == LikeState.DISLIKED) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                                    null,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDislikeToggle()
                            },
                        )
                    }
                    if (onShare != null) {
                        DropdownMenuItem(
                            text = { Text("Share file") },
                            leadingIcon = { Icon(Icons.Outlined.Share, null) },
                            onClick = {
                                menuExpanded = false
                                onShare()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatusTag(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

/**
 * Compact thumbnail-left row card modeled after Flow-Tube's VideoCardRow (for Up Next / History / Search).
 */
@Composable
fun FlowCompactVideoRow(
    video: LocalMediaItem,
    onClick: () -> Unit,
    subtitleOverride: String? = null,
    isUpNextHighlighted: Boolean = false,
    trailingAction: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(modifier = Modifier.width(154.dp)) {
            RathVideoThumbnail(
                video = video,
                cornerRadius = 10.dp,
                showCodecBadge = false,
                modifier = Modifier.fillMaxWidth(),
            )
            if (isUpNextHighlighted) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = "NEXT",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.cardTitleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = video.folderName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            val defaultMeta = buildList {
                if (video.playCount > 0) add("${video.playCount} plays")
                add(formatFileSize(context, video.sizeBytes))
                val date = formatRelativeDateSec(video.dateAddedSec)
                if (date.isNotBlank()) add(date)
            }.joinToString(" • ")
            Text(
                text = subtitleOverride ?: defaultMeta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (trailingAction != null) {
            trailingAction()
        }
    }
}

@Composable
fun FolderChannelCard(
    folder: FolderGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FolderChannelAvatar(folderName = folder.folderName, size = 46.dp)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.folderName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${folder.videoCount} video${if (folder.videoCount == 1) "" else "s"} • ${formatFileSize(context, folder.totalSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
