package com.hayalos.launcher

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

internal object DecorativeMotionPolicy {
    fun enabled(userEnabled: Boolean, lite: Boolean, safeMode: Boolean): Boolean =
        userEnabled && !lite && !safeMode
    fun animate(enabled: Boolean, active: Boolean): Boolean = enabled && active
}

internal val LocalDecorativeMotionEnabled = compositionLocalOf { true }

/** Do not create an infinite animation clock when decoration is disabled or not visible. */
@Composable
internal fun decorativeFloat(
    label: String,
    initial: Float,
    target: Float,
    duration: Int,
    staticValue: Float,
    active: Boolean = true,
    repeatMode: RepeatMode = RepeatMode.Restart,
    easing: Easing = FastOutSlowInEasing
): Float {
    if (!DecorativeMotionPolicy.animate(LocalDecorativeMotionEnabled.current, active)) return staticValue
    return rememberInfiniteTransition(label = label).animateFloat(
        initialValue = initial, targetValue = target,
        animationSpec = infiniteRepeatable(tween(duration, easing = easing), repeatMode = repeatMode),
        label = "$label-value"
    ).value
}
