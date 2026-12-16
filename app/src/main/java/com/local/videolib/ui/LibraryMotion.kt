package com.local.videolib.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

internal fun <T> librarySpring(): SpringSpec<T> =
    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
