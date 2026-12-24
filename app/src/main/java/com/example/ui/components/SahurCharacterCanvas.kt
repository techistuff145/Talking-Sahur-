package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.state.BodyZone
import com.example.ui.state.PokeBurst
import com.example.ui.state.SahurMood
import com.example.ui.state.SahurUiState
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.LanternAmberBright
import com.example.ui.theme.SyneFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

// Exact aspect ratio of front-facing background-free Tung Tung Tung Sahur artwork (896 x 1200)
private const val SAHUR_IMAGE_ASPECT = 896f / 1200f

// Normalized landmark coordinates aligned precisely to the symmetrical front-facing image
private val LEFT_EYE_POS = Offset(0.440f, 0.200f)
private val RIGHT_EYE_POS = Offset(0.567f, 0.200f)
private val MOUTH_POS = Offset(0.505f, 0.308f)
private val BELLY_POS = Offset(0.505f, 0.520f)

private val EyelidWood = Color(0xFFB36D35)
private val MouthDark = Color(0xFF1E0903)

@Composable
fun SahurCharacterStage(
    state: SahurUiState,
    onPoke: (zone: BodyZone, normalizedX: Float, normalizedY: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val characterCd = stringResource(R.string.cd_sahur_character)
    val infinite = rememberInfiniteTransition(label = "sahur_idle")

    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe",
    )
    val ambientPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ambient",
    )

    val eyeBlink = remember { Animatable(0f) }
    LaunchedEffect(state.mood) {
        while (true) {
            delay(if (state.mood == SahurMood.ANGRY) 4600L else 3200L)
            eyeBlink.animateTo(1f, tween(70))
            eyeBlink.animateTo(0f, tween(110))
        }
    }

    val soundWave = remember { Animatable(1f) }
    LaunchedEffect(state.soundWaveTrigger) {
        if (state.soundWaveTrigger > 0) {
            soundWave.snapTo(0f)
            soundWave.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
    }

    val squashY by animateFloatAsState(
        targetValue = when (state.mood) {
            SahurMood.POKE_HEAD -> 0.90f
            SahurMood.POKE_BELLY -> 0.95f
            SahurMood.POKE_FEET -> 1.06f
            SahurMood.ANGRY -> 1.045f
            else -> 1f + breathe * 0.018f
        },
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium),
        label = "squashY",
    )
    val squashX by animateFloatAsState(
        targetValue = when (state.mood) {
            SahurMood.POKE_HEAD -> 1.08f
            SahurMood.POKE_BELLY -> 1.06f
            SahurMood.POKE_FEET -> 0.95f
            SahurMood.ANGRY -> 1.045f
            else -> 1f - breathe * 0.008f
        },
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium),
        label = "squashX",
    )
    val tiltDeg by animateFloatAsState(
        targetValue = when (state.mood) {
            SahurMood.POKE_HEAD -> -4.5f
            SahurMood.POKE_FEET -> 5.5f
            SahurMood.LISTENING -> 2.0f
            SahurMood.SMIRK -> -2.2f
            else -> sin(ambientPhase.toDouble()).toFloat() * 0.8f
        },
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow),
        label = "tiltDeg",
    )
    val hopY by animateFloatAsState(
        targetValue = when (state.mood) {
            SahurMood.POKE_FEET -> -24f
            SahurMood.ANGRY -> -8f
            else -> 0f
        },
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium),
        label = "hopY",
    )
    val angryGlow by animateFloatAsState(
        targetValue = if (state.mood == SahurMood.ANGRY || state.isRoomDarkened) 1f else 0f,
        animationSpec = tween(320),
        label = "angryGlow",
    )

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_sahur_front_1798150884399)
    } else {
        null
    }

    val moodColorFilter = remember(angryGlow) {
        if (angryGlow > 0.05f) {
            val matrix = ColorMatrix(
                floatArrayOf(
                    1f + angryGlow * 0.25f, 0f, 0f, 0f, angryGlow * 18f,
                    0f, 1f - angryGlow * 0.58f, 0f, 0f, 0f,
                    0f, 0f, 1f - angryGlow * 0.62f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            ColorFilter.colorMatrix(matrix)
        } else {
            null
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // Seamless frameless stage: artwork's exact #100D08 backdrop merges with screen background
        Box(
            modifier = Modifier
                .aspectRatio(SAHUR_IMAGE_ASPECT, matchHeightConstraintsFirst = true)
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = squashX
                    scaleY = squashY
                    rotationZ = tiltDeg
                    translationY = hopY
                    transformOrigin = TransformOrigin(0.5f, 0.90f)
                }
                .semantics { contentDescription = characterCd }
                .testTag("sahur_character_stage")
                .pointerInput(state.activePrankPrompt) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val nx = (offset.x / w).coerceIn(0f, 1f)
                        val ny = (offset.y / h).coerceIn(0f, 1f)

                        val zone = when {
                            ny < 0.36f -> BodyZone.HEAD
                            ny < 0.66f -> BodyZone.BELLY
                            else -> BodyZone.FEET
                        }
                        haptic.performHapticFeedback(
                            if (zone == BodyZone.BELLY) HapticFeedbackType.LongPress
                            else HapticFeedbackType.TextHandleMove,
                        )
                        onPoke(zone, nx, ny)
                    }
                },
        ) {
            AsyncImage(
                model = R.drawable.img_sahur_front_1798150884399,
                contentDescription = characterCd,
                placeholder = previewPainter,
                error = previewPainter,
                colorFilter = moodColorFilter,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                // Guard against zero-dimension frames so radialGradient never throws
                if (w <= 2f || h <= 2f) return@Canvas

                if (soundWave.value < 0.99f) {
                    val p = soundWave.value
                    val waveCenter = Offset(w * BELLY_POS.x, h * BELLY_POS.y)
                    val waveColor = if (angryGlow > 0.35f) CrimsonGlow else LanternAmberBright
                    drawCircle(
                        color = waveColor.copy(alpha = (1f - p) * 0.62f),
                        radius = (w * (0.08f + p * 0.44f)).coerceAtLeast(1f),
                        center = waveCenter,
                        style = Stroke(width = (1f - p) * 14f + 2f),
                    )
                    drawCircle(
                        color = waveColor.copy(alpha = (1f - p) * 0.34f),
                        radius = (w * (0.04f + p * 0.31f)).coerceAtLeast(1f),
                        center = waveCenter,
                        style = Stroke(width = (1f - p) * 8f + 1.5f),
                    )
                }

                if (eyeBlink.value > 0.05f && angryGlow < 0.25f) {
                    drawBlinkLid(w, h, LEFT_EYE_POS, 0.056f, eyeBlink.value)
                    drawBlinkLid(w, h, RIGHT_EYE_POS, 0.056f, eyeBlink.value)
                }

                if (angryGlow > 0.05f) {
                    drawRedEyeGlow(w, h, LEFT_EYE_POS, 0.052f, angryGlow, ambientPhase)
                    drawRedEyeGlow(w, h, RIGHT_EYE_POS, 0.052f, angryGlow, ambientPhase + 0.8f)
                }

                if (state.isSpeaking && state.isMouthOpen) {
                    val mw = w * 0.140f
                    val mh = h * 0.040f
                    val mx = w * MOUTH_POS.x
                    val my = h * MOUTH_POS.y
                    drawOval(
                        color = MouthDark.copy(alpha = 0.90f),
                        topLeft = Offset(mx - mw * 0.5f, my - mh * 0.5f),
                        size = Size(mw, mh),
                    )
                    drawOval(
                        color = Color(0xFF542812).copy(alpha = 0.5f),
                        topLeft = Offset(mx - mw * 0.5f, my - mh * 0.5f),
                        size = Size(mw, mh),
                        style = Stroke(width = 3f),
                    )
                }
            }

            state.pokeBursts.forEach { burst ->
                ComicBurstBadge(
                    burst = burst,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

private fun DrawScope.drawBlinkLid(
    w: Float,
    h: Float,
    pos: Offset,
    radiusFrac: Float,
    blink: Float,
) {
    val cx = w * pos.x
    val cy = h * pos.y
    val r = (w * radiusFrac).coerceAtLeast(1f)
    val lidH = (r * 2.0f * blink).coerceAtLeast(1f)
    drawOval(
        color = EyelidWood.copy(alpha = (blink * 0.92f).coerceIn(0f, 0.95f)),
        topLeft = Offset(cx - r, cy - r * 0.92f),
        size = Size(r * 2f, lidH),
    )
}

private fun DrawScope.drawRedEyeGlow(
    w: Float,
    h: Float,
    pos: Offset,
    radiusFrac: Float,
    alpha: Float,
    phase: Float,
) {
    val flicker = 0.88f + 0.12f * sin(phase * 9f)
    val cx = w * pos.x
    val cy = h * pos.y
    val r = (w * radiusFrac * flicker).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF1A1A).copy(alpha = 0.95f * alpha),
                Color(0xFFD50000).copy(alpha = 0.55f * alpha),
                Color.Transparent,
            ),
            center = Offset(cx, cy),
            radius = (r * 2.5f).coerceAtLeast(2f),
        ),
        radius = (r * 2.5f).coerceAtLeast(2f),
        center = Offset(cx, cy),
    )
    drawCircle(
        color = Color(0xFFFFE5E5).copy(alpha = 0.90f * alpha),
        radius = (r * 0.38f).coerceAtLeast(1f),
        center = Offset(cx, cy),
    )
}

@Composable
private fun ComicBurstBadge(
    burst: PokeBurst,
    modifier: Modifier = Modifier,
) {
    val rise = remember(burst.id) { Animatable(0f) }
    val pop = remember(burst.id) { Animatable(0.45f) }
    LaunchedEffect(burst.id) {
        pop.animateTo(1.18f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessHigh))
        pop.animateTo(1f, spring(dampingRatio = 0.6f))
    }
    LaunchedEffect(burst.id) {
        rise.animateTo(1f, tween(820, easing = FastOutSlowInEasing))
    }

    val xOffset = ((burst.xFraction - 0.5f) * 200f).roundToInt()
    val yOffset = ((burst.yFraction - 0.5f) * 260f - rise.value * 58f).roundToInt()
    Text(
        text = burst.text,
        fontFamily = SyneFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (burst.isCrimson) 30.sp else 24.sp,
        color = if (burst.isCrimson) CrimsonGlow else LanternAmberBright,
        modifier = modifier
            .offset { IntOffset(xOffset, yOffset) }
            .scale(pop.value),
    )
}
