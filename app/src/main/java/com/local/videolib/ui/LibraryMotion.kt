package com.local.videolib.ui

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

internal fun <T> librarySpring(): SpringSpec<T> =
    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)

// Give each title half of the same horizontal transition, including quick taps.
internal val LibraryTabSwitchSpec = tween<Float>(durationMillis = 256, easing = EaseInOut)

internal val HomePillFadeSpec = tween<Float>(durationMillis = 500, easing = EaseInOut)
