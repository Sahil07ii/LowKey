package com.lowkey.music.ui.screens.playlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.lowkey.music.domain.model.PlaylistSummary
import com.lowkey.music.domain.model.Track
import com.lowkey.music.ui.components.BespokeArtwork
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.liquidGlass
import com.lowkey.music.ui.theme.liquidGlassPill
import com.lowkey.music.ui.theme.tactileClickable

@Composable
fun AddToPlaylistSheet(
    track: Track,
    playlists: List<PlaylistSummary>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (PlaylistSummary) -> Unit,
    onCreateAndAdd: (String) -> Unit
) {
    val palette = LocalDynamicPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreate by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LowKeyColors.Obsidian,
        contentColor = LowKeyColors.InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Add to Playlist", style = MaterialTheme.typography.headlineMedium, color = LowKeyColors.InkPrimary)
                    Text(track.title, style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
                }
                Row(
                    modifier = Modifier
                        .liquidGlassPill(isSelected = true, accentColor = palette.tertiaryAccent)
                        .tactileClickable { showCreate = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = LowKeyColors.InkPrimary, modifier = Modifier.size(16.dp))
                    Text("New", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.InkPrimary)
                }
            }

            val localPlaylists = playlists.filter { it.id.startsWith("local_") }
            if (localPlaylists.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(16.dp))
                        .tactileClickable { showCreate = true }
                        .padding(18.dp)
                ) {
                    Text(
                        text = "No personal playlists yet. Tap here to create one!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkSecondary
                    )
                }
            } else {
                localPlaylists.forEach { playlist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(16.dp), shadowElevation = 0.dp)
                            .tactileClickable { onSelectPlaylist(playlist) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BespokeArtwork(
                            artworkUrl = playlist.artworkUrl,
                            contentDescription = playlist.title,
                            cornerRadius = 10.dp,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(playlist.title, style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
                            Text("${playlist.trackCount} tracks", style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
                        }
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, tint = palette.tertiaryAccent)
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreatePlaylistDialog(
            onDismiss = { showCreate = false },
            onCreate = { name ->
                showCreate = false
                onCreateAndAdd(name)
            }
        )
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    val palette = LocalDynamicPalette.current
    var name by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(24.dp),
                    tintColor = LowKeyColors.Obsidian,
                    tintAlpha = 0.90f
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Create Playlist",
                style = MaterialTheme.typography.headlineMedium,
                color = LowKeyColors.InkPrimary
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .liquidGlass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.6f, shadowElevation = 0.dp)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (name.isEmpty()) {
                    Text(
                        text = "Playlist title…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = LowKeyColors.InkTertiary
                    )
                }
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = LowKeyColors.InkPrimary),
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
                        .liquidGlassPill()
                        .tactileClickable(onClick = onDismiss)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.InkSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .liquidGlassPill(isSelected = true, accentColor = palette.tertiaryAccent)
                        .tactileClickable(enabled = name.isNotBlank()) {
                            onCreate(name.trim())
                        }
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                ) {
                    Text("Create", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.InkPrimary)
                }
            }
        }
    }
}
