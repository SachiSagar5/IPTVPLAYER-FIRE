package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AmbientIndigo
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OutfitDisplayFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Cinematic full-screen splash displayed once during first app load while profiles
 * and cached libraries warm up underneath.
 */
@Composable
fun StreamFlixSplashScreen(
    modifier: Modifier = Modifier,
    onReadyToDismiss: (() -> Unit)? = null,
    autoDismissDelayMs: Long = 1800L
) {
    val emblemScale = remember { Animatable(0.76f) }
    val emblemAlpha = remember { Animatable(0f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkOffsetY = remember { Animatable(24f) }
    val taglineAlpha = remember { Animatable(0f) }
    val footerAlpha = remember { Animatable(0f) }

    LaunchedEffect(autoDismissDelayMs) {
        launch {
            emblemAlpha.animateTo(1f, animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing))
        }
        launch {
            emblemScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            delay(160)
            wordmarkAlpha.animateTo(1f, animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        launch {
            delay(160)
            wordmarkOffsetY.animateTo(0f, animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing))
        }
        launch {
            delay(360)
            taglineAlpha.animateTo(1f, animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        launch {
            delay(420)
            footerAlpha.animateTo(1f, animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing))
        }
        if (onReadyToDismiss != null && autoDismissDelayMs > 0L) {
            delay(autoDismissDelayMs)
            onReadyToDismiss()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_ambient")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splash_glow_pulse"
    )
    val shimmerProgress by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "splash_loader_sweep"
    )

    val bgColor = MaterialTheme.colorScheme.background
    val primaryColor = MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                // Deep centered crimson atmospheric halo pulsing softly behind emblem
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CrimsonGlow.copy(alpha = 0.34f),
                            NetflixCrimson.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.45f),
                        radius = size.minDimension * 0.62f * glowPulse
                    ),
                    radius = size.minDimension * 0.62f * glowPulse,
                    center = Offset(size.width * 0.5f, size.height * 0.45f)
                )
                // Secondary ambient indigo depth wash from upper-right edge
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(AmbientIndigo.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.18f),
                        radius = size.maxDimension * 0.55f
                    )
                )
                // Bottom vignette for grounded cinema contrast
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1.0f to ObsidianBlack.copy(alpha = 0.85f)
                        )
                    )
                )
            }
            .testTag("splash_screen")
    ) {
        val isCompactHeight = maxHeight < 480.dp
        val emblemSize = if (isCompactHeight) 74.dp else 94.dp
        val emblemGlyphSize = if (isCompactHeight) 44.sp else 56.sp
        val wordmarkSize = if (isCompactHeight) 30.sp else 40.sp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            // Centered Brand Emblem + Wordmark + Tagline
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = emblemScale.value
                            scaleY = emblemScale.value
                            alpha = emblemAlpha.value
                        }
                        .size(emblemSize)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(CrimsonBright, primaryColor, CrimsonDeep)
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(PureWhite.copy(alpha = 0.42f), Color.Transparent)
                            ),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .testTag("splash_emblem"),
                    contentAlignment = Alignment.Center
                ) {
                    // Subtle diagonal glass highlight across upper emblem corner
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        PureWhite.copy(alpha = 0.22f),
                                        Color.Transparent,
                                        Color.Transparent
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(180f, 180f)
                                )
                            )
                    )
                    Text(
                        text = "S",
                        fontFamily = OutfitDisplayFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = emblemGlyphSize,
                        color = PureWhite
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 16.dp else 22.dp))

                Text(
                    text = stringResource(id = R.string.app_name).uppercase(),
                    fontFamily = OutfitDisplayFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = wordmarkSize,
                    letterSpacing = 6.sp,
                    color = PureWhite,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = wordmarkAlpha.value
                            translationY = wordmarkOffsetY.value
                        }
                        .testTag("splash_wordmark")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(id = R.string.splash_tagline),
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = SilverText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer {
                        alpha = taglineAlpha.value
                    }
                )
            }

            // Minimal bottom glowing progress bar + subtle loading label
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (isCompactHeight) 16.dp else 36.dp)
                    .graphicsLayer { alpha = footerAlpha.value },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(196.dp)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(GlassBorder)
                        .testTag("splash_loading_indicator")
                ) {
                    Canvas(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                        val barWidth = size.width * 0.42f
                        val startX = (size.width * shimmerProgress) - (barWidth * 0.5f)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    CrimsonBright,
                                    primaryColor,
                                    Color.Transparent
                                ),
                                startX = startX,
                                endX = startX + barWidth
                            ),
                            topLeft = Offset(startX, 0f),
                            size = Size(barWidth, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                    }
                }

                Text(
                    text = stringResource(id = R.string.splash_loading_label),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    color = MutedText
                )
            }
        }
    }
}
