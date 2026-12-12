package com.lowkey.music.ui.screens.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lowkey.music.BuildConfig
import com.lowkey.music.R
import com.lowkey.music.domain.model.AudioQualityTier
import com.lowkey.music.domain.model.DolbyAtmosMode
import com.lowkey.music.domain.model.EqState
import com.lowkey.music.domain.model.EqualizerPreset
import com.lowkey.music.ui.components.BespokeArtwork
import com.lowkey.music.ui.screens.library.YtMusicLoginDialog
import com.lowkey.music.ui.screens.player.EqualizerAndEffectsContent
import com.lowkey.music.ui.screens.player.NowPlayingViewModel
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.LowKeyTextStyles
import com.lowkey.music.ui.theme.liquidGlass
import com.lowkey.music.ui.theme.liquidGlassPill
import com.lowkey.music.ui.theme.tactileClickable
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
    activeSubpage: ProfileSubpage,
    onSelectSubpage: (ProfileSubpage) -> Unit,
    onOpenStats: () -> Unit,
    onAccountSynced: () -> Unit,
    onCheckForUpdates: () -> Unit,
    bottomContentPadding: Dp,
    viewModel: ProfileViewModel = hiltViewModel(),
    nowPlayingViewModel: NowPlayingViewModel = hiltViewModel()
) {
    val account by viewModel.account.collectAsStateWithLifecycle()
    val settings by viewModel.audioSettings.collectAsStateWithLifecycle()
    val eqState by nowPlayingViewModel.eqState.collectAsStateWithLifecycle()
    val downloadedTracks by viewModel.downloadedTracks.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val palette = LocalDynamicPalette.current

    var showGmailLogin by remember { mutableStateOf(false) }

    when (activeSubpage) {
        ProfileSubpage.STREAMING_QUALITY -> {
            StreamingQualitySubpage(
                settings = settings,
                onBack = { onSelectSubpage(ProfileSubpage.MAIN) },
                onWifiQualityChange = viewModel::setWifiQuality,
                onMobileQualityChange = viewModel::setMobileQuality,
                onAudioEnhancementChange = viewModel::setAudioEnhancement,
                onNormalizationChange = viewModel::setAudioNormalization,
                onSkipSilenceChange = viewModel::setSkipSilence,
                onInfiniteRadioChange = viewModel::setInfiniteRadio,
                onOpenEqualizer = { onSelectSubpage(ProfileSubpage.EQUALIZER_AUDIO_EFFECTS) },
                bottomContentPadding = bottomContentPadding
            )
        }

        ProfileSubpage.EQUALIZER_AUDIO_EFFECTS -> {
            EqualizerAndAudioEffectsSubpage(
                eqState = eqState,
                onBack = { onSelectSubpage(ProfileSubpage.MAIN) },
                onToggleEqEnabled = nowPlayingViewModel::setEqEnabled,
                onSelectPreset = nowPlayingViewModel::selectEqPreset,
                onUpdateBand = nowPlayingViewModel::updateEqBand,
                onToggleBassBoost = nowPlayingViewModel::setBassBoostEnabled,
                onSetBassBoost = nowPlayingViewModel::setBassBoost,
                onToggleDolbyAtmos = nowPlayingViewModel::setVirtualizer,
                onSelectAtmosMode = nowPlayingViewModel::setAtmosMode,
                bottomContentPadding = bottomContentPadding
            )
        }

        ProfileSubpage.APPEARANCE_VISUALS -> {
            AppearanceVisualsSubpage(
                settings = settings,
                onBack = { onSelectSubpage(ProfileSubpage.MAIN) },
                onPureAmoledChange = viewModel::setPureAmoledMode,
                onGlassBlurChange = viewModel::setGlassBlurIntensity,
                bottomContentPadding = bottomContentPadding
            )
        }

        ProfileSubpage.ABOUT -> {
            AboutSubpage(
                onBack = { onSelectSubpage(ProfileSubpage.MAIN) },
                onCheckForUpdates = onCheckForUpdates,
                bottomContentPadding = bottomContentPadding
            )
        }

        ProfileSubpage.MAIN -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "header") {
                    Column {
                        Text(
                            text = "SETTINGS & PROFILE",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.tertiaryAccent
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.displayLarge,
                            color = LowKeyColors.InkPrimary
                        )
                    }
                }

                // 1. Google / YouTube Music Account Card
                item(key = "account_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = RoundedCornerShape(24.dp),
                                tintColor = if (account.isConnected) palette.primaryGlow else LowKeyColors.GlassTintDark,
                                tintAlpha = if (account.isConnected) 0.24f else 0.46f
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (!account.avatarUrl.isNullOrBlank()) {
                                BespokeArtwork(
                                    artworkUrl = account.avatarUrl,
                                    contentDescription = account.displayName,
                                    cornerRadius = 30.dp,
                                    modifier = Modifier.size(56.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(LowKeyColors.ElevatedSlate),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountCircle,
                                        contentDescription = null,
                                        tint = palette.tertiaryAccent,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (account.isConnected) {
                                        account.displayName ?: "YouTube Music Account"
                                    } else {
                                        "Sign in with Google"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = LowKeyColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (account.isConnected) {
                                        account.email ?: account.handle ?: "Connected • Persistent session"
                                    } else {
                                        "Sync your Gmail YouTube Music feed, playlists & liked tracks"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LowKeyColors.InkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (account.isConnected) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .liquidGlassPill(isSelected = true, accentColor = palette.tertiaryAccent)
                                        .tactileClickable { viewModel.syncNow(onAccountSynced) }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = LowKeyColors.InkPrimary
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = LowKeyColors.InkPrimary, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.InkPrimary)
                                }

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .liquidGlassPill()
                                        .tactileClickable {
                                            viewModel.signOut(clearWebViewCookies = true)
                                            showGmailLogin = true
                                        }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = LowKeyColors.InkPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Switch", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.InkPrimary)
                                }

                                Row(
                                    modifier = Modifier
                                        .liquidGlassPill()
                                        .tactileClickable { viewModel.signOut(clearWebViewCookies = true) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Log out", tint = LowKeyColors.CrimsonGlow, modifier = Modifier.size(16.dp))
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassPill(isSelected = true, accentColor = palette.tertiaryAccent)
                                    .tactileClickable { showGmailLogin = true }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Sign in with Gmail / Google",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LowKeyColors.InkPrimary
                                )
                            }
                        }
                    }
                }

                // 2. Minimal Grouped Settings Menu (Streaming Quality, Appearance & Visuals, Listening Stats)
                item(key = "settings_folders") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MinimalSettingsRow(
                            icon = Icons.Rounded.HighQuality,
                            iconTint = LowKeyColors.HiResGold,
                            title = "Streaming Quality",
                            subtitle = "${settings.wifiQuality.label} • ${if (settings.audioEnhancement) "Audio Enhanced" else "Standard DSP"}",
                            onClick = { onSelectSubpage(ProfileSubpage.STREAMING_QUALITY) }
                        )

                        MinimalSettingsRow(
                            icon = Icons.Rounded.GraphicEq,
                            iconTint = LowKeyColors.OpusTeal,
                            title = "Equalizer & Audio Effects",
                            subtitle = buildString {
                                append(if (eqState.equalizerEnabled) "EQ ${eqState.preset.label}" else "EQ Off")
                                append(" • ")
                                append(if (eqState.bassBoostEnabled) "Bass ${(eqState.bassBoostStrength * 100).roundToInt()}%" else "Bass Off")
                                append(" • ")
                                append(if (eqState.dolbyAtmosEnabled) "Atmos On" else "Atmos Off")
                            },
                            onClick = { onSelectSubpage(ProfileSubpage.EQUALIZER_AUDIO_EFFECTS) }
                        )

                        MinimalSettingsRow(
                            icon = Icons.Rounded.Palette,
                            iconTint = palette.tertiaryAccent,
                            title = "Appearance & Visuals",
                            subtitle = if (settings.pureAmoledMode) "Luminous Liquid Glass • Pure Dark AMOLED" else "Luminous Liquid Glass • Dynamic Ambient Canvas",
                            onClick = { onSelectSubpage(ProfileSubpage.APPEARANCE_VISUALS) }
                        )

                        MinimalSettingsRow(
                            icon = Icons.Rounded.BarChart,
                            iconTint = LowKeyColors.OpusTeal,
                            title = "Listening Statistics",
                            subtitle = "Minutes listened, top tracks, artists & albums",
                            onClick = onOpenStats
                        )

                        MinimalSettingsRow(
                            icon = Icons.Rounded.Info,
                            iconTint = LowKeyColors.RoseHighlight,
                            title = "About LowKey Music",
                            subtitle = "GitHub: Sahil07ii • X: @BalramSinghJa11",
                            onClick = { onSelectSubpage(ProfileSubpage.ABOUT) }
                        )
                    }
                }

                // 3. Offline Storage Readout + Storage Left
                item(key = "storage_section") {
                    val usedMb by viewModel.offlineStorageMb.collectAsStateWithLifecycle()
                    val storageLeft by viewModel.deviceStorageLeftText.collectAsStateWithLifecycle()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(18.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = LowKeyColors.OpusTeal)
                            Column {
                                Text("Device Music Storage", style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)
                                Text("${downloadedTracks.size} saved • %.1f MB used".format(usedMb), style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = storageLeft,
                                style = LowKeyTextStyles.TabularTimer,
                                color = LowKeyColors.OpusTeal
                            )
                            Text(
                                text = "Free",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LowKeyColors.InkTertiary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGmailLogin) {
        YtMusicLoginDialog(
            onDismiss = { showGmailLogin = false },
            onAuthCaptured = { cookie ->
                showGmailLogin = false
                viewModel.onCookieCaptured(cookie, onAccountSynced)
            }
        )
    }
}

@Composable
private fun MinimalSettingsRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(20.dp), shadowElevation = 6.dp)
            .tactileClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .liquidGlassPill(isSelected = true, accentColor = iconTint),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = LowKeyColors.InkTertiary
        )
    }
}

