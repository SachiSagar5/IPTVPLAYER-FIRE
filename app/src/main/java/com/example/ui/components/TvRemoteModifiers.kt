package com.example.ui.components

import android.view.KeyEvent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SubtleBorder

/**
 * Centralized Netflix TV motion curves and focus spring specs for silky 60fps remote navigation.
 */
object NetflixSmoothMotion {
    // Netflix signature smooth ease-out deceleration curve
    val CinemaEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    fun <T> focusSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> bounceSpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = 320f
    )

    fun <T> railExpandSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 380f
    )

    fun heroCrossfadeSpec(): ContentTransform =
        (fadeIn(animationSpec = tween(360, easing = CinemaEasing)) +
            scaleIn(initialScale = 1.035f, animationSpec = tween(420, easing = CinemaEasing)))
            .togetherWith(fadeOut(animationSpec = tween(240, easing = CinemaEasing)))

    fun screenTransitionSpec(): ContentTransform =
        (fadeIn(animationSpec = tween(260, easing = CinemaEasing)) +
            scaleIn(initialScale = 0.985f, animationSpec = tween(280, easing = CinemaEasing)))
            .togetherWith(fadeOut(animationSpec = tween(180)))
}

fun KeyEvent.isConfirmKey(): Boolean =
    keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == KeyEvent.KEYCODE_ENTER ||
        keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
        keyCode == KeyEvent.KEYCODE_BUTTON_A

/**
 * Applies authentic Netflix Fire TV / Android TV focus behavior to any interactive surface:
 * - GPU-accelerated smooth spring scale & shadow glow
 * - Crisp animated white highlight border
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

    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = NetflixSmoothMotion.bounceSpring(),
        label = "tv_focus_scale"
    )
    val shadowElev by animateDpAsState(
        targetValue = if (isFocused) 18.dp else 0.dp,
        animationSpec = NetflixSmoothMotion.focusSpring(),
        label = "tv_focus_shadow"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) focusedBorderWidth else 1.dp,
        animationSpec = NetflixSmoothMotion.focusSpring(),
        label = "tv_focus_border"
    )

    this
        .zIndex(if (isFocused) 4f else 0f)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            shadowElevation = shadowElev.toPx()
            this.shape = shape
            clip = false
            ambientShadowColor = glowColor
            spotShadowColor = glowColor
        }
        .border(
            width = borderWidth,
            color = if (isFocused) focusedBorderColor else unfocusedBorderColor,
            shape = shape
        )
        .padding(if (isFocused) 2.dp else 0.dp)
        .clip(shape)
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
