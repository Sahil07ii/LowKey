package com.lowkey.music.ui.screens.jam

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.WifiFind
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lowkey.music.domain.model.Track
import com.lowkey.music.jam.JamRole
import com.lowkey.music.jam.JamUiState
import com.lowkey.music.ui.components.BespokeArtwork
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.LowKeyTextStyles
import com.lowkey.music.ui.theme.liquidGlass
import com.lowkey.music.ui.theme.liquidGlassPill
import com.lowkey.music.ui.theme.tactileClickable

@Composable
fun JamSheet(
    onDismiss: () -> Unit,
    viewModel: JamViewModel = hiltViewModel()
) {
    val jamState by viewModel.jamState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    DisposableEffect(jamState.role) {
        if (jamState.role == JamRole.NONE) {
            viewModel.startDiscovery()
        }
        onDispose {
            if (jamState.role == JamRole.NONE) {
                viewModel.stopDiscovery()
            }
        }
    }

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
            if (jamState.role == JamRole.NONE) {
                JamLobbyContent(
                    jamState = jamState,
                    onStartHost = viewModel::startHostJam,
                    onJoinByCode = viewModel::joinByCode,
                    onJoinDiscovered = viewModel::joinDiscovered,
                    onRefreshDiscovery = viewModel::startDiscovery
                )
            } else {
                JamActiveRoomContent(
                    jamState = jamState,
                    searchQuery = searchQuery,
                    searchResults = searchResults,
                    isSearching = isSearching,
                    onSearchQueryChange = viewModel::onSearchQueryChanged,
                    onToggleGuestControls = viewModel::setAllowGuestControls,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                    onPlayTrack = viewModel::playTrackInJam,
                    onAddTrack = viewModel::addTrackToJam,
                    onSendReaction = viewModel::sendReaction,
                    onLeave = viewModel::leaveJam
                )
            }
        }
    }
}

@Composable
private fun JamLobbyContent(
    jamState: JamUiState,
    onStartHost: (roomName: String, hostName: String) -> Unit,
    onJoinByCode: (codeOrIp: String, displayName: String) -> Unit,
    onJoinDiscovered: (com.lowkey.music.jam.DiscoveredJam, displayName: String) -> Unit,
    onRefreshDiscovery: () -> Unit
) {
    val palette = LocalDynamicPalette.current
    var displayName by remember(jamState.myDisplayName) { mutableStateOf(jamState.myDisplayName) }
    var roomName by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .liquidGlassPill(isSelected = true, accentColor = LowKeyColors.OpusTeal),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Group, contentDescription = null, tint = LowKeyColors.OpusTeal)
        }
        Column {
            Text("LowKey Jam", style = MaterialTheme.typography.headlineMedium, color = LowKeyColors.InkPrimary)
            Text("Listen together in real-time over Wi-Fi or Hotspot", style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
        }
    }

    jamState.errorMessage?.let { err ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(shape = RoundedCornerShape(16.dp), tintColor = LowKeyColors.CrimsonGlow, tintAlpha = 0.22f, shadowElevation = 0.dp)
                .padding(12.dp)
        ) {
            Text(err, style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkPrimary)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Your Name", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.InkSecondary)
        GlassInputField(
            value = displayName,
            onValueChange = { displayName = it },
            placeholder = "Enter display name…"
        )
    }

    // Host Jam Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                tintColor = palette.primaryGlow,
                tintAlpha = 0.22f
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Start a Jam", style = MaterialTheme.typography.titleLarge, color = LowKeyColors.InkPrimary)
        Text(
            "Host a live listening session. Friends on the same Wi-Fi or Hotspot can auto-discover or join with your Jam Code.",
            style = MaterialTheme.typography.bodyMedium,
            color = LowKeyColors.InkSecondary
        )
        GlassInputField(
            value = roomName,
            onValueChange = { roomName = it },
            placeholder = "Room name (e.g. Late Night Vibes)…"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassPill(isSelected = true, accentColor = palette.tertiaryAccent)
                .tactileClickable { onStartHost(roomName, displayName) }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Start Hosting Jam", style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
        }
    }

    // Join Jam Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Join a Jam", style = MaterialTheme.typography.titleLarge, color = LowKeyColors.InkPrimary)
            Row(
                modifier = Modifier
                    .liquidGlassPill()
                    .tactileClickable { onRefreshDiscovery() }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.WifiFind, contentDescription = null, tint = LowKeyColors.OpusTeal, modifier = Modifier.size(14.dp))
                Text(if (jamState.isScanning) "Scanning…" else "Scan", style = LowKeyTextStyles.TabularBadge, color = LowKeyColors.OpusTeal)
            }
        }

        if (jamState.discoveredJams.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Nearby Jams", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.OpusTeal)
                jamState.discoveredJams.forEach { jam ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(16.dp), tintColor = LowKeyColors.OpusTeal, tintAlpha = 0.16f, shadowElevation = 0.dp)
                            .tactileClickable { onJoinDiscovered(jam, displayName) }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(jam.roomName, style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
                            Text("Hosted by ${jam.hostName} • ${jam.jamCode}", style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
                        }
                        Box(
                            modifier = Modifier
                                .liquidGlassPill(isSelected = true, accentColor = LowKeyColors.OpusTeal)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Join", style = MaterialTheme.typography.labelLarge, color = LowKeyColors.InkPrimary)
                        }
                    }
                }
            }
        }

        GlassInputField(
            value = joinCode,
            onValueChange = { joinCode = it },
            placeholder = "Enter Jam Code (LK-...) or IP:Port…"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassPill(isSelected = joinCode.isNotBlank(), accentColor = LowKeyColors.OpusTeal)
                .tactileClickable(enabled = joinCode.isNotBlank() && !jamState.isConnecting) {
                    onJoinByCode(joinCode, displayName)
                }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (jamState.isConnecting) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LowKeyColors.InkPrimary)
            } else {
                Text("Join with Code", style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
            }
        }
    }
}

