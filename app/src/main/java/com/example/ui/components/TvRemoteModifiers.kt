package com.example.ui.components

import android.view.KeyEvent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SubtleBorder

/**
 * Centralized Netflix TV motion curves and focus spring specs for silky 60/120fps remote navigation.
 */
object NetflixSmoothMotion {
    // Signature smooth ease-out deceleration curve
    val CinemaEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    val CrispEnterEasing = CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)

    fun <T> focusSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 460f
    )

    fun <T> bounceSpring() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = 420f
    )

    fun <T> railExpandSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 420f
    )

    fun heroCrossfadeSpec(): ContentTransform =
        (fadeIn(animationSpec = tween(320, easing = CinemaEasing)) +
            scaleIn(initialScale = 1.028f, animationSpec = tween(380, easing = CrispEnterEasing)))
            .togetherWith(fadeOut(animationSpec = tween(220, easing = CinemaEasing)))

    fun screenTransitionSpec(): ContentTransform =
        (fadeIn(animationSpec = tween(220, easing = CrispEnterEasing)) +
            scaleIn(initialScale = 0.988f, animationSpec = tween(240, easing = CinemaEasing)))
            .togetherWith(fadeOut(animationSpec = tween(150, easing = CinemaEasing)))
}

fun KeyEvent.isConfirmKey(): Boolean =
    keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == KeyEvent.KEYCODE_ENTER ||
        keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
        keyCode == KeyEvent.KEYCODE_BUTTON_A

/**
 * GPU-only, zero-relayout D-pad focus modifier for 60/120fps TV and mobile navigation:
 * - Drives scale and crisp focus ring purely from a single animated float read in draw/layer phases
 * - Eliminates animated border/padding relayout passes and expensive per-card shadow churn
 * - Full D-Pad Center / Enter / Gamepad A remote key click handling
 */
fun Modifier.netflixTvFocusable(
    shape: Shape = RoundedCornerShape(10.dp),
    focusedScale: Float = 1.06f,
    focusedBorderWidth: Dp = 2.dp,
    unfocusedBorderColor: Color = SubtleBorder,
    focusedBorderColor: Color = PureWhite,
    glowColor: Color = NetflixCrimson,
    onFocused: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }

    val focusProgressState = animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = NetflixSmoothMotion.bounceSpring(),
        label = "tv_focus_progress"
    )

    this
        .zIndex(if (isFocused) 4f else 0f)
        .graphicsLayer {
            val p = focusProgressState.value.coerceIn(0f, 1.15f)
            val s = 1f + (focusedScale - 1f) * p
            scaleX = s
            scaleY = s
            this.shape = shape
            clip = false
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            val p = focusProgressState.value.coerceIn(0f, 1f)
            val baseStrokePx = 1.dp.toPx()
            val focusStrokePx = focusedBorderWidth.toPx()
            val glowStrokePx = (focusedBorderWidth + 2.dp).toPx()
            val strokePx = baseStrokePx + (focusStrokePx - baseStrokePx) * p

            when (val outline = shape.createOutline(size, layoutDirection, this)) {
                is Outline.Rounded -> {
                    val rr = outline.roundRect
                    val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                    val innerSize = Size(
                        (size.width - strokePx).coerceAtLeast(0f),
                        (size.height - strokePx).coerceAtLeast(0f)
                    )
                    val radius = CornerRadius(
                        (rr.topLeftCornerRadius.x - strokePx / 2f).coerceAtLeast(0f),
                        (rr.topLeftCornerRadius.y - strokePx / 2f).coerceAtLeast(0f)
                    )
                    if (p > 0.02f) {
                        drawRoundRect(
                            color = glowColor.copy(alpha = 0.28f * p),
                            topLeft = topLeft,
                            size = innerSize,
                            cornerRadius = radius,
                            style = Stroke(width = glowStrokePx)
                        )
                    }
                    val ringColor = androidx.compose.ui.graphics.lerp(
                        unfocusedBorderColor,
                        focusedBorderColor,
                        p
                    )
                    drawRoundRect(
                        color = ringColor,
                        topLeft = topLeft,
                        size = innerSize,
                        cornerRadius = radius,
                        style = Stroke(width = strokePx)
                    )
                }
                is Outline.Rectangle -> {
                    val ringColor = androidx.compose.ui.graphics.lerp(
                        unfocusedBorderColor,
                        focusedBorderColor,
                        p
                    )
                    drawRect(
                        color = ringColor,
                        style = Stroke(width = strokePx)
                    )
                }
                is Outline.Generic -> {
                    val path: Path = outline.path
                    val ringColor = androidx.compose.ui.graphics.lerp(
                        unfocusedBorderColor,
                        focusedBorderColor,
                        p
                    )
                    drawPath(path = path, color = ringColor, style = Stroke(width = strokePx))
                }
            }
        }
        .onFocusChanged { state ->
            val nowFocused = state.isFocused
            if (nowFocused && !isFocused) {
                onFocused?.invoke()
            }
            isFocused = nowFocused
        }
        .onPreviewKeyEvent { keyEvent ->
            if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                keyEvent.nativeKeyEvent.isConfirmKey()
            ) {
                onClick()
                true
            } else {
                false
            }
        }
        .clickable(onClick = onClick)
        .focusable()
}
