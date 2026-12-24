package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.components.ControlDeck
import com.example.ui.components.FakePrankOverlay
import com.example.ui.components.SahurCharacterStage
import com.example.ui.state.SahurMood
import com.example.ui.state.SahurUiState
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.EspressoDeep
import com.example.ui.theme.LanternAmber
import com.example.ui.theme.LanternAmberBright
import com.example.ui.theme.MahoganyCard
import com.example.ui.theme.WarmBorder
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun SahurScreen(
    viewModel: SahurViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.enableAutoListen()
        } else {
            viewModel.onMicPermissionDenied()
        }
    }

    // Safely check/enable auto-listen only after Activity settles to avoid cold-start crashes
    LaunchedEffect(Unit) {
        delay(550L)
        val granted = try {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
        if (granted) {
            viewModel.enableAutoListen()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onHostPaused()
                Lifecycle.Event.ON_RESUME -> {
                    val granted = try {
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                    } catch (_: Throwable) {
                        false
                    }
                    viewModel.onHostResumed(granted)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val handleToggleAutoListen: () -> Unit = {
        if (state.isAutoListenEnabled) {
            viewModel.disableAutoListen()
        } else {
            val granted = try {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
            } catch (_: Throwable) {
                false
            }
            if (granted) {
                viewModel.enableAutoListen()
            } else {
                try {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } catch (_: Throwable) {
                    viewModel.onMicPermissionDenied()
                }
            }
        }
    }

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(state.screenShakeTrigger) {
        if (state.screenShakeTrigger > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val pattern = listOf(-18f, 18f, -14f, 12f, -8f, 6f, 0f)
            pattern.forEach { target ->
                shakeOffset.animateTo(target, tween(38))
            }
        }
    }

    // Solid clean background matching the character image's exact #100D08 backdrop;
    // shifts smoothly to dark crimson during the prank anger beat.
    val bgColor by animateColorAsState(
        targetValue = if (state.isRoomDarkened || state.mood == SahurMood.ANGRY) {
            CrimsonDeep
        } else {
            EspressoDeep
        },
        animationSpec = tween(360),
        label = "bgColor",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TopHudBar(
                state = state,
                onToggleMute = viewModel::onToggleMute,
            )

            SpeechBubbleArea(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )

            SahurCharacterStage(
                state = state,
                onPoke = viewModel::onPoke,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(10.dp))

            ControlDeck(
                state = state,
                onToggleAutoListen = handleToggleAutoListen,
                onPitchToggle = viewModel::onTogglePitchMode,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }

        // 100% fake classic Android-style prank pop-up overlay
        FakePrankOverlay(
            promptType = state.activePrankPrompt,
            onDismissChoice = viewModel::dismissFakePrankModal,
        )
    }
}

@Composable
private fun TopHudBar(
    state: SahurUiState,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = if (state.isRoomDarkened) CrimsonGlow else LanternAmberBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            AnimatedVisibility(visible = state.comboCount >= 2) {
                Text(
                    text = stringResource(R.string.hud_combo_format, state.comboCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = LanternAmberBright,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = MahoganyCard.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, WarmBorder.copy(alpha = 0.7f)),
        ) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("mute_toggle_button"),
            ) {
                Icon(
                    imageVector = if (state.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(
                        if (state.isMuted) R.string.cd_sound_off else R.string.cd_sound_on,
                    ),
                    tint = if (state.isMuted) MaterialTheme.colorScheme.onSurfaceVariant else LanternAmberBright,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun SpeechBubbleArea(
    state: SahurUiState,
    modifier: Modifier = Modifier,
) {
    val resolvedText = when {
        state.speechText.isNotBlank() -> state.speechText
        state.speechResId != null -> stringResource(state.speechResId)
        else -> ""
    }

    Box(
        modifier = modifier.height(50.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = resolvedText.isNotBlank(),
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.86f),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.9f),
        ) {
            val isAngry = state.mood == SahurMood.ANGRY
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isAngry) CrimsonDeep.copy(alpha = 0.94f) else MahoganyCard.copy(alpha = 0.92f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isAngry) CrimsonAlert else LanternAmber.copy(alpha = 0.65f),
                ),
                shadowElevation = 8.dp,
            ) {
                Text(
                    text = resolvedText,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isAngry) CrimsonGlow else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}