@Composable
private fun StreamingQualitySubpage(
    settings: com.lowkey.music.data.local.prefs.AudioSettings,
    onBack: () -> Unit,
    onWifiQualityChange: (AudioQualityTier) -> Unit,
    onMobileQualityChange: (AudioQualityTier) -> Unit,
    onAudioEnhancementChange: (Boolean) -> Unit,
    onNormalizationChange: (Boolean) -> Unit,
    onSkipSilenceChange: (Boolean) -> Unit,
    onInfiniteRadioChange: (Boolean) -> Unit,
    onOpenEqualizer: () -> Unit,
    bottomContentPadding: Dp
) {
    val palette = LocalDynamicPalette.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SubpageHeader(title = "Streaming Quality", eyebrow = "AUDIO ENGINE", onBack = onBack)
        }

        item {
            ProfileQualitySelector(
                title = "Wi-Fi Streaming (Up to 326 kbps)",
                selected = settings.wifiQuality,
                accent = palette.tertiaryAccent,
                onSelect = onWifiQualityChange
            )
        }

        item {
            ProfileQualitySelector(
                title = "Mobile Data Streaming",
                selected = settings.mobileQuality,
                accent = palette.tertiaryAccent,
                onSelect = onMobileQualityChange
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Sound Enhancement & Playback", style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)

                ToggleGlassRow(
                    title = "Hi-Res Audio Enhancement",
                    subtitle = "Clarity warmth & air shelf + LoudnessEnhancer DSP",
                    checked = settings.audioEnhancement,
                    accent = palette.tertiaryAccent,
                    onCheckedChange = onAudioEnhancementChange
                )
                ToggleGlassRow(
                    title = "Audio Normalization",
                    subtitle = "Consistent volume headroom across tracks",
                    checked = settings.audioNormalization,
                    accent = palette.tertiaryAccent,
                    onCheckedChange = onNormalizationChange
                )
                ToggleGlassRow(
                    title = "Skip Silence",
                    subtitle = "Trim dead air at start & end of tracks",
                    checked = settings.skipSilence,
                    accent = palette.tertiaryAccent,
                    onCheckedChange = onSkipSilenceChange
                )
                ToggleGlassRow(
                    title = "Infinite Radio",
                    subtitle = "Keep endless taste-matched tracks queued automatically",
                    checked = settings.infiniteRadioEnabled,
                    accent = LowKeyColors.OpusTeal,
                    onCheckedChange = onInfiniteRadioChange
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(18.dp))
                        .tactileClickable(onClick = onOpenEqualizer)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = LowKeyColors.OpusTeal)
                        Column {
                            Text("10-Band Equalizer & DSP", style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)
                            Text("Interactive frequency curve, Bass Boost, Spatial", style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
                        }
                    }
                    Text("OPEN", style = LowKeyTextStyles.TabularBadge, color = palette.tertiaryAccent)
                }
            }
        }
    }
}

