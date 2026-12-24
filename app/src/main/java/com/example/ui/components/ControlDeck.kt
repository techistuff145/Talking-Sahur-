package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.state.SahurUiState
import com.example.ui.state.VoicePitchMode
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.EspressoDeep
import com.example.ui.theme.LanternAmber
import com.example.ui.theme.LanternAmberBright
import com.example.ui.theme.MahoganyCard
import com.example.ui.theme.MahoganyRaised
import com.example.ui.theme.WarmBorder

/**
 * Minimal Talking Tom-style floating bottom controls:
 * - Auto-mic indicator/toggle button (pulses live with voice RMS)
 * - Voice pitch mode toggle (Chipmunk / Cursed)
 * The prank pop-up now triggers exclusively when Sahur hears rude/insult words.
 */
@Composable
fun ControlDeck(
    state: SahurUiState,
    onToggleAutoListen: () -> Unit,
    onPitchToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseTransition = rememberInfiniteTransition(label = "mic_pulse")
    val idlePulse by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (state.isListening) 1.08f else 1f,
        animationSpec = infiniteRepeatable(tween(580), RepeatMode.Reverse),
        label = "pulseScale",
    )
    val rawRms = if (state.isListening && state.micRmsLevel.isFinite()) state.micRmsLevel else 0f
    val liveScale = (idlePulse + rawRms * 0.14f).let {
        if (it.isFinite()) it.coerceIn(0.95f, 1.30f) else 1f
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = if (state.isListening || state.isAutoListenEnabled) {
                    LanternAmber
                } else {
                    MahoganyCard.copy(alpha = 0.88f)
                },
                border = BorderStroke(
                    1.dp,
                    if (state.isListening) LanternAmberBright else WarmBorder.copy(alpha = 0.7f),
                ),
                shadowElevation = 6.dp,
                modifier = Modifier.scale(liveScale),
            ) {
                IconButton(
                    onClick = onToggleAutoListen,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("hold_to_speak_button"),
                ) {
                    Icon(
                        imageVector = when {
                            state.isListening || state.isSpeaking -> Icons.Rounded.GraphicEq
                            state.isAutoListenEnabled -> Icons.Rounded.Mic
                            else -> Icons.Rounded.MicOff
                        },
                        contentDescription = stringResource(R.string.cd_hold_to_speak),
                        tint = if (state.isListening || state.isAutoListenEnabled) {
                            EspressoDeep
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MahoganyRaised.copy(alpha = 0.9f),
                border = BorderStroke(
                    1.dp,
                    if (state.pitchMode == VoicePitchMode.DEEP) CrimsonAlert.copy(alpha = 0.55f) else WarmBorder.copy(alpha = 0.7f),
                ),
                shadowElevation = 6.dp,
            ) {
                IconButton(
                    onClick = onPitchToggle,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("pitch_toggle_chip"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = stringResource(R.string.cd_pitch_toggle),
                        tint = if (state.pitchMode == VoicePitchMode.DEEP) CrimsonGlow else LanternAmberBright,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        AnimatedVisibility(visible = state.micStatusMessageRes != null) {
            state.micStatusMessageRes?.let { resId ->
                Text(
                    text = stringResource(resId),
                    style = MaterialTheme.typography.labelSmall,
                    color = LanternAmberBright,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
