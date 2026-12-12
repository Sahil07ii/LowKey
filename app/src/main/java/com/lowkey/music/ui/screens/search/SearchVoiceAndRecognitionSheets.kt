package com.lowkey.music.ui.screens.search

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lowkey.music.data.remote.recognition.RecognizedSongResult
import com.lowkey.music.data.remote.recognition.SongRecognitionState
import com.lowkey.music.ui.components.BespokeArtwork
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.LowKeyTextStyles
import com.lowkey.music.ui.theme.liquidGlass
import com.lowkey.music.ui.theme.liquidGlassPill
import com.lowkey.music.ui.theme.tactileClickable
import java.util.Locale

@Composable
fun VoiceSearchDialog(
    onResult: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalDynamicPalette.current
    var partialTranscript by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("Speak a song, artist, or lyrics…") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var restartKey by remember { mutableStateOf(0) }

    val fallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val matches = activityResult.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                onResult(spoken)
            } else {
                onDismiss()
            }
        } else {
            onDismiss()
        }
    }

    DisposableEffect(restartKey) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a song or artist name")
            }
            val started = runCatching {
                fallbackLauncher.launch(intent)
                true
            }.getOrDefault(false)
            if (!started) {
                errorMessage = "Speech recognition service is not available on this device."
            }
            return@DisposableEffect onDispose { }
        }

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                errorMessage = null
                statusText = "Listening… Speak now"
            }

            override fun onBeginningOfSpeech() {
                statusText = "Hearing your voice…"
            }

            override fun onRmsChanged(rmsdB: Float) {
                rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                statusText = "Searching YouTube Music…"
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that. Tap Try Again and speak clearly."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during voice recognition."
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                    else -> "Voice search failed (code $error). Try again."
                }
                errorMessage = msg
            }

            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isNotBlank()) {
                    onResult(spoken)
                } else {
                    errorMessage = "No speech detected. Please try again."
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    partialTranscript = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }

        recognizer.setRecognitionListener(listener)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching { recognizer.startListening(intent) }.onFailure {
            errorMessage = "Could not start voice search."
        }

        onDispose {
            runCatching { recognizer.cancel() }
            runCatching { recognizer.destroy() }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "voice_pulse")
    val idlePulse by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_idle_pulse"
    )
    val smoothScale by animateFloatAsState(
        targetValue = if (errorMessage != null) 1f else (idlePulse + rmsLevel * 0.28f),
        label = "voice_scale"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .liquidGlass(
                    shape = RoundedCornerShape(28.dp),
                    tintColor = Color(0xFF101422),
                    tintAlpha = 0.88f,
                    shadowElevation = 24.dp
                )
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Voice Search",
                style = MaterialTheme.typography.headlineMedium,
                color = LowKeyColors.InkPrimary
            )

            Box(
                modifier = Modifier.size(112.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .scale(smoothScale)
                        .clip(CircleShape)
                        .background(palette.tertiaryAccent.copy(alpha = 0.18f))
                        .border(1.5.dp, palette.tertiaryAccent.copy(alpha = 0.45f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(palette.tertiaryAccent, palette.primaryGlow)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Microphone",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Text(
                text = errorMessage ?: if (partialTranscript.isNotBlank()) "\"$partialTranscript\"" else statusText,
                style = if (partialTranscript.isNotBlank() && errorMessage == null) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                color = if (errorMessage != null) LowKeyColors.CrimsonGlow else LowKeyColors.InkPrimary,
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlassPill()
                        .tactileClickable(onClick = onDismiss)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                        color = LowKeyColors.InkSecondary
                    )
                }

                if (errorMessage != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlassPill(isSelected = true, accentColor = palette.tertiaryAccent)
                            .tactileClickable {
                                errorMessage = null
                                partialTranscript = ""
                                restartKey++
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Try Again",
                            style = MaterialTheme.typography.labelLarge,
                            color = LowKeyColors.InkPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SongRecognitionDialog(
    state: SongRecognitionState,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onPlayFound: (RecognizedSongResult) -> Unit,
    onSearchFound: (RecognizedSongResult) -> Unit
) {
    if (state is SongRecognitionState.Idle) return
    val palette = LocalDynamicPalette.current

    val pulseTransition = rememberInfiniteTransition(label = "rec_pulse")
    val ringPulse by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_ring"
    )

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .liquidGlass(
                    shape = RoundedCornerShape(28.dp),
                    tintColor = Color(0xFF0E1320),
                    tintAlpha = 0.90f,
                    shadowElevation = 24.dp
                )
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (state) {
                is SongRecognitionState.Listening -> {
                    val ampScale by animateFloatAsState(
                        targetValue = ringPulse + state.amplitude * 0.35f,
                        label = "rec_amp_scale"
                    )
                    Text(
                        text = "Recognize Song",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LowKeyColors.InkPrimary
                    )
                    Text(
                        text = "Play music nearby and hold your phone close",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkSecondary,
                        textAlign = TextAlign.Center
                    )

                    Box(
                        modifier = Modifier.size(136.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(122.dp)
                                .scale(ampScale)
                                .clip(CircleShape)
                                .background(palette.tertiaryAccent.copy(alpha = 0.14f))
                                .border(1.5.dp, palette.tertiaryAccent.copy(alpha = 0.4f), CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(palette.tertiaryAccent, palette.primaryGlow)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = state.status,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LowKeyColors.InkPrimary
                        )
                        Text(
                            text = "${state.secondsRemaining}s",
                            style = LowKeyTextStyles.TabularBadge,
                            color = palette.tertiaryAccent
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassPill()
                            .tactileClickable(onClick = onCancel)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelLarge,
                            color = LowKeyColors.InkSecondary
                        )
                    }
                }

                is SongRecognitionState.Matching -> {
                    Text(
                        text = "Identifying Track…",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LowKeyColors.InkPrimary
                    )
                    CircularProgressIndicator(
                        color = palette.tertiaryAccent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(54.dp)
                    )
                    Text(
                        text = state.status,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassPill()
                            .tactileClickable(onClick = onCancel)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelLarge,
                            color = LowKeyColors.InkSecondary
                        )
                    }
                }

                is SongRecognitionState.Found -> {
                    val found = state.result
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = palette.tertiaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "SONG RECOGNIZED",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.tertiaryAccent
                        )
                    }

                    BespokeArtwork(
                        artworkUrl = found.matchedTrack?.artworkUrl ?: found.coverArtUrl,
                        contentDescription = found.title,
                        cornerRadius = 20.dp,
                        modifier = Modifier.size(144.dp)
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = found.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = LowKeyColors.InkPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = found.artist.ifBlank { "Unknown Artist" },
                            style = MaterialTheme.typography.bodyLarge,
                            color = LowKeyColors.InkSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(found.album, found.genre).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = LowKeyColors.InkTertiary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(palette.tertiaryAccent)
                                .tactileClickable { onPlayFound(found) }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Play Song",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.Black
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .liquidGlassPill()
                                .tactileClickable { onSearchFound(found) }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = LowKeyColors.InkPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "YT Results",
                                style = MaterialTheme.typography.labelLarge,
                                color = LowKeyColors.InkPrimary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .tactileClickable(onClick = onRetry)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = LowKeyColors.InkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Listen Again",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LowKeyColors.InkSecondary
                            )
                        }

                        Text(
                            text = "Close",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LowKeyColors.InkTertiary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .tactileClickable(onClick = onCancel)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                is SongRecognitionState.Error -> {
                    Text(
                        text = "No Match Found",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LowKeyColors.InkPrimary
                    )
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .liquidGlassPill()
                                .tactileClickable(onClick = onCancel)
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = LowKeyColors.InkSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .liquidGlassPill(isSelected = true, accentColor = palette.tertiaryAccent)
                                .tactileClickable(onClick = onRetry)
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Try Again",
                                style = MaterialTheme.typography.labelLarge,
                                color = LowKeyColors.InkPrimary
                            )
                        }
                    }
                }

                SongRecognitionState.Idle -> Unit
            }
        }
    }
}
