package com.lowkey.music.ui.screens.playlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lowkey.music.domain.model.PlaylistSummary
import com.lowkey.music.ui.components.BespokeArtwork
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.LowKeyTextStyles
import com.lowkey.music.ui.theme.liquidGlass
import com.lowkey.music.ui.theme.liquidGlassPill
import com.lowkey.music.ui.theme.tactileClickable

private val AI_STARTER_PROMPTS = listOf(
    "Late night rain drive Hindi lo-fi",
    "High energy Punjabi gym workout",
    "90s Bollywood romantic nostalgia",
    "Deep coding focus synthwave beats",
    "Sad midnight acoustic heartbreak",
    "Weekend house & Bollywood party"
)

@Composable
fun AiPlaylistSheet(
    onDismiss: () -> Unit,
    onSavedPlaylist: (PlaylistSummary) -> Unit,
    viewModel: AiPlaylistViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedKey by viewModel.savedGeminiKey.collectAsStateWithLifecycle()
    val palette = LocalDynamicPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showKeyConfig by remember { mutableStateOf(false) }
    var keyDraft by remember(savedKey) { mutableStateOf(savedKey.orEmpty()) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .liquidGlassPill(isSelected = true, accentColor = palette.tertiaryAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = LowKeyColors.HiResGold)
                    }
                    Column {
                        Text("AI Playlist Studio", style = MaterialTheme.typography.headlineMedium, color = LowKeyColors.InkPrimary)
                        Text("Describe any mood, scene, era or artist", style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
                    }
                }

                Box(
                    modifier = Modifier
                        .liquidGlassPill(isSelected = !savedKey.isNullOrBlank(), accentColor = LowKeyColors.OpusTeal)
                        .tactileClickable { showKeyConfig = !showKeyConfig }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = LowKeyColors.OpusTeal, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (savedKey.isNullOrBlank()) "API" else "Gemini",
                            style = LowKeyTextStyles.TabularBadge,
                            color = LowKeyColors.OpusTeal
                        )
                    }
                }
            }

            if (showKeyConfig) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(18.dp), tintAlpha = 0.48f)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Optional Gemini API Key", style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
                    Text(
                        "Works out-of-the-box with built-in AI curation. Optionally add a Google AI Studio key for Gemini LLM curation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkSecondary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .liquidGlass(shape = RoundedCornerShape(12.dp), tintAlpha = 0.56f, shadowElevation = 0.dp)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (keyDraft.isEmpty()) {
                            Text("AIza… (optional)", style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkTertiary)
                        }
                        BasicTextField(
                            value = keyDraft,
                            onValueChange = { keyDraft = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = LowKeyColors.InkPrimary),
                            cursorBrush = SolidColor(palette.tertiaryAccent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Box(
                            modifier = Modifier
                                .liquidGlassPill(isSelected = true, accentColor = LowKeyColors.OpusTeal)
                                .tactileClickable {
                                    viewModel.saveGeminiKey(keyDraft)
                                    showKeyConfig = false
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Save Key", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.InkPrimary)
                        }
                    }
                }
            }

            // Prompt Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(18.dp),
                        tintColor = palette.primaryGlow,
                        tintAlpha = 0.22f
                    )
                    .padding(14.dp),
                contentAlignment = Alignment.TopStart
            ) {
                if (uiState.prompt.isEmpty()) {
                    Text(
                        text = "e.g. Late night Bollywood lo-fi drive in the rain with Arijit vibes…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = LowKeyColors.InkTertiary
                    )
                }
                BasicTextField(
                    value = uiState.prompt,
                    onValueChange = viewModel::onPromptChanged,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = LowKeyColors.InkPrimary),
                    cursorBrush = SolidColor(palette.tertiaryAccent),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Starter Prompt Pills
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(AI_STARTER_PROMPTS, key = { it }) { starter ->
                    Box(
                        modifier = Modifier
                            .liquidGlassPill()
                            .tactileClickable { viewModel.onPromptChanged(starter) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(starter, style = MaterialTheme.typography.labelMedium, color = LowKeyColors.InkSecondary)
                    }
                }
            }

            // Song Count + Taste Blending
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tracks", style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 20, 25).forEach { count ->
                        val selected = uiState.targetCount == count
                        Box(
                            modifier = Modifier
                                .liquidGlassPill(isSelected = selected, accentColor = palette.tertiaryAccent)
                                .tactileClickable { viewModel.onTargetCountChanged(count) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "$count",
                                style = LowKeyTextStyles.TabularBadge,
                                color = if (selected) LowKeyColors.InkPrimary else LowKeyColors.InkSecondary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(16.dp), shadowElevation = 0.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Personalize with my taste", style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
                    Text("Blend favorite artists & liked songs", style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
                }
                Switch(
                    checked = uiState.blendPersonalTaste,
                    onCheckedChange = viewModel::onBlendTasteChanged,
                    colors = SwitchDefaults.colors(checkedTrackColor = palette.tertiaryAccent)
                )
            }

            // Generate Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassPill(
                        isSelected = uiState.prompt.isNotBlank(),
                        accentColor = palette.tertiaryAccent
                    )
                    .tactileClickable(enabled = uiState.prompt.isNotBlank() && !uiState.isGenerating) {
                        viewModel.generate()
                    }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.isGenerating) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LowKeyColors.InkPrimary)
                        Text(uiState.statusStage.ifBlank { "Generating…" }, style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = LowKeyColors.HiResGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (uiState.generatedTracks.isEmpty()) "Generate Playlist" else "Regenerate Playlist",
                            style = MaterialTheme.typography.titleSmall,
                            color = LowKeyColors.InkPrimary
                        )
                    }
                }
            }

            uiState.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.CrimsonGlow)
            }

            // Generated Playlist Preview
            if (uiState.generatedTracks.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(22.dp), tintColor = LowKeyColors.OpusTeal, tintAlpha = 0.14f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("GENERATED PREVIEW", style = LowKeyTextStyles.TabularBadge, color = LowKeyColors.OpusTeal)
                        IconButton(onClick = viewModel::generate, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate", tint = LowKeyColors.InkSecondary, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Editable Playlist Title
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .liquidGlass(shape = RoundedCornerShape(12.dp), tintAlpha = 0.50f, shadowElevation = 0.dp)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = uiState.generatedTitle,
                            onValueChange = viewModel::onGeneratedTitleChanged,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(color = LowKeyColors.InkPrimary),
                            cursorBrush = SolidColor(palette.tertiaryAccent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .liquidGlassPill()
                                .tactileClickable { viewModel.playAllGenerated() }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = LowKeyColors.InkPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Play Now", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.InkPrimary)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .liquidGlassPill(isSelected = true, accentColor = LowKeyColors.OpusTeal)
                                .tactileClickable {
                                    viewModel.savePlaylistToLibrary { saved ->
                                        onSavedPlaylist(saved)
                                    }
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = LowKeyColors.InkPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save Playlist", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.InkPrimary)
                        }
                    }

                    uiState.generatedTracks.forEach { track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.42f, shadowElevation = 0.dp)
                                .tactileClickable { viewModel.previewTrack(track) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BespokeArtwork(track.artworkUrl, track.title, cornerRadius = 8.dp, modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(
                                onClick = { viewModel.removeGeneratedTrack(track.id) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = LowKeyColors.InkTertiary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
