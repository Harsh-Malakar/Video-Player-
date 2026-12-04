package com.playerRath.flow.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.playerRath.flow.data.model.DecoderMode
import com.playerRath.flow.ui.theme.RathThemeMode
import com.playerRath.flow.ui.theme.RathThemeVariant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rath_settings")

data class RathSettings(
    val themeMode: RathThemeMode = RathThemeMode.MATERIAL_YOU,
    val themeVariant: RathThemeVariant = RathThemeVariant.DARK,
    val decoderMode: DecoderMode = DecoderMode.HW_PLUS,
    val useGpuNext: Boolean = false,
    val defaultSpeed: Float = 1.0f,
    val autoplayNext: Boolean = true,
    val autoPip: Boolean = true,
    val backgroundPlayOnMinimize: Boolean = true,
    val volumeBoostCap: Int = 50,
    val subFontSize: Int = 44,
    val useFloatingNav: Boolean = true,
)

class RathPreferences(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_VARIANT = stringPreferencesKey("theme_variant")
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val GPU_NEXT = booleanPreferencesKey("gpu_next")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val AUTO_PIP = booleanPreferencesKey("auto_pip")
        val BG_PLAY_ON_MINIMIZE = booleanPreferencesKey("bg_play_on_minimize")
        val VOLUME_BOOST_CAP = intPreferencesKey("volume_boost_cap")
        val SUB_FONT_SIZE = intPreferencesKey("sub_font_size")
        val USE_FLOATING_NAV = booleanPreferencesKey("use_floating_nav")
    }

    val settings: Flow<RathSettings> = store.data.map { prefs ->
        RathSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { RathThemeMode.valueOf(it) }.getOrNull() }
                ?: RathThemeMode.MATERIAL_YOU,
            themeVariant = prefs[Keys.THEME_VARIANT]?.let { runCatching { RathThemeVariant.valueOf(it) }.getOrNull() }
                ?: RathThemeVariant.DARK,
            decoderMode = prefs[Keys.DECODER_MODE]?.let { runCatching { DecoderMode.valueOf(it) }.getOrNull() }
                ?: DecoderMode.HW_PLUS,
            useGpuNext = prefs[Keys.GPU_NEXT] ?: false,
            defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            autoplayNext = prefs[Keys.AUTOPLAY_NEXT] ?: true,
            autoPip = prefs[Keys.AUTO_PIP] ?: true,
            backgroundPlayOnMinimize = prefs[Keys.BG_PLAY_ON_MINIMIZE] ?: true,
            volumeBoostCap = prefs[Keys.VOLUME_BOOST_CAP] ?: 50,
            subFontSize = prefs[Keys.SUB_FONT_SIZE] ?: 44,
            useFloatingNav = prefs[Keys.USE_FLOATING_NAV] ?: true,
        )
    }

    suspend fun setThemeMode(mode: RathThemeMode) {
        store.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemeVariant(variant: RathThemeVariant) {
        store.edit { it[Keys.THEME_VARIANT] = variant.name }
    }

    suspend fun setDecoderMode(mode: DecoderMode) {
        store.edit { it[Keys.DECODER_MODE] = mode.name }
    }

    suspend fun setUseGpuNext(enabled: Boolean) {
        store.edit { it[Keys.GPU_NEXT] = enabled }
    }

    suspend fun setDefaultSpeed(speed: Float) {
        store.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 4.0f) }
    }

    suspend fun setAutoplayNext(enabled: Boolean) {
        store.edit { it[Keys.AUTOPLAY_NEXT] = enabled }
    }

    suspend fun setAutoPip(enabled: Boolean) {
        store.edit { it[Keys.AUTO_PIP] = enabled }
    }

    suspend fun setBackgroundPlayOnMinimize(enabled: Boolean) {
        store.edit { it[Keys.BG_PLAY_ON_MINIMIZE] = enabled }
    }

    suspend fun setVolumeBoostCap(cap: Int) {
        store.edit { it[Keys.VOLUME_BOOST_CAP] = cap.coerceIn(0, 150) }
    }

    suspend fun setSubFontSize(size: Int) {
        store.edit { it[Keys.SUB_FONT_SIZE] = size.coerceIn(24, 80) }
    }

    suspend fun setUseFloatingNav(enabled: Boolean) {
        store.edit { it[Keys.USE_FLOATING_NAV] = enabled }
    }
}
