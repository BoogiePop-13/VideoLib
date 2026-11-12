package com.local.videolib.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.components.GrayIndication
import com.local.videolib.ui.components.ContinuousRoundedShape

private val ContinuousShapes = Shapes(
    extraSmall = ContinuousRoundedShape(4.dp),
    small = ContinuousRoundedShape(8.dp),
    medium = ContinuousRoundedShape(12.dp),
    large = ContinuousRoundedShape(16.dp),
    extraLarge = ContinuousRoundedShape(28.dp),
)

/**
 * 跟随系统深浅色；Android 12+ 使用 Material You 壁纸取色。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoLibTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // minSdk 33：系统一定支持 Material You 壁纸取色
    val colorScheme = if (darkTheme) {
        dynamicDarkColorScheme(context)
    } else {
        dynamicLightColorScheme(context)
    }
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = ContinuousShapes,
    ) {
        CompositionLocalProvider(
            LocalIndication provides GrayIndication(colorScheme.onSurface),
            LocalRippleConfiguration provides null,
            content = content,
        )
    }
}