@Composable
private fun EqualizerAndAudioEffectsSubpage(
    eqState: EqState,
    onBack: () -> Unit,
    onToggleEqEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    onToggleBassBoost: (Boolean) -> Unit,
    onSetBassBoost: (Float) -> Unit,
    onToggleDolbyAtmos: (Boolean) -> Unit,
    onSelectAtmosMode: (DolbyAtmosMode) -> Unit,
    bottomContentPadding: Dp
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            SubpageHeader(
                title = "Equalizer & Effects",
                eyebrow = "DSP AUDIO ENGINE",
                onBack = onBack
            )
        }
        item {
            EqualizerAndEffectsContent(
                eqState = eqState,
                onToggleEqEnabled = onToggleEqEnabled,
                onSelectPreset = onSelectPreset,
                onUpdateBand = onUpdateBand,
                onToggleBassBoost = onToggleBassBoost,
                onSetBassBoost = onSetBassBoost,
                onToggleDolbyAtmos = onToggleDolbyAtmos,
                onSelectAtmosMode = onSelectAtmosMode
            )
        }
    }
}

@Composable
private fun AppearanceVisualsSubpage(
    settings: com.lowkey.music.data.local.prefs.AudioSettings,
    onBack: () -> Unit,
    onPureAmoledChange: (Boolean) -> Unit,
    onGlassBlurChange: (Float) -> Unit,
    bottomContentPadding: Dp
) {
    val palette = LocalDynamicPalette.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            SubpageHeader(title = "Appearance & Visuals", eyebrow = "LOWKEY GLASS ENGINE", onBack = onBack)
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(22.dp),
                        tintColor = palette.primaryGlow,
                        tintAlpha = 0.24f
                    )
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Luminous Liquid Glass",
                        style = MaterialTheme.typography.titleMedium,
                        color = LowKeyColors.InkPrimary
                    )
                    Text(
                        text = "Real-time RenderEffect backdrop blur, translucent tinted capsules, specular white borders, and dynamic Palette ambient canvas active app-wide.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.tertiaryAccent)
            }
        }

        item {
            ToggleGlassRow(
                title = "Pure Dark AMOLED",
                subtitle = "True #000000 OLED canvas with ultra-deep contrast",
                checked = settings.pureAmoledMode,
                accent = palette.tertiaryAccent,
                onCheckedChange = onPureAmoledChange
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Liquid Glass Backdrop Blur", style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)
                    Text(
                        text = "${(settings.glassBlurIntensity * 100).roundToInt()}%",
                        style = LowKeyTextStyles.TabularTimer,
                        color = palette.tertiaryAccent
                    )
                }
                Text(
                    text = "Adjust real-time optical blur across floating glass capsules & surfaces",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LowKeyColors.InkSecondary
                )
                Slider(
                    value = settings.glassBlurIntensity,
                    onValueChange = onGlassBlurChange,
                    valueRange = 0.25f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = palette.tertiaryAccent
                    )
                )
            }
        }
    }
}

