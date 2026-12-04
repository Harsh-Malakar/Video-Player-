package com.playerRath.flow.player

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.LayoutInflater
import androidx.core.content.ContextCompat
import com.playerRath.flow.R
import com.playerRath.flow.data.model.AspectMode
import com.playerRath.flow.data.model.ChapterItem
import com.playerRath.flow.data.model.DecoderMode
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.data.model.MediaTechnicalInfo
import com.playerRath.flow.data.model.MediaType
import com.playerRath.flow.data.model.RepeatMode
import com.playerRath.flow.data.model.TrackInfo
import com.playerRath.flow.data.model.TrackType
import com.playerRath.flow.data.preferences.RathPreferences
import com.playerRath.flow.data.preferences.RathSettings
import com.playerRath.flow.data.repository.RathMediaRepository
import `is`.xyz.mpv.FastThumbnails
import `is`.xyz.mpv.MPVLib
import `is`.xyz.mpv.MPVNode
import `is`.xyz.mpv.Utils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class PlaybackProgress(
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
)

data class RathPlayerState(
    val currentMedia: LocalMediaItem? = null,
    val queue: List<LocalMediaItem> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = true,
    val isLoading: Boolean = false,
    val speed: Float = 1.0f,
    val mpvVolume: Int = 100,
    val audioDelaySec: Double = 0.0,
    val subDelaySec: Double = 0.0,
    val subScale: Double = 1.0,
    val decoderMode: DecoderMode = DecoderMode.HW_PLUS,
    val aspectMode: AspectMode = AspectMode.FIT,
    val videoZoom: Double = 0.0,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val currentChapterIndex: Int = -1,
    val chapters: List<ChapterItem> = emptyList(),
    val tracks: List<TrackInfo> = emptyList(),
    val techInfo: MediaTechnicalInfo = MediaTechnicalInfo(),
    val isVideoStageVisible: Boolean = false,
    val isMiniPlayerDismissed: Boolean = false,
    val sleepTimerRemainingSec: Int = 0,
    val currentArtwork: Bitmap? = null,
) {
    val hasActiveSession: Boolean get() = currentMedia != null && !isMiniPlayerDismissed
    val isVideoActive: Boolean get() = currentMedia?.mediaType == MediaType.VIDEO
    val isAudioActive: Boolean get() = currentMedia?.mediaType == MediaType.AUDIO
    val audioTracks: List<TrackInfo> get() = tracks.filter { it.type == TrackType.AUDIO }
    val subtitleTracks: List<TrackInfo> get() = tracks.filter { it.type == TrackType.SUBTITLE }
    val selectedAudioId: Int get() = audioTracks.firstOrNull { it.isSelected }?.id ?: -1
    val selectedSubId: Int get() = subtitleTracks.firstOrNull { it.isSelected }?.id ?: -1
    fun currentChapterAt(positionSec: Double): ChapterItem? =
        chapters.getOrNull(currentChapterIndex)
            ?: chapters.lastOrNull { it.startSeconds <= positionSec.toFloat() + 0.5f }
}

/**
 * Unified process-global playback engine combining REX-Player's libmpv lifecycle/track/chapter
 * core with Flow-Tube's seamless Video + Music + Mini-player + Background playback transitions.
 */
