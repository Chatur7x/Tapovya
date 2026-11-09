package com.tapovya.app.core.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

/**
 * Shared motion tokens — never arbitrary per-screen values.
 * Durations follow the design spec: press 80–140ms, transitions 180–300ms.
 * "Remove Motion" / animator duration scale is respected automatically:
 * Compose collapses these animations when the system scale is 0.
 */
object Motion {
    const val PRESS_MS = 100
    const val FAST_MS = 180
    const val NORMAL_MS = 240
    const val SLOW_MS = 300
    const val STAGGER_MS = 40

    val EasingStandard = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
    val EasingEmphasized = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun enterSlide(): EnterTransition =
        slideInHorizontally(animationSpec = tween(NORMAL_MS, easing = EasingStandard)) { it / 4 } +
            fadeIn(animationSpec = tween(NORMAL_MS))

    fun exitSlide(): ExitTransition =
        slideOutHorizontally(animationSpec = tween(FAST_MS, easing = EasingStandard)) { -it / 4 } +
            fadeOut(animationSpec = tween(FAST_MS))

    fun popEnterSlide(): EnterTransition =
        slideInHorizontally(animationSpec = tween(NORMAL_MS, easing = EasingStandard)) { -it / 4 } +
            fadeIn(animationSpec = tween(NORMAL_MS))

    fun popExitSlide(): ExitTransition =
        slideOutHorizontally(animationSpec = tween(FAST_MS, easing = EasingStandard)) { it / 4 } +
            fadeOut(animationSpec = tween(FAST_MS))

    fun enterFade(): EnterTransition = fadeIn(tween(NORMAL_MS))
    fun exitFade(): ExitTransition = fadeOut(tween(FAST_MS))
}
