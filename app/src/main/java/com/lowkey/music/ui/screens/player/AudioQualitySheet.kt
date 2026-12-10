package com.lowkey.music.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lowkey.music.data.local.prefs.AudioSettings
import com.lowkey.music.domain.model.AudioQualityTier
import com.lowkey.music.domain.model.AudioStreamFormatInfo
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.LowKeyTextStyles
import com.lowkey.music.ui.theme.liquidGlass
import com.lowkey.music.ui.theme.liquidGlassPill
import com.lowkey.music.ui.theme.tactileClickable

@Composable
fun AudioQualityEngineSheet(
    formatInfo: AudioStreamFormatInfo,
    settings: AudioSettings,
    isOnWifi: Boolean,
    onSelectWifiQuality: (AudioQualityTier) -> Unit,
    onSelectMobileQuality: (AudioQualityTier) -> Unit,
    onToggleEnhancement: (Boolean) -> Unit,
    onToggleNormalization: (Boolean) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onOpenEqualizer: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalDynamicPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeSelectedTier = if (isOnWifi) settings.wifiQuality else settings.mobileQuality
    val accent = if (formatInfo.isHiRes) LowKeyColors.HiResGold else LowKeyColors.OpusTeal

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LowKeyColors.Obsidian,
        contentColor = LowKeyColors.InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Audio Telemetry Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(22.dp),
                        tintColor = accent,
                        tintAlpha = 0.18f
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HighQuality,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Live Audio Engine",
                            style = MaterialTheme.typography.titleLarge,
                            color = LowKeyColors.InkPrimary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .liquidGlassPill(isSelected = true, accentColor = accent)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isOnWifi) Icons.Rounded.Wifi else Icons.Rounded.CellTower,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (formatInfo.isOffline) "OFFLINE" else if (isOnWifi) "WI-FI" else "MOBILE",
                            style = LowKeyTextStyles.TabularBadge,
                            color = accent
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryStat("CODEC", formatInfo.codec, Modifier.weight(1f))
                    TelemetryStat("BITRATE", "${formatInfo.bitrateKbps} kbps", Modifier.weight(1f))
                    TelemetryStat("SAMPLE", "${formatInfo.sampleRateHz / 1000} kHz", Modifier.weight(1f))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isOnWifi) "Wi-Fi Streaming Bitrate" else "Mobile Data Bitrate",
                    style = MaterialTheme.typography.titleMedium,
                    color = LowKeyColors.InkPrimary
                )
                Text(
                    text = "Switching bitrate immediately reloads the active stream at the exact playback position.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LowKeyColors.InkSecondary
                )

                AudioQualityTier.entries.forEach { tier ->
                    val selected = tier == activeSelectedTier
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = RoundedCornerShape(16.dp),
                                tintColor = if (selected) palette.tertiaryAccent else LowKeyColors.GlassTintDark,
                                tintAlpha = if (selected) 0.24f else 0.46f,
                                shadowElevation = 0.dp
                            )
                            .tactileClickable {
                                if (isOnWifi) onSelectWifiQuality(tier) else onSelectMobileQuality(tier)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tier.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) LowKeyColors.InkPrimary else LowKeyColors.InkSecondary
                            )
                            Text(
                                text = tier.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LowKeyColors.InkTertiary
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = palette.tertiaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DSP Processing", style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)
                EngineToggleRow(
                    title = "Hi-Res Audio Enhancement",
                    subtitle = "Clarity air shelf & LoudnessEnhancer",
                    checked = settings.audioEnhancement,
                    accent = palette.tertiaryAccent,
                    onCheckedChange = onToggleEnhancement
                )
                EngineToggleRow(
                    title = "Audio Normalization",
                    subtitle = "Consistent volume headroom",
                    checked = settings.audioNormalization,
                    accent = palette.tertiaryAccent,
                    onCheckedChange = onToggleNormalization
                )
                EngineToggleRow(
                    title = "Skip Silence",
                    subtitle = "Trim dead air at start & end",
                    checked = settings.skipSilence,
                    accent = palette.tertiaryAccent,
                    onCheckedChange = onToggleSkipSilence
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(18.dp),
                        tintColor = LowKeyColors.OpusTeal,
                        tintAlpha = 0.16f
                    )
                    .tactileClickable {
                        onDismiss()
                        onOpenEqualizer()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = LowKeyColors.OpusTeal)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Open 10-Band Equalizer & Dolby Atmos", style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
                }
                Box(
                    modifier = Modifier
                        .liquidGlassPill()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("EQ", style = LowKeyTextStyles.TabularBadge, color = LowKeyColors.OpusTeal)
                }
            }
        }
    }
}

@Composable
private fun TelemetryStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .liquidGlass(shape = RoundedCornerShape(12.dp), tintAlpha = 0.40f, shadowElevation = 0.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = LowKeyColors.InkTertiary)
        Text(value, style = LowKeyTextStyles.TabularTimer, color = LowKeyColors.InkPrimary)
    }
}

@Composable
private fun EngineToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(16.dp), shadowElevation = 0.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = accent)
        )
    }
}
