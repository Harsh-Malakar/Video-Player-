package com.playerRath.flow

import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.playerRath.flow.data.preferences.RathSettings
import com.playerRath.flow.player.RathPipHelper
import com.playerRath.flow.ui.RathApp
import com.playerRath.flow.ui.theme.RathTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var isInPipModeState by mutableStateOf(false)
    private lateinit var pipHelper: RathPipHelper

    private val container: RathContainer
        get() = (application as RathApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        pipHelper = RathPipHelper(this, container.playbackManager)
        handleIncomingIntent(intent)

        setContent {
            val settings by container.preferences.settings.collectAsStateWithLifecycle(
                initialValue = RathSettings(),
            )
            RathTheme(
                themeMode = settings.themeMode,
                themeVariant = settings.themeVariant,
            ) {
                RathApp(
                    container = container,
                    isInPipMode = isInPipModeState,
                    onEnterPip = { pipHelper.enterPipMode() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            lifecycleScope.launch {
                val indexed = container.repository.resolveMediaByUri(uri.toString())
                if (indexed != null) {
                    container.playbackManager.playMedia(indexed, listOf(indexed), resumeFromLastPosition = true, openVideoStage = true)
                } else {
                    container.playbackManager.playExternalUri(uri, uri.lastPathSegment ?: "Local Video")
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
        pipHelper.onPictureInPictureModeChanged(isInPictureInPictureMode)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        ) {
            val st = container.playbackManager.state.value
            if (st.isVideoStageVisible && !st.isPaused) {
                lifecycleScope.launch {
                    val s = container.preferences.settings.first()
                    if (s.autoPip) pipHelper.enterPipMode()
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        lifecycleScope.launch {
            container.playbackManager.saveCurrentProgressNow()
        }
    }

    override fun onDestroy() {
        pipHelper.unregisterReceiver()
        super.onDestroy()
    }
}
