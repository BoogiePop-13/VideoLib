package com.local.videolib.ui.theme

import android.content.Context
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import com.local.videolib.R
import com.local.videolib.data.PrefsStore
import com.local.videolib.ui.components.GrayIndication
import com.local.videolib.ui.components.ContinuousRoundedShape

internal val LocalMonetColorsEnabled = staticCompositionLocalOf { false }

private val ContinuousShapes = Shapes(
    extraSmall = ContinuousRoundedShape(4.dp),
    small = ContinuousRoundedShape(8.dp),
    medium = ContinuousRoundedShape(12.dp),
    large = ContinuousRoundedShape(16.dp),
    extraLarge = ContinuousRoundedShape(28.dp),
)

internal fun Context.oneUiSettingsTheme(): Int = if (PrefsStore(this).monetColorsEnabled) {
    R.style.Theme_VideoLib_Settings
} else {
    R.style.Theme_VideoLib_Settings_Fixed
}

internal fun Context.oneUiAccentColor(): Int = obtainStyledAttributes(intArrayOf(R.attr.videoLibAccent)).use {
    it.getColor(0, getColor(R.color.settings_accent))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoLibTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val application = context.applicationContext
    val prefs = remember(application) { PrefsStore(application) }
    var monetEnabled by remember(prefs) { mutableStateOf(prefs.monetColorsEnabled) }
    DisposableEffect(prefs) {
        val subscription = prefs.observeMonetColors { monetEnabled = it }
        onDispose { subscription.close() }
    }
    val colorScheme = if (monetEnabled) {
        val dynamicColors = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dynamicColors.copy(
            primary = colorResource(if (darkTheme) android.R.color.system_accent1_200 else android.R.color.system_accent1_600),
            onPrimary = colorResource(if (darkTheme) android.R.color.system_accent1_800 else android.R.color.system_accent1_0),
        )
    } else {
        val primary = colorResource(if (darkTheme) R.color.videolib_fixed_blue_dark else R.color.videolib_fixed_blue_light)
        if (darkTheme) darkColorScheme(
            primary = primary, onPrimary = colorResource(R.color.videolib_on_fixed_blue_dark), surfaceTint = primary,
            background = Color(0xFF141417), surface = Color(0xFF141417), onSurface = Color(0xFFE5E5E9),
            onBackground = Color(0xFFE5E5E9), surfaceVariant = Color(0xFF45454B),
            onSurfaceVariant = Color(0xFFC7C7CC), surfaceContainerHigh = Color(0xFF2B2B30),
        ) else lightColorScheme(
            primary = primary, onPrimary = Color.White, surfaceTint = primary,
            background = Color(0xFFFBFBFE), surface = Color(0xFFFBFBFE), onSurface = Color(0xFF1B1B1F),
            onBackground = Color(0xFF1B1B1F), surfaceVariant = Color(0xFFE4E4EA),
            onSurfaceVariant = Color(0xFF46464C), surfaceContainerHigh = Color(0xFFECECF1),
        )
    }
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = ContinuousShapes,
    ) {
        CompositionLocalProvider(
            LocalMonetColorsEnabled provides monetEnabled,
            LocalIndication provides GrayIndication(colorScheme.onSurface),
            LocalRippleConfiguration provides null,
            content = content,
        )
    }
}
