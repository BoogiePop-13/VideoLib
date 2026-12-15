package com.local.videolib.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

// Even over black video, the white veil and selection layer give a known lower bound.
private val minimumGlassLuminance by lazy {
    LibraryPillSelectionColor.compositeOver(LibraryPillBackgroundColor.compositeOver(Color.Black)).luminance()
}

internal fun readableGlassAccent(primary: Color, companion: Color, minimum: Float = 4.5f): Color {
    val ceiling = (minimumGlassLuminance + 0.05f) / minimum - 0.05f
    if (primary.luminance() <= ceiling) return primary
    if (companion.luminance() <= ceiling) return companion
    // Preserve the palette hue when neither supplied tone has enough contrast.
    var low = 0f
    var high = 1f
    var result = Color.Black
    repeat(9) {
        val amount = (low + high) / 2
        val shade = primary.copy(red = primary.red * amount, green = primary.green * amount, blue = primary.blue * amount)
        if (shade.luminance() <= ceiling) {
            result = shade
            low = amount
        } else high = amount
    }
    return result
}

@Composable
internal fun glassAccent(icons: Boolean = false): Color {
    val scheme = MaterialTheme.colorScheme
    return remember(scheme.primary, scheme.onPrimary, icons) {
        readableGlassAccent(scheme.primary, scheme.onPrimary, if (icons) 3f else 4.5f)
    }
}

internal fun headerAccent(primary: Color, glass: Color, opacity: Float): Color {
    if (primary == glass || opacity <= 0f) return primary
    if (opacity >= 1f) return glass
    return lerp(primary, glass, ((opacity - 0.38f) / 0.24f).coerceIn(0f, 1f))
}
