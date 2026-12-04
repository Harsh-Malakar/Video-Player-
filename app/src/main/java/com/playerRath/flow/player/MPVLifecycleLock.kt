package com.playerRath.flow.player

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * Non-blocking synchronization manager for libmpv native teardown and creation (REX-Player core).
 */
object MPVLifecycleLock {
    private const val TAG = "MPVLifecycleLock"
    private val _isTearingDown = MutableStateFlow(false)
    val isTearingDown = _isTearingDown.asStateFlow()

    @Volatile
    var isNativeInitialized: Boolean = false
        private set

    fun onNativeInitialized() {
        isNativeInitialized = true
        Log.d(TAG, "Native MPV marked initialized")
    }

    fun onTeardownStart() {
        _isTearingDown.value = true
        isNativeInitialized = false
        Log.d(TAG, "Native MPV teardown started")
    }

    fun onTeardownComplete() {
        _isTearingDown.value = false
        isNativeInitialized = false
        Log.d(TAG, "Native MPV teardown completed")
    }

    suspend fun awaitTeardown() {
        if (!_isTearingDown.value) return
        _isTearingDown.first { !it }
    }
}
