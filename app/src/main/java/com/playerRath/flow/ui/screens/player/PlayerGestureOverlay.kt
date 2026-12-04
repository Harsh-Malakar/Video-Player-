package com.playerRath.flow.ui.screens.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.playerRath.flow.util.formatDurationSeconds
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private enum class DragAxis { NONE, BRIGHTNESS, VOLUME, SEEK, ZOOM }

@Composable
fun PlayerGestureOverlay(
    isLocked: Boolean,
    getPositionSec: () -> Double,
    getDurationSec: () -> Double,
    currentSpeed: Float,
    currentZoom: Double,
    onToggleControls: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBy: (Double) -> Unit,
    onSeekTo: (Double) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onZoomChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxSystemVol = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val haptics = LocalHapticFeedback.current

    val latestSpeed by rememberUpdatedState(currentSpeed)
    val latestZoom by rememberUpdatedState(currentZoom)
    val latestLocked by rememberUpdatedState(isLocked)

    var osdType by remember { mutableStateOf(DragAxis.NONE) }
    var brightnessFraction by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0f..1f }
                ?: runCatching {
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
                }.getOrDefault(0.5f),
        )
    }
    var volumeFraction by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxSystemVol,
        )
    }
    var horizontalSeekTargetSec by remember { mutableFloatStateOf(0f) }
    var horizontalSeekDeltaSec by remember { mutableIntStateOf(0) }
    var doubleTapDelta by remember { mutableIntStateOf(0) }
    var doubleTapIsForward by remember { mutableStateOf(true) }
    var longPressBoostActive by remember { mutableStateOf(false) }
    var zoomPreview by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(doubleTapDelta) {
        if (doubleTapDelta != 0) {
            delay(850L)
            doubleTapDelta = 0
        }
    }

    LaunchedEffect(osdType) {
        if (osdType != DragAxis.NONE) {
            // Keep visible while dragging; cleared on pointer release
        }
    }

    var lastTapTimeMs by remember { mutableStateOf(0L) }
    var lastTapX by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (latestLocked) {
                            // When locked, single tap toggles controls (showing unlock pill)
                            val startPos = down.position
                            var moved = false
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.all { !it.pressed }) break
                                val change = event.changes.firstOrNull()
                                if (change != null && (change.position - startPos).getDistance() > 24f) {
                                    moved = true
                                }
                            }
                            if (!moved) onToggleControls()
                            return@awaitEachGesture
                        }

                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val height = size.height.toFloat().coerceAtLeast(1f)
                        val downX = down.position.x
                        val downY = down.position.y
                        val startTime = System.currentTimeMillis()
                        var axis = DragAxis.NONE
                        var movedBeyondSlop = false
                        var speedBeforeHold = latestSpeed
                        var startBrightness = brightnessFraction
                        var startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxSystemVol
                        var startPosSec = getPositionSec()
                        var startZoom = latestZoom

                        val longPressJob = launch {
                            delay(420L)
                            if (!movedBeyondSlop && axis == DragAxis.NONE) {
                                speedBeforeHold = latestSpeed
                                longPressBoostActive = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSpeedChange(2.0f)
                            }
                        }

                        var singleTapCheckJob: kotlinx.coroutines.Job? = null

                        while (true) {
                            val event = awaitPointerEvent()
                            val activeChanges = event.changes.filter { it.pressed }
                            if (activeChanges.isEmpty()) break

                            if (activeChanges.size >= 2) {
                                movedBeyondSlop = true
                                longPressJob.cancel()
                                if (axis == DragAxis.NONE || axis == DragAxis.ZOOM) {
                                    axis = DragAxis.ZOOM
                                    val zoomFactor = event.calculateZoom()
                                    if (abs(zoomFactor - 1f) > 0.005f && event.calculateCentroidSize(useCurrent = false) > 0f) {
                                        val delta = (zoomFactor - 1f) * 1.2
                                        startZoom = (startZoom + delta).coerceIn(-0.4, 2.0)
                                        onZoomChange(startZoom)
                                        zoomPreview = startZoom.toFloat()
                                        osdType = DragAxis.ZOOM
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                                continue
                            }

                            val change = activeChanges.first()
                            val dx = change.position.x - downX
                            val dy = change.position.y - downY

                            if (!movedBeyondSlop && (abs(dx) > 22f || abs(dy) > 22f)) {
                                movedBeyondSlop = true
                                longPressJob.cancel()
                                if (!longPressBoostActive) {
                                    axis = if (abs(dx) > abs(dy) * 1.2f) {
                                        DragAxis.SEEK
                                    } else if (downX < width * 0.5f) {
                                        DragAxis.BRIGHTNESS
                                    } else {
                                        DragAxis.VOLUME
                                    }
                                }
                            }

                            when (axis) {
                                DragAxis.BRIGHTNESS -> {
                                    val delta = -dy / (height * 0.75f)
                                    val target = (startBrightness + delta).coerceIn(0.01f, 1.0f)
                                    brightnessFraction = target
                                    activity?.window?.let { win ->
                                        val lp = win.attributes
                                        lp.screenBrightness = target
                                        win.attributes = lp
                                    }
                                    osdType = DragAxis.BRIGHTNESS
                                    change.consume()
                                }
                                DragAxis.VOLUME -> {
                                    val delta = -dy / (height * 0.75f)
                                    val target = (startVolume + delta).coerceIn(0f, 1f)
                                    volumeFraction = target
                                    val targetStep = (target * maxSystemVol).toInt().coerceIn(0, maxSystemVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                                    osdType = DragAxis.VOLUME
                                    change.consume()
                                }
                                DragAxis.SEEK -> {
                                    val dur = getDurationSec()
                                    if (dur > 1.0) {
                                        val deltaSec = (dx / width) * 90.0
                                        val target = (startPosSec + deltaSec).coerceIn(0.0, dur)
                                        horizontalSeekTargetSec = target.toFloat()
                                        horizontalSeekDeltaSec = (target - startPosSec).toInt()
                                        osdType = DragAxis.SEEK
                                    }
                                    change.consume()
                                }
                                else -> Unit
                            }
                        }

                        longPressJob.cancel()

                        if (longPressBoostActive) {
                            longPressBoostActive = false
                            onSpeedChange(speedBeforeHold)
                        } else if (axis == DragAxis.SEEK) {
                            onSeekTo(horizontalSeekTargetSec.toDouble())
                            osdType = DragAxis.NONE
                        } else if (axis != DragAxis.NONE) {
                            osdType = DragAxis.NONE
                        } else if (!movedBeyondSlop && (System.currentTimeMillis() - startTime) < 350L) {
                            val now = System.currentTimeMillis()
                            val isDoubleTap = (now - lastTapTimeMs) < 280L && abs(downX - lastTapX) < width * 0.35f
                            if (isDoubleTap) {
                                singleTapCheckJob?.cancel()
                                lastTapTimeMs = 0L
                                val ratio = downX / width
                                when {
                                    ratio < 0.34f -> {
                                        onSeekBy(-10.0)
                                        doubleTapIsForward = false
                                        doubleTapDelta = if (!doubleTapIsForward) doubleTapDelta - 10 else -10
                                    }
                                    ratio > 0.66f -> {
                                        onSeekBy(10.0)
                                        doubleTapIsForward = true
                                        doubleTapDelta = if (doubleTapIsForward) doubleTapDelta + 10 else 10
                                    }
                                    else -> {
                                        onTogglePlayPause()
                                    }
                                }
                            } else {
                                lastTapTimeMs = now
                                lastTapX = downX
                                singleTapCheckJob = launch {
                                    delay(260L)
                                    if (lastTapTimeMs == now) {
                                        onToggleControls()
                                    }
                                }
                            }
                        }
                    }
                }
            },
    ) {
        // Long-press 2x Speed Indicator
        AnimatedVisibility(
            visible = longPressBoostActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp),
        ) {
            OsdPill {
                Icon(Icons.Rounded.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("2.0x Speed", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }

        // Double-tap seek indicator
        AnimatedVisibility(
            visible = doubleTapDelta != 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (doubleTapDelta < 0) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 28.dp),
        ) {
            OsdPill {
                Icon(
                    imageVector = if (doubleTapDelta < 0) Icons.Rounded.FastRewind else Icons.Rounded.FastForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (doubleTapDelta < 0) "${doubleTapDelta}s" else "+${doubleTapDelta}s",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }

        // Brightness / Volume / Seek / Zoom OSD
        AnimatedVisibility(
            visible = osdType != DragAxis.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            when (osdType) {
                DragAxis.BRIGHTNESS -> {
                    SliderOsdPill(
                        icon = Icons.Rounded.Brightness6,
                        label = "${(brightnessFraction * 100).toInt()}%",
                        fraction = brightnessFraction,
                    )
                }
                DragAxis.VOLUME -> {
                    SliderOsdPill(
                        icon = Icons.Rounded.VolumeUp,
                        label = "${(volumeFraction * 100).toInt()}%",
                        fraction = volumeFraction,
                    )
                }
                DragAxis.SEEK -> {
                    OsdPill {
                        val sign = if (horizontalSeekDeltaSec >= 0) "+" else ""
                        Text(
                            text = "${formatDurationSeconds(horizontalSeekTargetSec.toInt())}  (${sign}${horizontalSeekDeltaSec}s)",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
                DragAxis.ZOOM -> {
                    OsdPill {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = String.format(Locale.US, "Zoom %.0f%%", (1f + zoomPreview) * 100f),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
                DragAxis.NONE -> Unit
            }
        }
    }
}

@Composable
private fun OsdPill(content: @Composable () -> Unit) {
    Surface(
        color = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(24.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun SliderOsdPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    fraction: Float,
) {
    Surface(
        color = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .width(150.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.25f),
                modifier = Modifier.height(5.dp),
            )
        }
    }
}
