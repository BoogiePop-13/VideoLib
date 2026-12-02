package com.local.videolib.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.videolib.ui.theme.VideoLibTheme

@Composable
internal fun OneUiDialogNameField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    enabled: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onDone: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val foreground = LocalContentColor.current
    val colors = MaterialTheme.colorScheme
    val errorColor = if (isSystemInDarkTheme()) colors.errorContainer else colors.error
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 16.sp,
        color = foreground.copy(alpha = if (enabled) 1f else 0.38f),
    )
    val underlineColor by animateGrayColor(
        when {
            !enabled -> foreground.copy(alpha = 0.12f)
            error != null -> errorColor
            focused -> accent
            else -> foreground.copy(alpha = 0.22f)
        },
    )

    Column(Modifier.fillMaxWidth()) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.fillMaxWidth().semantics {
                contentDescription = label
                if (error != null) this.error(error)
            },
            enabled = enabled,
            singleLine = true,
            textStyle = textStyle,
            cursorBrush = SolidColor(accent),
            interactionSource = interactions,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            decorationBox = { input ->
                Column {
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = label,
                                style = textStyle,
                                color = foreground.copy(alpha = if (enabled) 0.60f else 0.38f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clearAndSetSemantics { },
                            )
                        }
                        input()
                    }
                    Box(Modifier.fillMaxWidth().height(2.dp), contentAlignment = Alignment.BottomCenter) {
                        HorizontalDivider(
                            thickness = if (enabled && focused) 2.dp else 1.dp,
                            color = underlineColor,
                        )
                    }
                }
            },
        )
        if (error != null) {
            Text(
                text = error,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = errorColor,
            )
        }
    }
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO, widthDp = 320,
    showBackground = true, backgroundColor = 0xFFF2F2F6)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 320,
    showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun OneUiDialogNameFieldPreview() {
    VideoLibTheme {
        val colors = MaterialTheme.colorScheme
        val accent = if (isSystemInDarkTheme()) colors.onPrimary else colors.primary
        Surface(color = LibraryPillBackgroundColor, contentColor = Color.Black) {
            Box(Modifier.padding(16.dp)) {
                OneUiDialogNameField(
                    value = "",
                    onValueChange = {},
                    label = "文件夹名称",
                    error = null,
                    enabled = true,
                    accent = accent,
                    onDone = {},
                )
            }
        }
    }
}
