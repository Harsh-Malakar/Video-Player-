package com.playerRath.flow.ui.screens.player

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.playerRath.flow.R
import com.playerRath.flow.data.local.VideoBookmarkEntity
import com.playerRath.flow.data.local.VideoNoteEntity
import com.playerRath.flow.data.model.DecoderMode
import com.playerRath.flow.data.model.LikeState
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.data.recommend.LocalRecommendationEngine
import com.playerRath.flow.player.RathMpvView
import com.playerRath.flow.player.RathPlaybackManager
import com.playerRath.flow.player.RathPlayerState
import com.playerRath.flow.ui.components.FlowCompactVideoRow
import com.playerRath.flow.ui.components.FolderChannelAvatar
import com.playerRath.flow.util.formatDurationMs
import com.playerRath.flow.util.formatFileSize
import com.playerRath.flow.util.formatRelativeDateSec
import com.playerRath.flow.util.shareLocalMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class ActivePlayerSheet {
    NONE,
    CHAPTERS,
    SPEED,
    TRACKS,
    DECODER,
    NOTES,
}

@Composable
fun VideoPlayerScreen(
    playerState: RathPlayerState,
    allVideos: List<LocalMediaItem>,
    notes: List<VideoNoteEntity>,
    bookmarks: List<VideoBookmarkEntity>,
    isInPipMode: Boolean,
    backgroundPlayOnMinimize: Boolean,
    playbackManager: RathPlaybackManager,
    onMinimizeToBackground: () -> Unit,
    onEnterPip: () -> Unit,
    onFolderClick: (String) -> Unit,
    onPlaySuggestion: (LocalMediaItem, List<LocalMediaItem>) -> Unit,
    onSetLikeState: (LocalMediaItem, LikeState) -> Unit,
    onAddNote: (String, Long, String) -> Unit,
    onUpdateNote: (Long, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onAddBookmark: (String, String, Long) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
) {
    val currentVideo = playerState.currentMedia ?: return
    val liveVideo = remember(currentVideo.contentUri, allVideos) {
        allVideos.firstOrNull { it.contentUri == currentVideo.contentUri } ?: currentVideo
    }

    val context = LocalContext.current
    val activity = context as? Activity
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActivePlayerSheet.NONE) }
    var descriptionExpanded by rememberSaveable(liveVideo.contentUri) { mutableStateOf(false) }

    val effectiveFullscreen = isFullscreen || isLandscape || isInPipMode

    // Sync Up Next recommendation feed off the main thread whenever likes/dislikes or current video change
    val upNextVideos by produceState(initialValue = emptyList<LocalMediaItem>(), liveVideo, allVideos) {
        value = withContext(Dispatchers.Default) {
            LocalRecommendationEngine.rankUpNext(liveVideo, allVideos)
        }
    }
    LaunchedEffect(upNextVideos, liveVideo.contentUri) {
        playbackManager.updateQueue(listOf(liveVideo) + upNextVideos)
    }

    // Auto-hide OSD controls after 3.5 seconds while playing
    LaunchedEffect(controlsVisible, playerState.isPaused, activeSheet, isLocked) {
        if (controlsVisible && !playerState.isPaused && activeSheet == ActivePlayerSheet.NONE) {
            delay(3500L)
            controlsVisible = false
        }
    }

    // Manage system bars for fullscreen
    DisposableEffect(effectiveFullscreen, activity) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (effectiveFullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val w = activity?.window
            if (w != null && !effectiveFullscreen) {
                WindowCompat.getInsetsController(w, w.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val exitFullscreenOrMinimize = {
        if (isFullscreen || isLandscape) {
            isFullscreen = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            playbackManager.onVideoStageHidden(keepPlayingInBackground = backgroundPlayOnMinimize)
            onMinimizeToBackground()
        }
    }

    BackHandler(enabled = !isInPipMode) {
        exitFullscreenOrMinimize()
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            playbackManager.addExternalSubtitle(uri)
        }
    }

    val folderVideoCount = remember(liveVideo.folderPath, allVideos) {
        allVideos.count { it.folderPath == liveVideo.folderPath }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (effectiveFullscreen) Color.Black else MaterialTheme.colorScheme.background),
    ) {
        // ==================== TOP HALF: EMBEDDED / FULLSCREEN MPV PLAYER ====================
        Box(
            modifier = if (effectiveFullscreen) {
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            } else {
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .aspectRatio(16f / 9f)
            },
        ) {
            AndroidView(
                factory = { ctx ->
                    val view = LayoutInflater.from(ctx).inflate(R.layout.mpv_surface, null, false) as RathMpvView
                    playbackManager.attachSurfaceView(view)
                    view
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (!isInPipMode) {
                PlayerGestureOverlay(
                    isLocked = isLocked,
                    getPositionSec = { playbackManager.progress.value.positionSec },
                    getDurationSec = { playbackManager.progress.value.durationSec },
                    currentSpeed = playerState.speed,
                    currentZoom = playerState.videoZoom,
                    onToggleControls = { controlsVisible = !controlsVisible },
                    onTogglePlayPause = { playbackManager.togglePlayPause() },
                    onSeekBy = { delta -> playbackManager.seekBySeconds(delta) },
                    onSeekTo = { target -> playbackManager.seekToSeconds(target) },
                    onSpeedChange = { spd -> playbackManager.setSpeed(spd) },
                    onZoomChange = { zoom -> playbackManager.setVideoZoom(zoom) },
                )

                if (playerState.isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                // Locked Controls Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = controlsVisible && isLocked,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                ) {
                    FilledTonalButton(onClick = { isLocked = false }) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Unlock Controls")
                    }
                }

                // Full REX-Player OSD Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = controlsVisible && !isLocked,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.65f),
                                    0.35f to Color.Transparent,
                                    0.65f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.78f),
                                ),
                            ),
                    ) {
                        // Top OSD Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = exitFullscreenOrMinimize) {
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Minimize",
                                    tint = Color.White,
                                )
                            }

                            Text(
                                text = liveVideo.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier
                                    .weight(1f)
                                    .basicMarquee(),
                            )

                            // HW / SW quick toggle badge
                            Surface(
                                onClick = {
                                    val next = when (playerState.decoderMode) {
                                        DecoderMode.HW_PLUS -> DecoderMode.SW
                                        DecoderMode.HW -> DecoderMode.SW
                                        DecoderMode.SW -> DecoderMode.HW_PLUS
                                    }
                                    playbackManager.setDecoderMode(next)
                                },
                                color = Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = playerState.decoderMode.badge,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }

                            IconButton(onClick = { activeSheet = ActivePlayerSheet.SPEED }) {
                                Icon(Icons.Outlined.Speed, contentDescription = "Speed", tint = Color.White)
                            }
                            IconButton(onClick = { activeSheet = ActivePlayerSheet.TRACKS }) {
                                Icon(Icons.Outlined.Audiotrack, contentDescription = "Audio & Subtitles", tint = Color.White)
                            }
                            IconButton(onClick = onEnterPip) {
                                Icon(Icons.Filled.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White)
                            }
                            IconButton(onClick = { activeSheet = ActivePlayerSheet.DECODER }) {
                                Icon(Icons.Outlined.Tune, contentDescription = "Decoder & Aspect", tint = Color.White)
                            }
                        }

                        // Center Transport Controls
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(26.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { playbackManager.playPrevious() },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.42f)),
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(28.dp))
                            }

                            IconButton(
                                onClick = { playbackManager.togglePlayPause() },
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f)),
                            ) {
                                Icon(
                                    imageVector = if (playerState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = if (playerState.isPaused) "Play" else "Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp),
                                )
                            }

                            IconButton(
                                onClick = { playbackManager.playNext() },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.42f)),
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                        }

                        // Bottom OSD Seekbar + Chapters + Lock + Fullscreen
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            ChapterSeekbar(
                                progressFlow = playbackManager.progress,
                                chapters = playerState.chapters,
                                bookmarks = bookmarks,
                                currentChapterIndex = playerState.currentChapterIndex,
                                onSeekToSeconds = { playbackManager.seekToSeconds(it) },
                                onOpenChapters = { activeSheet = ActivePlayerSheet.CHAPTERS },
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { activeSheet = ActivePlayerSheet.CHAPTERS },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.Outlined.Bookmarks, contentDescription = "Chapters", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                    if (playerState.speed != 1.0f) {
                                        Text(
                                            text = String.format(Locale.US, "%.2gx", playerState.speed),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clickable { activeSheet = ActivePlayerSheet.SPEED }
                                                .padding(horizontal = 6.dp),
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { isLocked = true },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.Filled.Lock, contentDescription = "Lock controls", tint = Color.White, modifier = Modifier.size(19.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            isFullscreen = !isFullscreen
                                            activity?.requestedOrientation = if (isFullscreen) {
                                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                            } else {
                                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                            }
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (effectiveFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                            contentDescription = "Fullscreen",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ==================== BOTTOM HALF: FLOW-TUBE METADATA, ACTIONS & UP NEXT ====================
        if (!effectiveFullscreen) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                // 1. Video Title + Stats + Expandable Description/Technical Info
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = liveVideo.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = if (descriptionExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.combinedClickable(
                                onClick = { descriptionExpanded = !descriptionExpanded },
                                onLongClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Title", liveVideo.title))
                                    Toast.makeText(context, "Title copied", Toast.LENGTH_SHORT).show()
                                },
                            ),
                        )

                        Spacer(Modifier.height(6.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { descriptionExpanded = !descriptionExpanded },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val res = playerState.techInfo.height.takeIf { it > 0 }?.let { "${it}p" }
                                ?: liveVideo.resolutionLabel
                            val codec = playerState.techInfo.videoCodec.ifBlank { liveVideo.codec }.uppercase()
                            val metaSummary = listOfNotNull(
                                res.takeIf { it.isNotBlank() },
                                codec.takeIf { it.isNotBlank() },
                                formatFileSize(context, liveVideo.sizeBytes),
                                "${liveVideo.playCount.coerceAtLeast(1)} play${if (liveVideo.playCount <= 1) "" else "s"}",
                                formatRelativeDateSec(liveVideo.dateAddedSec).takeIf { it.isNotBlank() },
                            ).joinToString(" • ")

                            Text(
                                text = metaSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (descriptionExpanded) "less" else "...more",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                // 2. Parent Folder Row ("Channel Name" with Avatar)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                playbackManager.onVideoStageHidden(keepPlayingInBackground = backgroundPlayOnMinimize)
                                onFolderClick(liveVideo.folderPath)
                            }
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FolderChannelAvatar(folderName = liveVideo.folderName, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = liveVideo.folderName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$folderVideoCount local video${if (folderVideoCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                playbackManager.onVideoStageHidden(keepPlayingInBackground = backgroundPlayOnMinimize)
                                onFolderClick(liveVideo.folderPath)
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text("Open Folder", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // 3. Horizontal Pill-Button Action Row (Flow-Tube style)
                item {
                    Spacer(Modifier.height(6.dp))
                    PlayerPillActionRow(
                        likeState = liveVideo.likeState,
                        noteCount = notes.size,
                        chapterCount = playerState.chapters.size + bookmarks.size,
                        onLikeClick = {
                            val next = if (liveVideo.likeState == LikeState.LIKED) LikeState.NONE else LikeState.LIKED
                            onSetLikeState(liveVideo, next)
                        },
                        onDislikeClick = {
                            val next = if (liveVideo.likeState == LikeState.DISLIKED) LikeState.NONE else LikeState.DISLIKED
                            onSetLikeState(liveVideo, next)
                        },
                        onNotesClick = { activeSheet = ActivePlayerSheet.NOTES },
                        onChaptersClick = { activeSheet = ActivePlayerSheet.CHAPTERS },
                        onBackgroundClick = {
                            playbackManager.onVideoStageHidden(keepPlayingInBackground = true)
                            onMinimizeToBackground()
                        },
                        onShareClick = { shareLocalMedia(context, liveVideo) },
                    )
                }

                // 4. Collapsible Metadata / Description Card
                item {
                    CollapsibleMetadataCard(
                        video = liveVideo,
                        playerState = playerState,
                        notes = notes,
                        expanded = descriptionExpanded,
                        onToggleExpand = { descriptionExpanded = !descriptionExpanded },
                        onOpenNotes = { activeSheet = ActivePlayerSheet.NOTES },
                        onSeekToNoteMs = { ms -> playbackManager.seekToSeconds(ms / 1000.0) },
                    )
                }

                // 5. Horizontal Divider + "Up Next" Local Suggestions
                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Text(
                        text = "Up Next",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }

                if (upNextVideos.isEmpty()) {
                    item {
                        Text(
                            text = "No other local videos in your library.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                } else {
                    itemsIndexed(upNextVideos, key = { _, item -> item.contentUri }) { index, suggested ->
                        FlowCompactVideoRow(
                            video = suggested,
                            isUpNextHighlighted = index == 0,
                            onClick = { onPlaySuggestion(suggested, listOf(suggested) + upNextVideos.filter { it.contentUri != suggested.contentUri }) },
                        )
                    }
                }
            }
        }
    }

    // ==================== PLAYER SHEETS ====================
    when (activeSheet) {
        ActivePlayerSheet.CHAPTERS -> {
            ChaptersBookmarksSheet(
                chapters = playerState.chapters,
                bookmarks = bookmarks,
                currentPositionSec = playbackManager.progress.value.positionSec,
                currentChapterIndex = playerState.currentChapterIndex,
                onSeekToChapter = { playbackManager.seekToChapter(it) },
                onSeekToSeconds = { playbackManager.seekToSeconds(it) },
                onAddBookmark = { title, posMs -> onAddBookmark(liveVideo.contentUri, title, posMs) },
                onDeleteBookmark = onDeleteBookmark,
                onDismiss = { activeSheet = ActivePlayerSheet.NONE },
            )
        }
        ActivePlayerSheet.SPEED -> {
            PlaybackSpeedSheet(
                speed = playerState.speed,
                onSpeedChange = { playbackManager.setSpeed(it) },
                onDismiss = { activeSheet = ActivePlayerSheet.NONE },
            )
        }
        ActivePlayerSheet.TRACKS -> {
            AudioSubtitleTracksSheet(
                audioTracks = playerState.audioTracks,
                subtitleTracks = playerState.subtitleTracks,
                selectedAudioId = playerState.selectedAudioId,
                selectedSubId = playerState.selectedSubId,
                audioDelaySec = playerState.audioDelaySec,
                subDelaySec = playerState.subDelaySec,
                subScale = playerState.subScale,
                onSelectAudio = { playbackManager.selectAudioTrack(it) },
                onSelectSubtitle = { playbackManager.selectSubtitleTrack(it) },
                onPickExternalSubtitle = { subtitlePicker.launch(arrayOf("*/*")) },
                onAudioDelayChange = { playbackManager.setAudioDelay(it) },
                onSubDelayChange = { playbackManager.setSubDelay(it) },
                onSubScaleChange = { playbackManager.setSubScale(it) },
                onDismiss = { activeSheet = ActivePlayerSheet.NONE },
            )
        }
        ActivePlayerSheet.DECODER -> {
            DecoderAspectSheet(
                decoderMode = playerState.decoderMode,
                hwdecActive = playerState.techInfo.hwdecCurrent,
                aspectMode = playerState.aspectMode,
                videoZoom = playerState.videoZoom,
                sleepTimerRemainingSec = playerState.sleepTimerRemainingSec,
                onSelectDecoder = { playbackManager.setDecoderMode(it) },
                onSelectAspect = { playbackManager.setAspectMode(it) },
                onResetZoom = { playbackManager.setVideoZoom(0.0) },
                onSetSleepTimer = { playbackManager.setSleepTimer(it) },
                onDismiss = { activeSheet = ActivePlayerSheet.NONE },
            )
        }
        ActivePlayerSheet.NOTES -> {
            TimestampedNotesSheet(
                notes = notes,
                currentPositionMs = (playbackManager.progress.value.positionSec * 1000.0).toLong(),
                onAddNote = { ts, txt -> onAddNote(liveVideo.contentUri, ts, txt) },
                onUpdateNote = onUpdateNote,
                onDeleteNote = onDeleteNote,
                onSeekToMs = { ms -> playbackManager.seekToSeconds(ms / 1000.0) },
                onDismiss = { activeSheet = ActivePlayerSheet.NONE },
            )
        }
        ActivePlayerSheet.NONE -> Unit
    }
}

@Composable
private fun PlayerPillActionRow(
    likeState: LikeState,
    noteCount: Int,
    chapterCount: Int,
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit,
    onNotesClick: () -> Unit,
    onChaptersClick: () -> Unit,
    onBackgroundClick: () -> Unit,
    onShareClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val liked = likeState == LikeState.LIKED
    val disliked = likeState == LikeState.DISLIKED

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Connected Like / Dislike pill (Flow-Tube exact Material 3 Expressive pattern)
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToggleButton(
                    checked = liked,
                    onCheckedChange = {
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        onLikeClick()
                    },
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = "Like",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (liked) "Liked" else "Like", style = MaterialTheme.typography.labelLarge)
                }

                ToggleButton(
                    checked = disliked,
                    onCheckedChange = {
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        onDislikeClick()
                    },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = if (disliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                        contentDescription = "Dislike",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Local Notes ("Comments") pill
        item {
            ActionPill(
                icon = if (noteCount > 0) Icons.Filled.StickyNote2 else Icons.Outlined.StickyNote2,
                label = if (noteCount > 0) "Notes ($noteCount)" else "Notes",
                highlighted = noteCount > 0,
                onClick = onNotesClick,
            )
        }

        // Chapters pill
        item {
            ActionPill(
                icon = Icons.Outlined.Bookmarks,
                label = if (chapterCount > 0) "Chapters ($chapterCount)" else "Chapters",
                highlighted = chapterCount > 0,
                onClick = onChaptersClick,
            )
        }

        // Background audio pill
        item {
            ActionPill(
                icon = Icons.Outlined.Headphones,
                label = "Background",
                onClick = onBackgroundClick,
            )
        }

        // Native Share pill
        item {
            ActionPill(
                icon = Icons.Outlined.Share,
                label = "Share",
                onClick = onShareClick,
            )
        }
    }
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun CollapsibleMetadataCard(
    video: LocalMediaItem,
    playerState: RathPlayerState,
    notes: List<VideoNoteEntity>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenNotes: () -> Unit,
    onSeekToNoteMs: (Long) -> Unit,
) {
    val context = LocalContext.current
    Surface(
        onClick = onToggleExpand,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .animateContentSize(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (expanded) "File Details & Local Notes" else "Media details • ${video.filePath.ifBlank { video.displayName }}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                )
            }

            if (expanded) {
                Spacer(Modifier.height(10.dp))
                val tech = playerState.techInfo
                val resText = if (tech.width > 0 && tech.height > 0) "${tech.width} × ${tech.height}"
                else if (video.width > 0 && video.height > 0) "${video.width} × ${video.height}"
                else "Unknown"
                val fpsText = if (tech.fps > 1.0) String.format(Locale.US, "%.2f fps", tech.fps) else ""

                DetailLine("File", video.displayName)
                DetailLine("Path", video.filePath.ifBlank { video.contentUri })
                DetailLine("Resolution", listOf(resText, fpsText).filter { it.isNotBlank() }.joinToString(" @ "))
                DetailLine("Video Codec", tech.videoCodec.ifBlank { video.codec }.uppercase())
                if (tech.audioCodec.isNotBlank()) DetailLine("Audio Codec", tech.audioCodec.uppercase())
                DetailLine("Decoder", tech.hwdecCurrent.ifBlank { playerState.decoderMode.label })
                DetailLine("Size", formatFileSize(context, video.sizeBytes))

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Personal Notes (${notes.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Manage Notes",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(onClick = onOpenNotes),
                    )
                }
                if (notes.isEmpty()) {
                    Text(
                        text = "No notes pinned yet. Tap Notes above to add timestamped annotations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    notes.take(3).forEach { note ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeekToNoteMs(note.timestampMs) }
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatDurationMs(note.timestampMs),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = note.noteText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    if (value.isBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(92.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