@Composable
private fun JamActiveRoomContent(
    jamState: JamUiState,
    searchQuery: String,
    searchResults: List<Track>,
    isSearching: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onToggleGuestControls: (Boolean) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onAddTrack: (Track) -> Unit,
    onSendReaction: (String) -> Unit,
    onLeave: () -> Unit
) {
    val palette = LocalDynamicPalette.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val isHost = jamState.role == JamRole.HOST
    val canControl = isHost || jamState.allowGuestControls

    // Live Jam Header Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                tintColor = LowKeyColors.OpusTeal,
                tintAlpha = 0.20f
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.RadioButtonChecked, contentDescription = null, tint = LowKeyColors.CrimsonGlow, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (isHost) "HOSTING JAM" else "LISTENING IN JAM",
                        style = LowKeyTextStyles.TabularBadge,
                        color = LowKeyColors.OpusTeal
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = jamState.roomName.ifBlank { "Jam Session" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = LowKeyColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .liquidGlassPill(isSelected = true, accentColor = LowKeyColors.CrimsonGlow)
                    .tactileClickable { onLeave() }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = if (isHost) "End Jam" else "Leave",
                    style = MaterialTheme.typography.labelLarge,
                    color = LowKeyColors.InkPrimary
                )
            }
        }

        // Jam Code & Share row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.42f, shadowElevation = 0.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("JAM CODE (${jamState.hostAddress}:${jamState.port})", style = MaterialTheme.typography.labelSmall, color = LowKeyColors.InkTertiary)
                Text(jamState.jamCode, style = LowKeyTextStyles.TabularTimer, color = LowKeyColors.OpusTeal)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(jamState.jamCode)) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Jam Code", tint = LowKeyColors.InkPrimary, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Join my LowKey Music Jam '${jamState.roomName}'! Code: ${jamState.jamCode} (or ${jamState.hostAddress}:${jamState.port})"
                            )
                        }
                        context.startActivity(Intent.createChooser(intent, "Invite to Jam"))
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share Jam", tint = LowKeyColors.InkPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (isHost) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Allow guests to control playback", style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary)
                Switch(
                    checked = jamState.allowGuestControls,
                    onCheckedChange = onToggleGuestControls,
                    colors = SwitchDefaults.colors(checkedTrackColor = LowKeyColors.OpusTeal)
                )
            }
        }

        // Participants strip
        Text(
            text = "Listeners (${jamState.participants.size})",
            style = MaterialTheme.typography.labelLarge,
            color = LowKeyColors.InkSecondary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(jamState.participants, key = { it.id }) { person ->
                Row(
                    modifier = Modifier
                        .liquidGlassPill(isSelected = person.isHost, accentColor = palette.tertiaryAccent)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = if (person.isHost) palette.tertiaryAccent else LowKeyColors.OpusTeal,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (person.isHost) "${person.name} (Host)" else person.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = LowKeyColors.InkPrimary
                    )
                }
            }
        }
    }

    // Current Jam Track Card
    jamState.currentTrack?.let { current ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(shape = RoundedCornerShape(18.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BespokeArtwork(
                artworkUrl = current.artworkUrl,
                contentDescription = current.title,
                cornerRadius = 12.dp,
                modifier = Modifier.size(52.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(current.title, style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(current.artist, style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (canControl) {
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (jamState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = LowKeyColors.InkPrimary
                    )
                }
                IconButton(onClick = onSkipNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Skip Next", tint = LowKeyColors.InkPrimary)
                }
            }
        }
    }

    // Live Reactions Bar
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf("🔥", "❤️", "🎧", "✨", "🙌").forEach { emoji ->
            Box(
                modifier = Modifier
                    .liquidGlassPill()
                    .tactileClickable { onSendReaction(emoji) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    if (jamState.recentReactions.isNotEmpty()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(jamState.recentReactions.reversed(), key = { it.id }) { r ->
                Box(
                    modifier = Modifier
                        .liquidGlassPill(isSelected = true, accentColor = palette.primaryGlow)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${r.senderName}: ${r.emoji}",
                        style = MaterialTheme.typography.labelMedium,
                        color = LowKeyColors.InkPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }

    // Add Song to Jam Search
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Add Songs to Jam Queue", style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .liquidGlass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.52f, shadowElevation = 0.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.tertiaryAccent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Search song to queue for everyone…", style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkTertiary)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = LowKeyColors.InkPrimary),
                    cursorBrush = SolidColor(palette.tertiaryAccent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = LowKeyColors.InkSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (isSearching) {
            Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = palette.tertiaryAccent)
            }
        } else if (searchResults.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                searchResults.take(6).forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(14.dp), shadowElevation = 0.dp)
                            .tactileClickable { onAddTrack(track) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BespokeArtwork(track.artworkUrl, track.title, cornerRadius = 8.dp, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(LowKeyColors.OpusTeal.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Queue", tint = LowKeyColors.OpusTeal, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    // Shared Queue Preview
    if (jamState.queue.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Shared Queue (${jamState.queue.size})", style = MaterialTheme.typography.titleMedium, color = LowKeyColors.InkPrimary)
            jamState.queue.take(15).forEach { track ->
                val isCurrent = track.id == jamState.currentTrack?.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(14.dp),
                            tintColor = if (isCurrent) palette.primaryGlow else LowKeyColors.GlassTintDark,
                            tintAlpha = if (isCurrent) 0.26f else 0.42f,
                            shadowElevation = 0.dp
                        )
                        .tactileClickable(enabled = canControl) { onPlayTrack(track) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BespokeArtwork(track.artworkUrl, track.title, cornerRadius = 8.dp, modifier = Modifier.size(38.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            track.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isCurrent) palette.tertiaryAccent else LowKeyColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = LowKeyColors.InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    val palette = LocalDynamicPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .liquidGlass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.54f, shadowElevation = 0.dp)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = LowKeyColors.InkTertiary)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = LowKeyColors.InkPrimary),
            cursorBrush = SolidColor(palette.tertiaryAccent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
