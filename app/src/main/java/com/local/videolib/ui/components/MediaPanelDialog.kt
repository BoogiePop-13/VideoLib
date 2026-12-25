package com.local.videolib.ui.components

import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import com.local.videolib.ui.components.GrayIconButton as IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.local.videolib.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

@Composable
internal fun MediaPanelDialog(
    title: String,
    onDismiss: (() -> Unit)?,
    hazeState: HazeState? = null,
    dark: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = { onDismiss?.invoke() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.apply {
                if (attributes.dimAmount != 0f || attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                    setDimAmount(0f); clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                }
            }
        }
        PillMenuOverlayHost {
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(24.dp), contentAlignment = Alignment.Center) {
                val shape = ContinuousRoundedShape(dimensionResource(R.dimen.library_popup_corner_radius))
                val foreground = if (dark) Color.White else Color.Black
                val glass = if (hazeState != null) Modifier.hazeEffect(hazeState, LibraryPillHazeStyle).background(LibraryPillBackgroundColor)
                    else Modifier.background(if (dark) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface)
                Surface(Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(max = maxHeight), shape = shape,
                    color = Color.Transparent, contentColor = foreground, tonalElevation = 0.dp, shadowElevation = 6.dp,
                    border = if (dark) BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)) else null) {
                    CompositionLocalProvider(LocalIndication provides GrayIndication(foreground)) {
                    Column(Modifier.clip(shape).then(glass).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.titleLarge, color = foreground, modifier = Modifier.weight(1f))
                            if (onDismiss != null) IconButton(onClick = onDismiss) {
                                Icon(painterResource(R.drawable.ic_lucide_close), "关闭", tint = foreground, modifier = Modifier.size(20.dp))
                            }
                        }
                        content()
                    }
                    }
                }
            }
        }
    }
}
