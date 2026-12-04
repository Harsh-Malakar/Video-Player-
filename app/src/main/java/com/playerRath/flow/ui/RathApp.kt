package com.playerRath.flow.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.playerRath.flow.RathContainer
import com.playerRath.flow.data.model.LikeState
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.data.model.MediaType
import com.playerRath.flow.data.preferences.RathSettings
import com.playerRath.flow.ui.components.FlowMiniPlayerBar
import com.playerRath.flow.ui.components.RathFloatingBottomBar
import com.playerRath.flow.ui.components.RathTab
import com.playerRath.flow.ui.screens.history.HistoryScreen
import com.playerRath.flow.ui.screens.home.HomeScreen
import com.playerRath.flow.ui.screens.music.MusicNowPlayingSheet
import com.playerRath.flow.ui.screens.music.MusicScreen
import com.playerRath.flow.ui.screens.player.VideoPlayerScreen
import com.playerRath.flow.ui.screens.search.SearchScreen
import com.playerRath.flow.ui.screens.settings.SettingsScreen
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private enum class SubScreen {
    NONE,
    SEARCH,
    SETTINGS,
}

@Composable
fun RathApp(
    container: RathContainer,
    isInPipMode: Boolean,
    onEnterPip: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    var hasPermissions by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            },
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        hasPermissions = requiredPermissions.all { perm ->
            results[perm] == true ||
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    // Request POST_NOTIFICATIONS silently if API 33+ and media permissions already granted
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    val settings by container.preferences.settings.collectAsStateWithLifecycle(initialValue = RathSettings())
    val rankedVideos by container.repository.rankedVideosFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val recentVideos by container.repository.videosFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val folders by container.repository.foldersFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val audios by container.repository.audioFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val historyItems by container.repository.historyFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val noteCounts by container.repository.noteCountsFlow.collectAsStateWithLifecycle(initialValue = emptyMap())
    val playerState by container.playbackManager.state.collectAsStateWithLifecycle()

    var isRefreshing by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(RathTab.HOME) }
    var selectedFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var activeSubScreen by rememberSaveable { mutableStateOf(SubScreen.NONE) }
    var showVideoPlayerOverlay by rememberSaveable { mutableStateOf(false) }
    var showMusicNowPlayingSheet by rememberSaveable { mutableStateOf(false) }

    val refreshLibrary: () -> Unit = {
        scope.launch {
            isRefreshing = true
            container.repository.refreshLibrary()
            isRefreshing = false
        }
    }

    LaunchedEffect(hasPermissions) {
        if (hasPermissions) {
            refreshLibrary()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Open video player overlay automatically when an external VIEW intent launches a video
    LaunchedEffect(playerState.isVideoStageVisible, playerState.currentMedia?.contentUri) {
        if (playerState.isVideoStageVisible && playerState.isVideoActive) {
            showVideoPlayerOverlay = true
        }
    }

    if (!hasPermissions) {
        PermissionGateScreen(
            onGrantClick = { permissionLauncher.launch(requiredPermissions) },
        )
        return
    }

    val currentMediaUri = playerState.currentMedia?.contentUri.orEmpty()
    val notes by remember(currentMediaUri) {
        container.repository.observeNotes(currentMediaUri)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val bookmarks by remember(currentMediaUri) {
        container.repository.observeBookmarks(currentMediaUri)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val showMiniBar = playerState.hasActiveSession && !showVideoPlayerOverlay && !isInPipMode
    val showBottomNav = activeSubScreen == SubScreen.NONE && !showVideoPlayerOverlay && !isInPipMode
    val bottomPadding = when {
        showMiniBar && showBottomNav -> 156.dp
        showBottomNav -> 90.dp
        showMiniBar -> 84.dp
        else -> 16.dp
    }

    val openVideo: (LocalMediaItem, List<LocalMediaItem>) -> Unit = { video, queue ->
        showMusicNowPlayingSheet = false
        showVideoPlayerOverlay = true
        container.playbackManager.playMedia(
            item = video,
            queue = queue,
            resumeFromLastPosition = true,
            openVideoStage = true,
        )
    }

    val playBackgroundAudioOrVideo: (LocalMediaItem, List<LocalMediaItem>) -> Unit = { media, queue ->
        container.playbackManager.playMedia(
            item = media,
            queue = queue,
            resumeFromLastPosition = true,
            openVideoStage = false,
        )
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomPadding),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            // Main Tab Content or Subscreen
            when (activeSubScreen) {
                SubScreen.SEARCH -> {
                    SearchScreen(
                        videos = rankedVideos,
                        audios = audios,
                        currentlyPlayingUri = playerState.currentMedia?.contentUri,
                        onBack = { activeSubScreen = SubScreen.NONE },
                        onVideoClick = openVideo,
                        onAudioClick = { audio, queue ->
                            playBackgroundAudioOrVideo(audio, queue)
                        },
                        onToggleLike = { item ->
                            val next = if (item.likeState == LikeState.LIKED) LikeState.NONE else LikeState.LIKED
                            scope.launch { container.repository.setLikeState(item, next) }
                        },
                    )
                }
                SubScreen.SETTINGS -> {
                    SettingsScreen(
                        settings = settings,
                        onBack = { activeSubScreen = SubScreen.NONE },
                        onSelectThemeMode = { scope.launch { container.preferences.setThemeMode(it) } },
                        onSelectThemeVariant = { scope.launch { container.preferences.setThemeVariant(it) } },
                        onSetFloatingNav = { scope.launch { container.preferences.setUseFloatingNav(it) } },
                        onSelectDecoder = { scope.launch { container.preferences.setDecoderMode(it) } },
                        onSetGpuNext = { scope.launch { container.preferences.setUseGpuNext(it) } },
                        onSetAutoplayNext = { scope.launch { container.preferences.setAutoplayNext(it) } },
                        onSetBackgroundPlay = { scope.launch { container.preferences.setBackgroundPlayOnMinimize(it) } },
                        onSetAutoPip = { scope.launch { container.preferences.setAutoPip(it) } },
                        onSetDefaultSpeed = { scope.launch { container.preferences.setDefaultSpeed(it) } },
                        onSetVolumeBoostCap = { scope.launch { container.preferences.setVolumeBoostCap(it) } },
                        onSetSubFontSize = { scope.launch { container.preferences.setSubFontSize(it) } },
                    )
                }
                SubScreen.NONE -> {
                    when (selectedTab) {
                        RathTab.HOME -> {
                            HomeScreen(
                                rankedVideos = rankedVideos,
                                recentVideos = recentVideos,
                                folders = folders,
                                noteCounts = noteCounts,
                                isRefreshing = isRefreshing,
                                bottomContentPadding = bottomPadding,
                                selectedFolderPath = selectedFolderPath,
                                onSelectFolderPath = { selectedFolderPath = it },
                                onRefresh = refreshLibrary,
                                onVideoClick = openVideo,
                                onPlayBackground = playBackgroundAudioOrVideo,
                                onToggleLike = { item ->
                                    val next = if (item.likeState == LikeState.LIKED) LikeState.NONE else LikeState.LIKED
                                    scope.launch { container.repository.setLikeState(item, next) }
                                },
                                onToggleDislike = { item ->
                                    val next = if (item.likeState == LikeState.DISLIKED) LikeState.NONE else LikeState.DISLIKED
                                    scope.launch { container.repository.setLikeState(item, next) }
                                },
                                onSearchClick = { activeSubScreen = SubScreen.SEARCH },
                                onSettingsClick = { activeSubScreen = SubScreen.SETTINGS },
                            )
                        }
                        RathTab.MUSIC -> {
                            MusicScreen(
                                tracks = audios,
                                currentlyPlayingUri = playerState.currentMedia?.contentUri,
                                isRefreshing = isRefreshing,
                                bottomContentPadding = bottomPadding,
                                onRefresh = refreshLibrary,
                                onTrackClick = { track, queue ->
                                    playBackgroundAudioOrVideo(track, queue)
                                },
                                onShuffleAll = { queue ->
                                    if (queue.isNotEmpty()) {
                                        val shuffled = queue.shuffled()
                                        playBackgroundAudioOrVideo(shuffled.first(), shuffled)
                                    }
                                },
                                onToggleLike = { track ->
                                    val next = if (track.likeState == LikeState.LIKED) LikeState.NONE else LikeState.LIKED
                                    scope.launch { container.repository.setLikeState(track, next) }
                                },
                                onSearchClick = { activeSubScreen = SubScreen.SEARCH },
                                onSettingsClick = { activeSubScreen = SubScreen.SETTINGS },
                            )
                        }
                        RathTab.HISTORY -> {
                            HistoryScreen(
                                historyItems = historyItems,
                                bottomContentPadding = bottomPadding,
                                onItemClick = { item, queue ->
                                    if (item.mediaType == MediaType.VIDEO) {
                                        openVideo(item, queue)
                                    } else {
                                        playBackgroundAudioOrVideo(item, queue)
                                    }
                                },
                                onRemoveItem = { item ->
                                    scope.launch {
                                        container.repository.clearHistoryItem(item.contentUri)
                                        val res = snackbarHostState.showSnackbar(
                                            message = "Removed from history",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Short,
                                        )
                                        if (res == SnackbarResult.ActionPerformed) {
                                            container.repository.restoreHistoryItem(item)
                                        }
                                    }
                                },
                                onClearAll = { type ->
                                    scope.launch { container.repository.clearAllHistory(type) }
                                },
                                onSettingsClick = { activeSubScreen = SubScreen.SETTINGS },
                            )
                        }
                    }
                }
            }

            // Bottom Chrome: Persistent Mini Player + 3-Tab Bottom Navigation Bar
            if (!showVideoPlayerOverlay && !isInPipMode) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .then(if (!showBottomNav) Modifier.navigationBarsPadding() else Modifier),
                ) {
                    AnimatedVisibility(
                        visible = showMiniBar,
                        enter = slideInVertically { it },
                        exit = slideOutVertically { it },
                    ) {
                        FlowMiniPlayerBar(
                            playerState = playerState,
                            progressFlow = container.playbackManager.progress,
                            onOpenPlayer = {
                                if (playerState.isVideoActive) {
                                    showVideoPlayerOverlay = true
                                } else {
                                    showMusicNowPlayingSheet = true
                                }
                            },
                            onPlayPause = { container.playbackManager.togglePlayPause() },
                            onNext = { container.playbackManager.playNext() },
                            onClose = { container.playbackManager.dismissAndStop() },
                            modifier = Modifier.padding(bottom = if (showBottomNav) 4.dp else 10.dp),
                        )
                    }

                    if (showBottomNav) {
                        RathFloatingBottomBar(
                            selectedTab = selectedTab,
                            onTabSelected = { tab ->
                                selectedTab = tab
                                activeSubScreen = SubScreen.NONE
                            },
                            useFloatingStyle = settings.useFloatingNav,
                        )
                    }
                }
            }

            // Full Video Player Screen Overlay (rendered directly without AnimatedVisibility so SurfaceView never clips or loses surfaceCreated)
            if (showVideoPlayerOverlay && playerState.currentMedia != null) {
                VideoPlayerScreen(
                    playerState = playerState,
                    allVideos = recentVideos,
                    notes = notes,
                    bookmarks = bookmarks,
                    isInPipMode = isInPipMode,
                    backgroundPlayOnMinimize = settings.backgroundPlayOnMinimize,
                    playbackManager = container.playbackManager,
                    onMinimizeToBackground = {
                        showVideoPlayerOverlay = false
                    },
                    onEnterPip = onEnterPip,
                    onFolderClick = { folderPath ->
                        showVideoPlayerOverlay = false
                        selectedTab = RathTab.HOME
                        selectedFolderPath = folderPath
                        activeSubScreen = SubScreen.NONE
                    },
                    onPlaySuggestion = openVideo,
                    onSetLikeState = { item, like ->
                        scope.launch { container.repository.setLikeState(item, like) }
                    },
                    onAddNote = { uri, ts, text ->
                        scope.launch { container.repository.addNote(uri, ts, text) }
                    },
                    onUpdateNote = { id, text ->
                        scope.launch { container.repository.updateNote(id, text) }
                    },
                    onDeleteNote = { id ->
                        scope.launch { container.repository.deleteNote(id) }
                    },
                    onAddBookmark = { uri, title, posMs ->
                        scope.launch { container.repository.addBookmark(uri, title, posMs) }
                    },
                    onDeleteBookmark = { id ->
                        scope.launch { container.repository.deleteBookmark(id) }
                    },
                )
            }
        }
    }

    if (showMusicNowPlayingSheet && playerState.currentMedia != null) {
        val currentTrack = audios.firstOrNull { it.contentUri == playerState.currentMedia?.contentUri }
            ?: playerState.currentMedia!!
        MusicNowPlayingSheet(
            playerState = playerState,
            progressFlow = container.playbackManager.progress,
            likedState = currentTrack.likeState,
            onDismiss = { showMusicNowPlayingSheet = false },
            onPlayPause = { container.playbackManager.togglePlayPause() },
            onSeekTo = { container.playbackManager.seekToSeconds(it) },
            onNext = { container.playbackManager.playNext() },
            onPrevious = { container.playbackManager.playPrevious() },
            onToggleShuffle = { container.playbackManager.toggleShuffle() },
            onCycleRepeat = { container.playbackManager.cycleRepeatMode() },
            onSpeedChange = { container.playbackManager.setSpeed(it) },
            onSleepTimer = { container.playbackManager.setSleepTimer(it) },
            onToggleLike = {
                val next = if (currentTrack.likeState == LikeState.LIKED) LikeState.NONE else LikeState.LIKED
                scope.launch { container.repository.setLikeState(currentTrack, next) }
            },
            onSelectQueueItem = { item ->
                container.playbackManager.playMedia(item, playerState.queue, resumeFromLastPosition = false, openVideoStage = false)
            },
        )
    }
}

@Composable
private fun PermissionGateScreen(
    onGrantClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp),
                )
            }
            Text(
                text = "Welcome to रथ",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "रथ is a 100% offline local video and music player powered by mpv.\n\nAllow access to your device media folders to index your local videos and songs.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onGrantClick,
                modifier = Modifier.fillMaxWidth(0.75f),
            ) {
                Text("Grant Media Access")
            }
        }
    }
}