class RathPlaybackManager(
    private val appContext: Context,
    private val repository: RathMediaRepository,
    private val preferences: RathPreferences,
) : MPVLib.EventObserver {

    companion object {
        private const val TAG = "RathPlaybackManager"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val trackSelector = TrackSelector()
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _state = MutableStateFlow(RathPlayerState())
    val state: StateFlow<RathPlayerState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgress())
    val progress: StateFlow<PlaybackProgress> = _progress.asStateFlow()

    @Volatile
    private var latestSettings: RathSettings = RathSettings()

    private var activeMpvView: RathMpvView? = null
    private var assetsCopied = false
    private var isObserverRegistered = false
    private var progressSaveJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var pendingVideoLoad: Pair<String, Double>? = null
    private var lastSavedPosMs: Long = -1L
    private var eofHandledForCurrentItem = false

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (MPVLifecycleLock.isNativeInitialized) {
                    runCatching { MPVLib.setPropertyInt("volume", 40) }
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (MPVLifecycleLock.isNativeInitialized) {
                    runCatching { MPVLib.setPropertyInt("volume", _state.value.mpvVolume) }
                }
            }
        }
    }

    private var audioFocusRequest: AudioFocusRequest? = null

    init {
        scope.launch {
            preferences.settings.collect { s ->
                val firstLoad = latestSettings == RathSettings() && _state.value.currentMedia == null
                latestSettings = s
                if (firstLoad) {
                    _state.update { it.copy(decoderMode = s.decoderMode, speed = s.defaultSpeed) }
                }
            }
        }
        startProgressPersistenceLoop()
    }

    private fun ensureAssetsCopied() {
        if (assetsCopied) return
        runCatching {
            Utils.copyAssets(appContext)
            FastThumbnails.initialize(appContext)
            assetsCopied = true
        }.onFailure {
            Log.e(TAG, "Failed to copy mpv assets", it)
        }
    }

    /**
     * Ensures libmpv is initialized for headless background/audio playback when no SurfaceView
     * is currently attached.
     */
    private fun ensureHeadlessMpvReady(settings: RathSettings): RathMpvView {
        ensureAssetsCopied()
        val existing = activeMpvView
        if (MPVLifecycleLock.isNativeInitialized && existing != null) {
            runCatching { MPVLib.setPropertyString("vo", "null") }
            return existing
        }

        val view = existing ?: inflateMpvView(settings)
        activeMpvView = view
        if (!MPVLifecycleLock.isNativeInitialized) {
            view.initialSettings = settings
            view.initialize(appContext.filesDir.path, appContext.cacheDir.path)
            runCatching { MPVLib.setPropertyString("vo", "null") }
        } else {
            view.attachToExistingSession(settings.useGpuNext)
            runCatching { MPVLib.setPropertyString("vo", "null") }
        }
        registerObserverIfNeeded()
        return view
    }

    /**
     * Synchronously attaches an on-window RathMpvView from Compose AndroidView so SurfaceHolder
     * callbacks and MPVLib.attachSurface(surface) are never missed.
     */
    fun attachSurfaceView(surfaceView: RathMpvView) {
        ensureAssetsCopied()
        val settings = latestSettings
        surfaceView.isExiting = false
        surfaceView.initialSettings = settings
        activeMpvView = surfaceView

        if (!MPVLifecycleLock.isNativeInitialized) {
            surfaceView.initialize(appContext.filesDir.path, appContext.cacheDir.path)
        } else {
            surfaceView.attachToExistingSession(settings.useGpuNext)
        }
        registerObserverIfNeeded()
        _state.update { it.copy(isVideoStageVisible = true) }

        val pending = pendingVideoLoad
        val current = _state.value.currentMedia
        if (pending != null) {
            pendingVideoLoad = null
            surfaceView.loadMedia(pending.first, pending.second, forceImmediate = false)
            runCatching {
                MPVLib.setPropertyBoolean("pause", false)
                MPVLib.setPropertyDouble("speed", _state.value.speed.toDouble())
            }
            surfaceView.attachSurfaceNowIfValid()
        } else if (current != null && current.mediaType == MediaType.VIDEO) {
            val curPath = runCatching { MPVLib.getPropertyString("path") }.getOrNull()
            if (curPath.isNullOrBlank()) {
                resolvePlayablePath(current)?.let { path ->
                    surfaceView.loadMedia(path, _progress.value.positionSec, forceImmediate = false)
                }
            }
            surfaceView.attachSurfaceNowIfValid()
        }
    }

    fun onVideoStageHidden(keepPlayingInBackground: Boolean) {
        _state.update { it.copy(isVideoStageVisible = false) }
        if (!MPVLifecycleLock.isNativeInitialized) return
        if (keepPlayingInBackground && _state.value.currentMedia != null) {
            runCatching { MPVLib.setPropertyString("vo", "null") }
        } else {
            pause()
        }
    }

    private fun inflateMpvView(settings: RathSettings): RathMpvView {
        val inflater = LayoutInflater.from(appContext)
        val view = inflater.inflate(R.layout.mpv_surface, null, false) as RathMpvView
        view.initialSettings = settings
        return view
    }

    private fun registerObserverIfNeeded() {
        if (!isObserverRegistered) {
            MPVLib.addObserver(this)
            isObserverRegistered = true
        }
    }

    fun playMedia(
        item: LocalMediaItem,
        queue: List<LocalMediaItem> = listOf(item),
        resumeFromLastPosition: Boolean = true,
        openVideoStage: Boolean = item.mediaType == MediaType.VIDEO,
    ) {
        scope.launch {
            saveCurrentProgressNow()
            val settings = latestSettings
            val startSec = if (resumeFromLastPosition && item.lastPositionMs > 2_000L &&
                (item.durationMs <= 0L || item.lastPositionMs < item.durationMs - 4_000L)
            ) {
                item.lastPositionMs / 1000.0
            } else {
                0.0
            }
            eofHandledForCurrentItem = false

            val safeQueue = if (queue.any { it.contentUri == item.contentUri }) queue else listOf(item) + queue
            val idx = safeQueue.indexOfFirst { it.contentUri == item.contentUri }.coerceAtLeast(0)

            _progress.value = PlaybackProgress(
                positionSec = startSec,
                durationSec = item.durationMs / 1000.0,
            )
            _state.update {
                it.copy(
                    currentMedia = item,
                    queue = safeQueue,
                    queueIndex = idx,
                    isLoading = true,
                    isMiniPlayerDismissed = false,
                    isVideoStageVisible = openVideoStage,
                    chapters = emptyList(),
                    tracks = emptyList(),
                    currentChapterIndex = -1,
                    decoderMode = settings.decoderMode,
                )
            }

            requestAudioFocus()
            val resolved = resolvePlayablePath(item)
            if (resolved != null) {
                if (openVideoStage) {
                    val liveView = activeMpvView
                    if (MPVLifecycleLock.isNativeInitialized && liveView != null && liveView.holder.surface.isValid) {
                        pendingVideoLoad = null
                        liveView.loadMedia(resolved, startSec, forceImmediate = true)
                        runCatching {
                            MPVLib.setPropertyBoolean("pause", false)
                            MPVLib.setPropertyDouble("speed", _state.value.speed.toDouble())
                        }
                    } else {
                        // VideoPlayerScreen's AndroidView will attach synchronously and flush pendingVideoLoad
                        pendingVideoLoad = resolved to startSec
                    }
                } else {
                    pendingVideoLoad = null
                    val headlessView = ensureHeadlessMpvReady(settings)
                    headlessView.loadMedia(resolved, startSec, forceImmediate = true)
                    runCatching {
                        MPVLib.setPropertyBoolean("pause", false)
                        MPVLib.setPropertyDouble("speed", _state.value.speed.toDouble())
                    }
                }
            }

            repository.recordPlaybackStart(item)
            loadArtworkForNotification(item)
            startOrUpdateMediaService(item, isPaused = false)
        }
    }

    private fun resolvePlayablePath(item: LocalMediaItem): String? {
        val direct = item.filePath.takeIf { it.isNotBlank() && File(it).exists() && File(it).canRead() }
        if (direct != null) return direct
        return Uri.parse(item.contentUri).resolveMpvUri(appContext)
    }

    fun playExternalUri(uri: Uri, displayTitle: String) {
        val mediaItem = LocalMediaItem(
            contentUri = uri.toString(),
            mediaStoreId = -1L,
            filePath = "",
            title = displayTitle.ifBlank { uri.lastPathSegment ?: "Local Media" },
            displayName = uri.lastPathSegment ?: "Local Media",
            mediaType = MediaType.VIDEO,
            durationMs = 0L,
            sizeBytes = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            dateModifiedSec = System.currentTimeMillis() / 1000L,
            folderName = "External",
            folderPath = "External",
        )
        playMedia(mediaItem, listOf(mediaItem), resumeFromLastPosition = false, openVideoStage = true)
    }

    fun togglePlayPause() {
        if (!MPVLifecycleLock.isNativeInitialized) return
        val currentlyPaused = runCatching { MPVLib.getPropertyBoolean("pause") }.getOrNull() ?: true
        if (currentlyPaused) unpause() else pause()
    }

    fun pause() {
        if (!MPVLifecycleLock.isNativeInitialized) return
        runCatching { MPVLib.setPropertyBoolean("pause", true) }
        _state.update { it.copy(isPaused = true, isPlaying = false) }
        scope.launch { saveCurrentProgressNow() }
        _state.value.currentMedia?.let { startOrUpdateMediaService(it, isPaused = true) }
    }

    fun unpause() {
        if (!MPVLifecycleLock.isNativeInitialized) return
        requestAudioFocus()
        runCatching {
            val eof = MPVLib.getPropertyBoolean("eof-reached") == true
            if (eof) {
                MPVLib.command("seek", "0", "absolute")
            }
            MPVLib.setPropertyBoolean("pause", false)
        }
        _state.update { it.copy(isPaused = false, isPlaying = true) }
        _state.value.currentMedia?.let { startOrUpdateMediaService(it, isPaused = false) }
    }

    fun seekToSeconds(seconds: Double) {
        if (!MPVLifecycleLock.isNativeInitialized) return
        val clamped = seconds.coerceIn(0.0, _progress.value.durationSec.coerceAtLeast(0.0))
        runCatching { MPVLib.command("seek", clamped.toString(), "absolute") }
        _progress.update { it.copy(positionSec = clamped) }
    }

    fun seekBySeconds(deltaSeconds: Double, precise: Boolean = true) {
        if (!MPVLifecycleLock.isNativeInitialized) return
        val mode = if (precise) "relative+exact" else "relative+keyframes"
        runCatching { MPVLib.command("seek", deltaSeconds.toString(), mode) }
    }

    fun seekToChapter(chapterIndex: Int) {
        if (!MPVLifecycleLock.isNativeInitialized) return
        val ch = _state.value.chapters.getOrNull(chapterIndex) ?: return
        runCatching { MPVLib.setPropertyInt("chapter", chapterIndex) }
        _state.update { it.copy(currentChapterIndex = chapterIndex) }
        _progress.update { it.copy(positionSec = ch.startSeconds.toDouble()) }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        _state.update { it.copy(speed = clamped) }
        if (MPVLifecycleLock.isNativeInitialized) {
            runCatching { MPVLib.setPropertyDouble("speed", clamped.toDouble()) }
        }
    }

    fun setDecoderMode(mode: DecoderMode) {
        _state.update { it.copy(decoderMode = mode) }
        scope.launch { preferences.setDecoderMode(mode) }
        activeMpvView?.applyDecoderMode(mode)
    }

    fun setAspectMode(mode: AspectMode) {
        _state.update { it.copy(aspectMode = mode) }
        if (!MPVLifecycleLock.isNativeInitialized) return
        runCatching {
            when (mode) {
                AspectMode.FIT -> {
                    MPVLib.setPropertyString("keepaspect", "yes")
                    MPVLib.setPropertyString("video-aspect-override", "-1")
                    MPVLib.setPropertyDouble("panscan", 0.0)
                }
                AspectMode.FILL -> {
                    MPVLib.setPropertyString("keepaspect", "yes")
                    MPVLib.setPropertyString("video-aspect-override", "-1")
                    MPVLib.setPropertyDouble("panscan", 1.0)
                }
                AspectMode.STRETCH -> {
                    MPVLib.setPropertyString("video-aspect-override", "-1")
                    MPVLib.setPropertyDouble("panscan", 0.0)
                    MPVLib.setPropertyString("keepaspect", "no")
                }
                AspectMode.RATIO_16_9 -> {
                    MPVLib.setPropertyString("keepaspect", "yes")
                    MPVLib.setPropertyDouble("panscan", 0.0)
                    MPVLib.setPropertyDouble("video-aspect-override", 16.0 / 9.0)
                }
                AspectMode.RATIO_4_3 -> {
                    MPVLib.setPropertyString("keepaspect", "yes")
                    MPVLib.setPropertyDouble("panscan", 0.0)
                    MPVLib.setPropertyDouble("video-aspect-override", 4.0 / 3.0)
                }
            }
        }
    }

    fun setVideoZoom(zoom: Double) {
        val clamped = zoom.coerceIn(-0.5, 2.0)
        _state.update { it.copy(videoZoom = clamped) }
        if (MPVLifecycleLock.isNativeInitialized) {
            runCatching { MPVLib.setPropertyDouble("video-zoom", clamped) }
        }
    }

    fun selectAudioTrack(trackId: Int) {
        if (!MPVLifecycleLock.isNativeInitialized) return
        runCatching {
            if (trackId <= 0) {
                MPVLib.setPropertyString("aid", "no")
            } else {
                MPVLib.setPropertyInt("aid", trackId)
                _state.value.audioTracks.firstOrNull { it.id == trackId }?.let {
                    TrackSelector.rememberAudioTrack(it.title, it.lang)
                }
            }
        }
        refreshTrackList()
    }

    fun selectSubtitleTrack(trackId: Int) {
        if (!MPVLifecycleLock.isNativeInitialized) return
        runCatching {
            if (trackId <= 0) {
                MPVLib.setPropertyString("sid", "no")
                TrackSelector.rememberSubtitleTrack("", "", isOff = true)
            } else {
                MPVLib.setPropertyInt("sid", trackId)
                _state.value.subtitleTracks.firstOrNull { it.id == trackId }?.let {
                    TrackSelector.rememberSubtitleTrack(it.title, it.lang, isOff = false)
                }
            }
        }
        refreshTrackList()
    }

    fun addExternalSubtitle(uri: Uri) {
        if (!MPVLifecycleLock.isNativeInitialized) return
        val resolved = uri.resolveMpvUri(appContext) ?: return
        runCatching {
            MPVLib.command("sub-add", resolved, "select")
        }
    }

    fun setAudioDelay(seconds: Double) {
        val clamped = seconds.coerceIn(-10.0, 10.0)
        _state.update { it.copy(audioDelaySec = clamped) }
        if (MPVLifecycleLock.isNativeInitialized) {
            runCatching { MPVLib.setPropertyDouble("audio-delay", clamped) }
        }
    }

    fun setSubDelay(seconds: Double) {
        val clamped = seconds.coerceIn(-10.0, 10.0)
        _state.update { it.copy(subDelaySec = clamped) }
        if (MPVLifecycleLock.isNativeInitialized) {
            runCatching { MPVLib.setPropertyDouble("sub-delay", clamped) }
        }
    }

    fun setSubScale(scale: Double) {
        val clamped = scale.coerceIn(0.4, 3.0)
        _state.update { it.copy(subScale = clamped) }
        if (MPVLifecycleLock.isNativeInitialized) {
            runCatching { MPVLib.setPropertyDouble("sub-scale", clamped) }
        }
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _state.update { it.copy(repeatMode = next) }
    }

    fun playNext(): Boolean {
        val s = _state.value
        if (s.queue.isEmpty()) return false
        val nextIdx = if (s.shuffleEnabled && s.queue.size > 1) {
            val candidates = s.queue.indices.filter { it != s.queueIndex }
            candidates.random()
        } else {
            val candidate = s.queueIndex + 1
            if (candidate < s.queue.size) candidate
            else if (s.repeatMode == RepeatMode.ALL) 0
            else return false
        }
        val nextItem = s.queue[nextIdx]
        playMedia(
            item = nextItem,
            queue = s.queue,
            resumeFromLastPosition = false,
            openVideoStage = s.isVideoStageVisible && nextItem.mediaType == MediaType.VIDEO,
        )
        return true
    }

    fun playPrevious(): Boolean {
        val s = _state.value
        if (s.queue.isEmpty()) return false
        if (_progress.value.positionSec > 4.0) {
            seekToSeconds(0.0)
            return true
        }
        val prevIdx = if (s.queueIndex > 0) s.queueIndex - 1
        else if (s.repeatMode == RepeatMode.ALL) s.queue.lastIndex
        else return false
        val prevItem = s.queue[prevIdx]
        playMedia(
            item = prevItem,
            queue = s.queue,
            resumeFromLastPosition = false,
            openVideoStage = s.isVideoStageVisible && prevItem.mediaType == MediaType.VIDEO,
        )
        return true
    }

    fun updateQueue(newQueue: List<LocalMediaItem>) {
        val curUri = _state.value.currentMedia?.contentUri
        val newIdx = if (curUri != null) newQueue.indexOfFirst { it.contentUri == curUri } else -1
        _state.update { it.copy(queue = newQueue, queueIndex = newIdx) }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        val totalSec = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = totalSec) }
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (remaining <= 0) pause()
        }
    }

    fun dismissAndStop() {
        scope.launch {
            saveCurrentProgressNow()
            pause()
            _state.update {
                it.copy(
                    isMiniPlayerDismissed = true,
                    isVideoStageVisible = false,
                    currentMedia = null,
                    isPlaying = false,
                    isPaused = true,
                )
            }
            _progress.value = PlaybackProgress()
            stopMediaService()
            abandonAudioFocus()
        }
    }

    fun getVideoOutAspect(): Double? = activeMpvView?.getVideoOutAspect()

    // ==================== MPVLib.EventObserver ====================

    override fun eventProperty(property: String) = Unit

    override fun eventProperty(property: String, value: Long) {
        scope.launch {
            when (property) {
                "chapter" -> _state.update { it.copy(currentChapterIndex = value.toInt()) }
                "volume" -> _state.update { it.copy(mpvVolume = value.toInt()) }
                "video-params/w" -> _state.update {
                    it.copy(techInfo = it.techInfo.copy(width = value.toInt()))
                }
                "video-params/h" -> _state.update {
                    it.copy(techInfo = it.techInfo.copy(height = value.toInt()))
                }
            }
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        scope.launch {
            when (property) {
                "pause" -> {
                    _state.update { it.copy(isPaused = value, isPlaying = !value && it.currentMedia != null) }
                    _state.value.currentMedia?.let { startOrUpdateMediaService(it, isPaused = value) }
                }
                "eof-reached" -> {
                    if (value && !eofHandledForCurrentItem) {
                        eofHandledForCurrentItem = true
                        handleEndOfFile()
                    }
                }
            }
        }
    }

    override fun eventProperty(property: String, value: String) {
        scope.launch {
            when (property) {
                "video-codec" -> _state.update {
                    it.copy(techInfo = it.techInfo.copy(videoCodec = value))
                }
                "audio-codec-name" -> _state.update {
                    it.copy(techInfo = it.techInfo.copy(audioCodec = value))
                }
                "hwdec-current" -> _state.update {
                    it.copy(techInfo = it.techInfo.copy(hwdecCurrent = value))
                }
            }
        }
    }

    override fun eventProperty(property: String, value: Double) {
        when (property) {
            "time-pos" -> {
                val safePos = value.coerceAtLeast(0.0)
                _progress.update { it.copy(positionSec = safePos) }
            }
            "duration" -> {
                val safeDur = value.coerceAtLeast(0.0)
                _progress.update { it.copy(durationSec = safeDur) }
            }
            else -> {
                scope.launch {
                    when (property) {
                        "speed" -> _state.update { it.copy(speed = value.toFloat()) }
                        "audio-delay" -> _state.update { it.copy(audioDelaySec = value) }
                        "sub-delay" -> _state.update { it.copy(subDelaySec = value) }
                        "sub-scale" -> _state.update { it.copy(subScale = value) }
                        "container-fps" -> _state.update {
                            it.copy(techInfo = it.techInfo.copy(fps = value))
                        }
                    }
                }
            }
        }
    }

    override fun eventProperty(property: String, value: MPVNode) {
        scope.launch {
            when (property) {
                "chapter-list" -> _state.update { it.copy(chapters = parseChapterList(value)) }
                "track-list" -> _state.update { it.copy(tracks = parseTrackList(value)) }
            }
        }
    }

    override fun event(eventId: Int, data: MPVNode) {
        scope.launch {
            when (eventId) {
                MPVLib.MpvEvent.MPV_EVENT_START_FILE -> _state.update { it.copy(isLoading = true) }
                MPVLib.MpvEvent.MPV_EVENT_FILE_LOADED -> {
                    eofHandledForCurrentItem = false
                    _state.update { it.copy(isLoading = false) }
                    trackSelector.onFileLoaded()
                    refreshTrackList()
                    refreshChapterList()
                }
                MPVLib.MpvEvent.MPV_EVENT_PLAYBACK_RESTART -> _state.update { it.copy(isLoading = false) }
            }
        }
    }

    private suspend fun handleEndOfFile() {
        saveCurrentProgressNow()
        val s = _state.value
        if (s.repeatMode == RepeatMode.ONE) {
            seekToSeconds(0.0)
            unpause()
            return
        }
        if (latestSettings.autoplayNext) {
            if (!playNext()) pause()
        } else {
            pause()
        }
    }

    private fun refreshTrackList() {
        val node = runCatching { MPVLib.getPropertyNode("track-list") }.getOrNull() ?: return
        _state.update { it.copy(tracks = parseTrackList(node)) }
    }

    private fun refreshChapterList() {
        val node = runCatching { MPVLib.getPropertyNode("chapter-list") }.getOrNull() ?: return
        _state.update { it.copy(chapters = parseChapterList(node)) }
    }

    private fun parseChapterList(node: MPVNode): List<ChapterItem> {
        val arr = runCatching { node.asArray() }.getOrNull() ?: return emptyList()
        return arr.mapIndexedNotNull { idx, item ->
            val map = runCatching { item.asMap() }.getOrNull() ?: return@mapIndexedNotNull null
            val title = runCatching { map["title"]?.asString() }.getOrNull().orEmpty().ifBlank { "Chapter ${idx + 1}" }
            val start = runCatching { map["time"]?.asDouble() }.getOrNull()?.toFloat() ?: 0f
            ChapterItem(index = idx, title = title, startSeconds = start)
        }
    }

    private fun parseTrackList(node: MPVNode): List<TrackInfo> {
        val arr = runCatching { node.asArray() }.getOrNull() ?: return emptyList()
        return arr.mapNotNull { item ->
            val map = runCatching { item.asMap() }.getOrNull() ?: return@mapNotNull null
            val id = runCatching { map["id"]?.asInt()?.toInt() }.getOrNull() ?: return@mapNotNull null
            val typeStr = runCatching { map["type"]?.asString() }.getOrNull() ?: return@mapNotNull null
            val type = when (typeStr) {
                "video" -> TrackType.VIDEO
                "audio" -> TrackType.AUDIO
                "sub" -> TrackType.SUBTITLE
                else -> return@mapNotNull null
            }
            val isAlbumArt = (runCatching { map["albumart"]?.asBoolean() }.getOrNull() == true) ||
                (runCatching { map["image"]?.asBoolean() }.getOrNull() == true)
            TrackInfo(
                id = id,
                type = type,
                title = runCatching { map["title"]?.asString() }.getOrNull().orEmpty(),
                lang = runCatching { map["lang"]?.asString() }.getOrNull().orEmpty(),
                codec = runCatching { map["codec"]?.asString() }.getOrNull().orEmpty(),
                isSelected = runCatching { map["selected"]?.asBoolean() }.getOrNull() == true,
                isDefault = runCatching { map["default"]?.asBoolean() }.getOrNull() == true,
                isExternal = runCatching { map["external"]?.asBoolean() }.getOrNull() == true,
                isAlbumArt = isAlbumArt,
                channelCount = runCatching { map["demux-channel-count"]?.asInt()?.toInt() }.getOrNull() ?: 0,
                sampleRate = runCatching { map["demux-samplerate"]?.asInt()?.toInt() }.getOrNull() ?: 0,
            )
        }
    }

    private fun startProgressPersistenceLoop() {
        progressSaveJob?.cancel()
        progressSaveJob = scope.launch {
            while (isActive) {
                delay(2500L)
                val s = _state.value
                if (s.currentMedia != null && s.isPlaying) {
                    saveCurrentProgressNow()
                }
            }
        }
    }

    suspend fun saveCurrentProgressNow() {
        val s = _state.value
        val item = s.currentMedia ?: return
        val p = _progress.value
        val posMs = (p.positionSec * 1000.0).toLong().coerceAtLeast(0L)
        val durMs = (p.durationSec * 1000.0).toLong().takeIf { it > 0L } ?: item.durationMs
        if (posMs == lastSavedPosMs) return
        lastSavedPosMs = posMs
        repository.updatePlaybackProgress(item, posMs, durMs)
    }

    private fun loadArtworkForNotification(item: LocalMediaItem) {
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val path = resolvePlayablePath(item) ?: return@runCatching null
                    if (item.mediaType == MediaType.AUDIO) {
                        FastThumbnails.getEmbeddedPicture(path, 256)
                            ?: loadMediaStoreAlbumArt(item)
                    } else {
                        FastThumbnails.generate(path, 5.0, 320, true)
                    }
                }.getOrNull()
            }
            _state.update { it.copy(currentArtwork = bmp) }
            RathMediaService.artworkBitmap = bmp
            if (_state.value.currentMedia?.contentUri == item.contentUri) {
                startOrUpdateMediaService(item, _state.value.isPaused)
            }
        }
    }

    private fun loadMediaStoreAlbumArt(item: LocalMediaItem): Bitmap? {
        val artUri = item.albumArtUri ?: return null
        return runCatching {
            appContext.contentResolver.openInputStream(Uri.parse(artUri))?.use {
                android.graphics.BitmapFactory.decodeStream(it)
            }
        }.getOrNull()
    }

    private fun startOrUpdateMediaService(item: LocalMediaItem, isPaused: Boolean) {
        runCatching {
            val intent = Intent(appContext, RathMediaService::class.java).apply {
                putExtra(RathMediaService.EXTRA_TITLE, item.title)
                putExtra(RathMediaService.EXTRA_SUBTITLE, if (item.mediaType == MediaType.AUDIO) item.artist else item.folderName)
                putExtra(RathMediaService.EXTRA_PAUSED, isPaused)
            }
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    private fun stopMediaService() {
        runCatching {
            appContext.stopService(Intent(appContext, RathMediaService::class.java))
        }
    }

    private fun requestAudioFocus(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build(),
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
                .also { audioFocusRequest = it }
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusChangeListener)
        }
    }
}
