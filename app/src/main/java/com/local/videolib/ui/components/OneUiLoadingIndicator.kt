package com.local.videolib.ui.components

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.SeslProgressBar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.res.colorResource
import com.local.videolib.R
import com.local.videolib.ui.theme.oneUiAccentColor
import com.local.videolib.ui.theme.oneUiSettingsTheme

/** Uses the indeterminate drawable and timing supplied by the project's SESL theme. */
internal fun createOneUiLoadingIndicator(context: Context): SeslProgressBar {
    val themed = ContextThemeWrapper(context, context.oneUiSettingsTheme())
    return SeslProgressBar(themed, null, android.R.attr.progressBarStyle).apply {
        isIndeterminate = true
        indeterminateTintList = ColorStateList.valueOf(themed.oneUiAccentColor())
        contentDescription = "正在加载"
    }
}

@Composable
internal fun OneUiLoadingIndicator(modifier: Modifier = Modifier) {
    AndroidView(
        factory = ::createOneUiLoadingIndicator,
        modifier = modifier.size(48.dp),
    )
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OneUiLoadingIndicatorPreview() {
    Box(Modifier.size(80.dp).background(colorResource(R.color.settings_canvas)), contentAlignment = Alignment.Center) {
        OneUiLoadingIndicator()
    }
}
