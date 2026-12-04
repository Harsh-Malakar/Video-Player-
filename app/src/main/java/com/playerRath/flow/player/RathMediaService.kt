package com.playerRath.flow.player

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import com.playerRath.flow.MainActivity
import com.playerRath.flow.R
import com.playerRath.flow.RathApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground media service for background audio & video playback with MediaSessionCompat
 * and headphone disconnect protection (adapted from REX-Player MediaPlaybackService.kt).
 */
class RathMediaService : Service() {

    companion object {
        private const val NOTIFICATION_ID = 4041
        private const val CHANNEL_ID = "rath_playback_channel"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_PAUSED = "extra_paused"
        const val ACTION_PLAY_PAUSE = "com.playerRath.flow.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.playerRath.flow.ACTION_NEXT"
        const val ACTION_PREV = "com.playerRath.flow.ACTION_PREV"
        const val ACTION_STOP = "com.playerRath.flow.ACTION_STOP"

        @Volatile
        var artworkBitmap: Bitmap? = null

        fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = context.getString(R.string.notification_channel_desc)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private lateinit var mediaSession: MediaSessionCompat
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateObserverJob: Job? = null
    private var noisyRegistered = false

    private val playbackManager: RathPlaybackManager
        get() = (application as RathApplication).container.playbackManager

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                playbackManager.pause()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel(this)
        setupMediaSession()
        if (!noisyRegistered) {
            registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
            noisyRegistered = true
        }
        stateObserverJob = serviceScope.launch {
            playbackManager.state.collectLatest { st ->
                if (st.currentMedia != null) {
                    val prog = playbackManager.progress.value
                    updateSessionAndNotification(
                        title = st.currentMedia.title,
                        subtitle = if (st.isAudioActive) st.currentMedia.artist else st.currentMedia.folderName,
                        isPaused = st.isPaused,
                        positionMs = (prog.positionSec * 1000).toLong(),
                        durationMs = (prog.durationSec * 1000).toLong(),
                    )
                }
            }
        }
    }

    private fun setupMediaSession() {
        mediaSession = MediaSessionCompat(this, "RathMediaSession").apply {
            setCallback(
                object : MediaSessionCompat.Callback() {
                    override fun onPlay() = playbackManager.unpause()
                    override fun onPause() = playbackManager.pause()
                    override fun onSkipToNext() {
                        playbackManager.playNext()
                    }
                    override fun onSkipToPrevious() {
                        playbackManager.playPrevious()
                    }
                    override fun onSeekTo(pos: Long) = playbackManager.seekToSeconds(pos / 1000.0)
                    override fun onStop() = playbackManager.dismissAndStop()
                },
            )
            isActive = true
        }
    }

    @SuppressLint("ForegroundServiceType")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> playbackManager.togglePlayPause()
            ACTION_NEXT -> playbackManager.playNext()
            ACTION_PREV -> playbackManager.playPrevious()
            ACTION_STOP -> {
                playbackManager.dismissAndStop()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> MediaButtonReceiver.handleIntent(mediaSession, intent)
        }

        val st = playbackManager.state.value
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: st.currentMedia?.title ?: getString(R.string.app_name)
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE) ?: st.currentMedia?.folderName ?: ""
        val paused = intent?.getBooleanExtra(EXTRA_PAUSED, st.isPaused) ?: st.isPaused

        val notification = buildNotification(title, subtitle, paused)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        return START_NOT_STICKY
    }

    private fun updateSessionAndNotification(
        title: String,
        subtitle: String,
        isPaused: Boolean,
        positionMs: Long,
        durationMs: Long,
    ) {
        val stateCode = if (isPaused) PlaybackStateCompat.STATE_PAUSED else PlaybackStateCompat.STATE_PLAYING
        val speed = if (isPaused) 0f else playbackManager.state.value.speed
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackStateCompat.ACTION_SEEK_TO or
                        PlaybackStateCompat.ACTION_STOP,
                )
                .setState(stateCode, positionMs, speed)
                .build(),
        )
        mediaSession.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, subtitle)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs)
                .apply {
                    artworkBitmap?.let { putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it) }
                }
                .build(),
        )
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(title, subtitle, isPaused))
    }

    private fun buildNotification(title: String, subtitle: String, isPaused: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val prevIntent = serviceActionIntent(ACTION_PREV, 10)
        val playPauseIntent = serviceActionIntent(ACTION_PLAY_PAUSE, 11)
        val nextIntent = serviceActionIntent(ACTION_NEXT, 12)
        val stopIntent = serviceActionIntent(ACTION_STOP, 13)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_rath)
            .setContentTitle(title)
            .setContentText(subtitle.ifBlank { getString(R.string.app_name) })
            .setLargeIcon(artworkBitmap)
            .setContentIntent(openIntent)
            .setOngoing(!isPaused)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(R.drawable.ic_skip_prev, "Previous", prevIntent)
            .addAction(
                if (isPaused) R.drawable.ic_play else R.drawable.ic_pause,
                if (isPaused) "Play" else "Pause",
                playPauseIntent,
            )
            .addAction(R.drawable.ic_skip_next, "Next", nextIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .build()
    }

    private fun serviceActionIntent(action: String, code: Int): PendingIntent =
        PendingIntent.getService(
            this,
            code,
            Intent(this, RathMediaService::class.java).apply { this.action = action },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stateObserverJob?.cancel()
        serviceScope.cancel()
        if (noisyRegistered) {
            runCatching { unregisterReceiver(noisyReceiver) }
            noisyRegistered = false
        }
        runCatching {
            mediaSession.isActive = false
            mediaSession.release()
        }
        super.onDestroy()
    }
}
