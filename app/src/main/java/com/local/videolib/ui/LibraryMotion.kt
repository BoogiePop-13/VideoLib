package com.local.videolib.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

internal fun <T> librarySpring(stiffness: Float = Spring.StiffnessMediumLow): SpringSpec<T> =
    spring(dampingRatio = 0.78f, stiffness = stiffness)

// Ease out more slowly during a fling. Touch and settling still use the standard spring.
internal val HomePillFadeOut = librarySpring<Float>(stiffness = 160f)