@Composable
private fun AboutSubpage(
    onBack: () -> Unit,
    onCheckForUpdates: () -> Unit,
    bottomContentPadding: Dp
) {
    val palette = LocalDynamicPalette.current
    val context = LocalContext.current

    fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            SubpageHeader(title = "About", eyebrow = "LOWKEY MUSIC", onBack = onBack)
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(26.dp),
                        tintColor = palette.primaryGlow,
                        tintAlpha = 0.24f
                    )
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.lowkey_logo),
                    contentDescription = "LowKey Music",
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
                Text(
                    text = "LowKey Music",
                    style = MaterialTheme.typography.headlineLarge,
                    color = LowKeyColors.InkPrimary
                )
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} • Liquid Glass & Hi-Res Audio",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LowKeyColors.InkSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .liquidGlassPill(isSelected = true, accentColor = palette.tertiaryAccent)
                        .tactileClickable(onClick = onCheckForUpdates)
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = "Check for Updates",
                        style = MaterialTheme.typography.labelLarge,
                        color = LowKeyColors.InkPrimary
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "What's New in v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleMedium,
                    color = LowKeyColors.InkPrimary
                )
                Text(
                    text = "• Equalizer now starts OFF by default until you manually enable it.\n" +
                        "• Search & Quick Picks Radio Queue: tapping any song immediately starts playback and builds a YouTube Music Up Next radio queue.\n" +
                        "• Browse Genres & Moods: 23 visual mood & genre cards with dedicated genre song & playlist feeds.\n" +
                        "• Song Recognition & Voice Search: identify playing music via microphone or speak a song name to search YouTube Music.\n" +
                        "• In-App GitHub Updater: automatic update checks with release notes and one-tap APK install.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LowKeyColors.InkSecondary
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Developer & Creator",
                    style = MaterialTheme.typography.titleMedium,
                    color = LowKeyColors.InkPrimary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(20.dp))
                        .tactileClickable { openUrl("https://github.com/Sahil07ii") }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GitHub", style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)
                        Text("https://github.com/Sahil07ii", style = MaterialTheme.typography.bodyMedium, color = palette.tertiaryAccent)
                    }
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Open GitHub", tint = LowKeyColors.InkSecondary, modifier = Modifier.size(18.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(20.dp))
                        .tactileClickable { openUrl("https://x.com/BalramSinghJa11") }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("X (Twitter)", style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)
                        Text("@BalramSinghJa11", style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.OpusTeal)
                    }
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Open X", tint = LowKeyColors.InkSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun SubpageHeader(
    title: String,
    eyebrow: String,
    onBack: () -> Unit
) {
    val palette = LocalDynamicPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .liquidGlassPill()
                .tactileClickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = LowKeyColors.InkPrimary)
        }
        Column {
            Text(eyebrow, style = MaterialTheme.typography.labelSmall, color = palette.tertiaryAccent)
            Text(title, style = MaterialTheme.typography.headlineLarge, color = LowKeyColors.InkPrimary)
        }
    }
}

@Composable
private fun ToggleGlassRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = accent)
        )
    }
}

@Composable
private fun ProfileQualitySelector(
    title: String,
    selected: AudioQualityTier,
    accent: Color,
    onSelect: (AudioQualityTier) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkSecondary)
        AudioQualityTier.entries.forEach { tier ->
            val isSelected = tier == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(16.dp),
                        tintColor = if (isSelected) accent else LowKeyColors.GlassTintDark,
                        tintAlpha = if (isSelected) 0.22f else 0.44f,
                        shadowElevation = 0.dp
                    )
                    .tactileClickable { onSelect(tier) }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tier.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isSelected) LowKeyColors.InkPrimary else LowKeyColors.InkSecondary
                    )
                    Text(
                        text = tier.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkTertiary
                    )
                }
                if (isSelected) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}
