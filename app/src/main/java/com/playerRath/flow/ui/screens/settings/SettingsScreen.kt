package com.playerRath.flow.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.playerRath.flow.data.model.DecoderMode
import com.playerRath.flow.data.preferences.RathSettings
import com.playerRath.flow.ui.components.RathTopBar
import com.playerRath.flow.ui.theme.RathThemeMode
import com.playerRath.flow.ui.theme.RathThemeVariant
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: RathSettings,
    onBack: () -> Unit,
    onSelectThemeMode: (RathThemeMode) -> Unit,
    onSelectThemeVariant: (RathThemeVariant) -> Unit,
    onSetFloatingNav: (Boolean) -> Unit,
    onSelectDecoder: (DecoderMode) -> Unit,
    onSetGpuNext: (Boolean) -> Unit,
    onSetAutoplayNext: (Boolean) -> Unit,
    onSetBackgroundPlay: (Boolean) -> Unit,
    onSetAutoPip: (Boolean) -> Unit,
    onSetDefaultSpeed: (Float) -> Unit,
    onSetVolumeBoostCap: (Int) -> Unit,
    onSetSubFontSize: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        RathTopBar(title = "Settings", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionHeader("Appearance (Flow Material You)")

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Palette", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RathThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onSelectThemeMode(mode) },
                                label = { Text(mode.title) },
                            )
                        }
                    }

                    Text("Style", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RathThemeVariant.entries.forEach { variant ->
                            FilterChip(
                                selected = settings.themeVariant == variant,
                                onClick = { onSelectThemeVariant(variant) },
                                label = { Text(variant.title) },
                            )
                        }
                    }

                    SettingToggleRow(
                        title = "Floating Expressive Navigation Bar",
                        subtitle = "Flow-Tube pill toolbar vs standard docked bar",
                        checked = settings.useFloatingNav,
                        onCheckedChange = onSetFloatingNav,
                    )
                }
            }

            SectionHeader("mpv / REX-Player Core")

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Hardware Decoding (hwdec)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DecoderMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.decoderMode == mode,
                                onClick = { onSelectDecoder(mode) },
                                label = { Text(mode.badge) },
                            )
                        }
                    }

                    SettingToggleRow(
                        title = "Use gpu-next Video Output",
                        subtitle = "Modern libplacebo renderer (requires restart of playback)",
                        checked = settings.useGpuNext,
                        onCheckedChange = onSetGpuNext,
                    )

                    HorizontalDivider()

                    SettingToggleRow(
                        title = "Autoplay Up Next",
                        subtitle = "Automatically play next recommended local video",
                        checked = settings.autoplayNext,
                        onCheckedChange = onSetAutoplayNext,
                    )

                    SettingToggleRow(
                        title = "Background Playback on Minimize",
                        subtitle = "Keep audio playing when minimizing video player",
                        checked = settings.backgroundPlayOnMinimize,
                        onCheckedChange = onSetBackgroundPlay,
                    )

                    SettingToggleRow(
                        title = "Auto Picture-in-Picture",
                        subtitle = "Enter PiP automatically when leaving active video",
                        checked = settings.autoPip,
                        onCheckedChange = onSetAutoPip,
                    )

                    HorizontalDivider()

                    Text(
                        text = String.format(Locale.US, "Default Speed: %.2fx", settings.defaultSpeed),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    )
                    Slider(
                        value = settings.defaultSpeed,
                        onValueChange = { onSetDefaultSpeed(((it * 20).toInt() / 20f).coerceIn(0.25f, 3.0f)) },
                        valueRange = 0.5f..2.5f,
                    )

                    Text(
                        text = "Volume Boost Cap: +${settings.volumeBoostCap}% (max ${100 + settings.volumeBoostCap}%)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    )
                    Slider(
                        value = settings.volumeBoostCap.toFloat(),
                        onValueChange = { onSetVolumeBoostCap(it.toInt()) },
                        valueRange = 0f..150f,
                    )

                    Text(
                        text = "Subtitle Font Size: ${settings.subFontSize}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    )
                    Slider(
                        value = settings.subFontSize.toFloat(),
                        onValueChange = { onSetSubFontSize(it.toInt()) },
                        valueRange = 28f..72f,
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("रथ • Offline Local Media Player", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "100% offline • No network permissions • Powered by mpvRex libmpv + Material 3 Expressive",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
