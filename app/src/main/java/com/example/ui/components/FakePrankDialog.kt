package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.state.PrankPromptType
import com.example.ui.theme.FakeDialogBg
import com.example.ui.theme.FakeDialogTeal
import com.example.ui.theme.FakeDialogText
import com.example.ui.theme.FakeDialogTextStrong

/**
 * 100% FAKE / SIMULATED classic Android Material-style prank dialog for comedic parody effect.
 * Mirrors the classic white card + teal icon + right-aligned flat teal text buttons layout
 * provided by the user. Invokes zero real location, permission, or device control APIs.
 */
@Composable
fun FakePrankOverlay(
    promptType: PrankPromptType?,
    onDismissChoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = promptType != null,
        enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.94f, animationSpec = tween(140)),
        exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.96f, animationSpec = tween(110)),
        modifier = modifier.fillMaxSize(),
    ) {
        val current = promptType ?: PrankPromptType.DEVICE_CONTROL
        val fullTitle = stringResource(
            when (current) {
                PrankPromptType.DEVICE_CONTROL -> R.string.prank_title_control
                PrankPromptType.LOCATION -> R.string.prank_title_location
            },
        )
        val styledMessage = remember(fullTitle) {
            val target = "Talking Sahur"
            val idx = fullTitle.indexOf(target)
            buildAnnotatedString {
                append(fullTitle)
                if (idx >= 0) {
                    addStyle(
                        style = SpanStyle(
                            fontWeight = FontWeight.Medium,
                            color = FakeDialogTextStrong,
                        ),
                        start = idx,
                        end = idx + target.length,
                    )
                }
            }
        }
        val leftBtnRes = when (current) {
            PrankPromptType.DEVICE_CONTROL -> R.string.prank_control_btn_secondary
            PrankPromptType.LOCATION -> R.string.prank_location_btn_secondary
        }
        val rightBtnRes = when (current) {
            PrankPromptType.DEVICE_CONTROL -> R.string.prank_control_btn_primary
            PrankPromptType.LOCATION -> R.string.prank_location_btn_primary
        }
        val showIcon = current == PrankPromptType.LOCATION

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.68f))
                // Consume background taps so the user dismisses via one of the two prank buttons
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 36.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Classic Android 6/7 white sharp-cornered permission dialog box
                Surface(
                    modifier = Modifier
                        .widthIn(max = 312.dp)
                        .fillMaxWidth()
                        .testTag("fake_prank_dialog"),
                    shape = RoundedCornerShape(2.dp),
                    color = FakeDialogBg,
                    shadowElevation = 24.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 16.dp, top = 24.dp, bottom = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            if (showIcon) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = stringResource(R.string.prank_system_badge),
                                    tint = FakeDialogTeal,
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .size(30.dp),
                                )

                                Spacer(modifier = Modifier.width(18.dp))
                            }

                            Text(
                                text = styledMessage,
                                color = FakeDialogText,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Normal,
                                fontSize = 18.sp,
                                lineHeight = 25.sp,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = onDismissChoice,
                                shape = RoundedCornerShape(2.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = FakeDialogTeal,
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("fake_prank_button_secondary"),
                            ) {
                                Text(
                                    text = stringResource(leftBtnRes),
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    letterSpacing = 0.6.sp,
                                    maxLines = 1,
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            TextButton(
                                onClick = onDismissChoice,
                                shape = RoundedCornerShape(2.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = FakeDialogTeal,
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("fake_prank_button_primary"),
                            ) {
                                Text(
                                    text = stringResource(rightBtnRes),
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    letterSpacing = 0.6.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
