package com.playerRath.flow.player

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import com.playerRath.flow.R

private const val PIP_INTENT_FILTER = "com.playerRath.flow.PIP_ACTION"
private const val PIP_ACTION_EXTRA = "pip_action_code"
private const val PIP_PLAY_PAUSE = 1
private const val PIP_REWIND = 2
private const val PIP_FORWARD = 3

/**
 * Picture-in-Picture helper adapted from REX-Player's MPVPipHelper.kt.
 */
class RathPipHelper(
    private val activity: ComponentActivity,
    private val playbackManager: RathPlaybackManager,
) {
    private var receiver: BroadcastReceiver? = null

    fun onPictureInPictureModeChanged(inPip: Boolean) {
        if (inPip) {
            registerReceiver()
            updatePipParams()
        } else {
            unregisterReceiver()
        }
    }

    fun updatePipParams(autoEnter: Boolean = true) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (activity.isFinishing || activity.isDestroyed) return
        runCatching {
            activity.setPictureInPictureParams(buildParams(autoEnter))
        }
    }

    fun enterPipMode(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            activity.enterPictureInPictureMode(buildParams(autoEnter = true))
        }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildParams(autoEnter: Boolean): PictureInPictureParams =
        PictureInPictureParams.Builder().apply {
            val aspect = playbackManager.getVideoOutAspect()
            if (aspect != null && aspect > 0.0) {
                val w = (aspect * 1000).toInt().coerceAtLeast(100)
                val h = 1000
                val rational = Rational(w, h).takeIf { it.toFloat() in 0.45f..2.39f } ?: Rational(16, 9)
                setAspectRatio(rational)
            } else {
                setAspectRatio(Rational(16, 9))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setAutoEnterEnabled(autoEnter && playbackManager.state.value.isVideoStageVisible)
            }
            setActions(createActions())
        }.build()

    @RequiresApi(Build.VERSION_CODES.O)
    private fun createActions(): List<RemoteAction> {
        val paused = playbackManager.state.value.isPaused
        return listOf(
            remoteAction("Rewind 10s", R.drawable.ic_rew_10, PIP_REWIND),
            remoteAction(
                if (paused) "Play" else "Pause",
                if (paused) R.drawable.ic_play else R.drawable.ic_pause,
                PIP_PLAY_PAUSE,
            ),
            remoteAction("Forward 10s", R.drawable.ic_fwd_10, PIP_FORWARD),
        )
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun remoteAction(title: String, @DrawableRes iconRes: Int, code: Int): RemoteAction {
        val intent = Intent(PIP_INTENT_FILTER).apply {
            putExtra(PIP_ACTION_EXTRA, code)
            setPackage(activity.packageName)
        }
        val pi = PendingIntent.getBroadcast(
            activity,
            code,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return RemoteAction(Icon.createWithResource(activity, iconRes), title, title, pi)
    }

    private fun registerReceiver() {
        if (receiver != null) return
        receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.getIntExtra(PIP_ACTION_EXTRA, 0)) {
                    PIP_PLAY_PAUSE -> playbackManager.togglePlayPause()
                    PIP_REWIND -> playbackManager.seekBySeconds(-10.0)
                    PIP_FORWARD -> playbackManager.seekBySeconds(10.0)
                }
                updatePipParams()
            }
        }
        val filter = IntentFilter(PIP_INTENT_FILTER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            activity.registerReceiver(receiver, filter)
        }
    }

    fun unregisterReceiver() {
        receiver?.let {
            runCatching { activity.unregisterReceiver(it) }
            receiver = null
        }
    }
}
