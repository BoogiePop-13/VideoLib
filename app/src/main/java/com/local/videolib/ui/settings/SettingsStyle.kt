package com.local.videolib.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import com.local.videolib.ui.components.ContinuousPillShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.theme.VideoLibTheme
import com.local.videolib.ui.components.animateGrayColor

/** Neutral settings palette, scoped to the two settings Activities. */
@Composable
internal fun SettingsTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    VideoLibTheme {
        val card = if (dark) Color(0xFF1C1C1E) else Color(0xFFFCFCFC)
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(
                primary = if (dark) Color(0xFFB5B5B5) else Color(0xFF646464),
                onPrimary = if (dark) Color.Black else Color.White,
                background = if (dark) Color(0xFF000000) else Color(0xFFF0F0F0),
                surface = card,
                surfaceContainerHigh = card,
                onSurface = if (dark) Color(0xFFF2F2F2) else Color(0xFF101010),
                onSurfaceVariant = if (dark) Color(0xFFAAAAAA) else Color(0xFF737373),
                outlineVariant = if (dark) Color(0xFF353535) else Color(0xFFE2E2E2),
            ),
            content = content,
        )
    }
}

/** The parent toggleable row owns the label, state and touch target. */
@Composable
internal fun SettingsSwitch(checked: Boolean, enabled: Boolean) {
    val thumbOffset by animateDpAsState(if (checked) 14.dp else 2.dp, tween(180, easing = FastOutSlowInEasing), label = "settingsThumb")
    val trackColor by animateGrayColor(
        (if (checked) MaterialTheme.colorScheme.primary else Color(0xFFA8A8A8)).copy(alpha = if (enabled) 1f else 0.35f),
    )
    val thumbColor by animateGrayColor(Color(0xFFFCFCFC).copy(alpha = if (enabled) 1f else 0.8f))
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(width = 34.dp, height = 22.dp)
                .clip(ContinuousPillShape)
                .background(trackColor),
        ) {
            Box(
                Modifier.align(Alignment.CenterStart)
                    .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                    .size(18.dp)
                    .background(thumbColor, ContinuousPillShape),
            )
        }
    }
}
