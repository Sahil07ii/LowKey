package com.lowkey.music.ui.screens.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lowkey.music.domain.model.ArtistTarget
import com.lowkey.music.domain.model.StatsFilter
import com.lowkey.music.ui.components.BespokeArtwork
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.LowKeyTextStyles
import com.lowkey.music.ui.theme.liquidGlass
import com.lowkey.music.ui.theme.liquidGlassPill
import com.lowkey.music.ui.theme.tactileClickable

@Composable
fun StatsScreen(
    onBack: () -> Unit,
    onOpenArtist: (ArtistTarget) -> Unit,
    bottomContentPadding: Dp,
    viewModel: StatsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalDynamicPalette.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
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
                    Text("LISTENING INSIGHTS", style = MaterialTheme.typography.labelSmall, color = palette.tertiaryAccent)
                    Text("Your Statistics", style = MaterialTheme.typography.headlineLarge, color = LowKeyColors.InkPrimary)
                }
            }
        }

        item(key = "summary_grid") {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMetricCard(
                        value = "${uiState.totalMinutes} min",
                        label = "Time Listened",
                        accent = palette.tertiaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        value = "${uiState.totalTracksListened}",
                        label = "Tracks Played",
                        accent = LowKeyColors.OpusTeal,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMetricCard(
                        value = "${uiState.uniqueArtists}",
                        label = "Artists",
                        accent = LowKeyColors.HiResGold,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        value = "${uiState.uniqueAlbums}",
                        label = "Albums",
                        accent = LowKeyColors.WarmAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "filters") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(StatsFilter.entries, key = { it.name }) { filter ->
                    val selected = uiState.activeFilter == filter
                    Box(
                        modifier = Modifier
                            .liquidGlassPill(isSelected = selected, accentColor = palette.tertiaryAccent)
                            .tactileClickable { viewModel.selectFilter(filter) }
                            .padding(horizontal = 15.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) LowKeyColors.InkPrimary else LowKeyColors.InkSecondary
                        )
                    }
                }
            }
        }

        if (uiState.rankedItems.isEmpty()) {
            item(key = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .liquidGlass(shape = RoundedCornerShape(20.dp))
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Listen to tracks for at least a few seconds to populate your personal stats.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkSecondary
                    )
                }
            }
        } else {
            itemsIndexed(uiState.rankedItems, key = { _, item -> item.id }) { index, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .liquidGlass(shape = RoundedCornerShape(18.dp), shadowElevation = 4.dp)
                        .tactileClickable(enabled = item.sampleTrack != null || uiState.activeFilter == StatsFilter.TOP_ARTISTS) {
                            if (uiState.activeFilter == StatsFilter.TOP_ARTISTS) {
                                onOpenArtist(
                                    ArtistTarget(
                                        artistId = item.sampleTrack?.artistId,
                                        artistName = item.title,
                                        artworkUrl = item.artworkUrl
                                    )
                                )
                            } else {
                                item.sampleTrack?.let(viewModel::playTrack)
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${index + 1}",
                        style = LowKeyTextStyles.TabularTimer,
                        color = if (index < 3) palette.tertiaryAccent else LowKeyColors.InkTertiary,
                        modifier = Modifier.width(30.dp)
                    )
                    BespokeArtwork(
                        artworkUrl = item.artworkUrl,
                        contentDescription = item.title,
                        cornerRadius = 11.dp,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = LowKeyColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LowKeyColors.InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetricCard(
    value: String,
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .liquidGlass(
                shape = RoundedCornerShape(20.dp),
                tintColor = accent,
                tintAlpha = 0.14f,
                shadowElevation = 6.dp
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
            color = LowKeyColors.InkPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = LowKeyColors.InkSecondary
        )
    }
}
