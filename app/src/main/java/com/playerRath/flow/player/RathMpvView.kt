package com.playerRath.flow.player

import android.content.Context
import android.os.Environment
import android.util.AttributeSet
import android.util.Log
import android.view.SurfaceHolder
import com.playerRath.flow.data.model.DecoderMode
import com.playerRath.flow.data.preferences.RathSettings
import `is`.xyz.mpv.BaseMPVView
import `is`.xyz.mpv.MPVLib
import kotlin.reflect.KProperty

/**
 * Custom libmpv SurfaceView adapted from REX-Player's MPVView.kt.
 * Guarantees Surface attachment + vo + force-window + vid=auto even when attaching
 * to an already-initialized session or an already-created SurfaceHolder.
 */
class RathMpvView(
    context: Context,
    attributes: AttributeSet,
) : BaseMPVView(context, attributes) {

    companion object {
        private const val TAG = "RathMpvView"
    }

    var initialSettings: RathSettings = RathSettings()
    var isExiting: Boolean = false
    private var pendingLoadPath: String? = null
    private var pendingStartSec: Double = 0.0
    private var activeVo: String = "gpu"

    class TrackDelegate(private val name: String) {
        operator fun getValue(thisRef: Any?, property: KProperty<*>): Int =
            runCatching { MPVLib.getPropertyString(name)?.toIntOrNull() ?: -1 }.getOrDefault(-1)

        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            runCatching {
                if (value == -1) MPVLib.setPropertyString(name, "no")
                else MPVLib.setPropertyInt(name, value)
            }
        }
    }

    var sid: Int by TrackDelegate("sid")
    var aid: Int by TrackDelegate("aid")

    fun loadMedia(path: String, startPositionSeconds: Double = 0.0, forceImmediate: Boolean = false) {
        if (holder.surface.isValid || forceImmediate) {
            pendingLoadPath = null
            executeLoad(path, startPositionSeconds, attachVideo = holder.surface.isValid)
        } else {
            pendingLoadPath = path
            pendingStartSec = startPositionSeconds
        }
    }

    private fun executeLoad(path: String, startSec: Double, attachVideo: Boolean) {
        runCatching {
            if (attachVideo) {
                MPVLib.setPropertyString("force-window", "yes")
                MPVLib.setPropertyString("vo", activeVo)
                MPVLib.setPropertyString("vid", "auto")
            }
            val options = if (startSec > 1.0) "start=$startSec" else ""
            if (options.isNotEmpty()) {
                MPVLib.command("loadfile", path, "replace", "-1", options)
            } else {
                MPVLib.command("loadfile", path, "replace")
            }
        }.onFailure {
            Log.e(TAG, "executeLoad failed for $path", it)
        }
    }

    fun attachToExistingSession(useGpuNext: Boolean = false) {
        activeVo = if (useGpuNext) "gpu-next" else "gpu"
        setVo(activeVo)
        holder.removeCallback(this)
        holder.addCallback(this)
        observeProperties()
        attachSurfaceNowIfValid()
    }

    fun attachSurfaceNowIfValid() {
        if (holder.surface.isValid && MPVLifecycleLock.isNativeInitialized && !isExiting) {
            surfaceCreated(holder)
            if (width > 0 && height > 0) {
                surfaceChanged(holder, 0, width, height)
            }
        }
    }

    fun applyDecoderMode(mode: DecoderMode) {
        runCatching {
            MPVLib.setPropertyString("hwdec", mode.hwdecValue)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        super.surfaceCreated(holder)
        if (!MPVLifecycleLock.isNativeInitialized || MPVLifecycleLock.isTearingDown.value || isExiting) return

        // BaseMPVView.surfaceCreated calls setOptionString("force-window", "yes"), which does not
        // always flip the live property if mpv was already running with vo=null. Set live properties:
        runCatching {
            MPVLib.setPropertyString("force-window", "yes")
            MPVLib.setPropertyString("vo", activeVo)
            MPVLib.setPropertyString("vid", "auto")
        }

        val path = pendingLoadPath
        if (path != null) {
            pendingLoadPath = null
            executeLoad(path, pendingStartSec, attachVideo = true)
        } else {
            // Re-attaching surface to an already-playing video: force a frame repaint if paused
            val paused = runCatching { MPVLib.getPropertyBoolean("pause") }.getOrNull() == true
            if (paused) {
                runCatching { MPVLib.command("seek", "0", "relative+exact") }
            }
        }
        ensureAlbumArtVideoTrackIfAudioOnly()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        super.surfaceChanged(holder, format, width, height)
        if (isExiting || !MPVLifecycleLock.isNativeInitialized || MPVLifecycleLock.isTearingDown.value) return
        val paused = runCatching { MPVLib.getPropertyBoolean("pause") }.getOrNull() == true
        if (paused) {
            runCatching { MPVLib.command("seek", "0", "relative+exact") }
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        if (!isExiting) {
            super.surfaceDestroyed(holder)
        }
    }

    private fun ensureAlbumArtVideoTrackIfAudioOnly() {
        val trackCount = runCatching { MPVLib.getPropertyInt("track-list/count") ?: 0 }.getOrDefault(0)
        var hasRealVideo = false
        var albumArtId: Int? = null
        for (i in 0 until trackCount) {
            val type = runCatching { MPVLib.getPropertyString("track-list/$i/type") }.getOrNull()
            if (type == "video") {
                val isArt = runCatching { MPVLib.getPropertyBoolean("track-list/$i/albumart") }.getOrNull() == true
                val id = runCatching { MPVLib.getPropertyInt("track-list/$i/id") }.getOrNull()
                if (isArt) {
                    if (albumArtId == null) albumArtId = id
                } else {
                    hasRealVideo = true
                }
            }
        }
        if (!hasRealVideo && albumArtId != null) {
            runCatching { MPVLib.setPropertyInt("vid", albumArtId) }
            runCatching { MPVLib.command("seek", "0", "relative+exact") }
        }
    }

    fun getVideoOutAspect(): Double? {
        val rawAspect = runCatching { MPVLib.getPropertyDouble("video-params/aspect") }.getOrNull()
        val rotate = runCatching { MPVLib.getPropertyInt("video-params/rotate") }.getOrNull() ?: 0
        val finalAspect = if (rawAspect == null || rawAspect < 0.001) {
            val w = runCatching { MPVLib.getPropertyInt("video-params/w") ?: MPVLib.getPropertyInt("width") ?: 0 }.getOrDefault(0)
            val h = runCatching { MPVLib.getPropertyInt("video-params/h") ?: MPVLib.getPropertyInt("height") ?: 0 }.getOrDefault(0)
            if (w > 0 && h > 0) w.toDouble() / h.toDouble() else null
        } else {
            rawAspect
        }
        return finalAspect?.takeIf { it > 0.001 }?.let { aspect ->
            if (rotate % 180 == 90) 1.0 / aspect else aspect
        }
    }

    override fun initOptions() {
        val s = initialSettings
        activeVo = if (s.useGpuNext) "gpu-next" else "gpu"
        MPVLib.setOptionString("profile", "fast")
        setVo(activeVo)
        MPVLib.setOptionString("hwdec", s.decoderMode.hwdecValue)
        MPVLib.setOptionString("hwdec-codecs", "all")
        MPVLib.setOptionString("ytdl", "no")
        MPVLib.setOptionString("idle", "yes")
        MPVLib.setPropertyBoolean("keep-open", true)
        MPVLib.setPropertyBoolean("input-default-bindings", true)
        MPVLib.setOptionString("speed", s.defaultSpeed.toString())
        MPVLib.setOptionString("volume-max", (100 + s.volumeBoostCap).toString())
        MPVLib.setOptionString("audio-pitch-correction", "yes")
        MPVLib.setOptionString("hr-seek", "yes")
        MPVLib.setOptionString("hr-seek-framedrop", "no")

        MPVLib.setOptionString("sub-auto", "fuzzy")
        MPVLib.setOptionString("sub-font-size", s.subFontSize.toString())
        MPVLib.setOptionString("sub-bold", "yes")
        MPVLib.setOptionString("sub-border-size", "2")
        MPVLib.setOptionString("sub-color", "#FFFFFFFF")
        MPVLib.setOptionString("sub-border-color", "#CC000000")
        MPVLib.setOptionString("sub-codepage", "auto")

        val screenshotDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        screenshotDir?.mkdirs()
        if (screenshotDir != null) {
            MPVLib.setOptionString("screenshot-directory", screenshotDir.path)
        }
    }

    override fun postInitOptions() {
        MPVLifecycleLock.onNativeInitialized()
    }

    override fun observeProperties() {
        for ((name, format) in observedProps) {
            MPVLib.observeProperty(name, format)
        }
    }

    private val observedProps = listOf(
        "pause" to MPVLib.MpvFormat.MPV_FORMAT_FLAG,
        "paused-for-cache" to MPVLib.MpvFormat.MPV_FORMAT_FLAG,
        "core-idle" to MPVLib.MpvFormat.MPV_FORMAT_FLAG,
        "eof-reached" to MPVLib.MpvFormat.MPV_FORMAT_FLAG,
        "time-pos" to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
        "duration" to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
        "speed" to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
        "chapter" to MPVLib.MpvFormat.MPV_FORMAT_INT64,
        "chapter-list" to MPVLib.MpvFormat.MPV_FORMAT_NODE,
        "track-list" to MPVLib.MpvFormat.MPV_FORMAT_NODE,
        "video-params/w" to MPVLib.MpvFormat.MPV_FORMAT_INT64,
        "video-params/h" to MPVLib.MpvFormat.MPV_FORMAT_INT64,
        "video-params/aspect" to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
        "container-fps" to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
        "video-codec" to MPVLib.MpvFormat.MPV_FORMAT_STRING,
        "audio-codec-name" to MPVLib.MpvFormat.MPV_FORMAT_STRING,
        "hwdec-current" to MPVLib.MpvFormat.MPV_FORMAT_STRING,
        "media-title" to MPVLib.MpvFormat.MPV_FORMAT_STRING,
        "volume" to MPVLib.MpvFormat.MPV_FORMAT_INT64,
        "audio-delay" to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
        "sub-delay" to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
        "sub-scale" to MPVLib.MpvFormat.MPV_FORMAT_DOUBLE,
    )
}
