package com.local.videolib.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp

/** Input content only; the library owns the single glass backdrop and animated IME inset. */
@Composable
internal fun LibraryInputPill(
    active: Boolean,
    modifier: Modifier = Modifier,
    input: @Composable (Modifier) -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(active) {
        if (active) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    Row(
        modifier = modifier.fillMaxWidth().height(56.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        input(Modifier.weight(1f).focusRequester(focusRequester))
        actions()
    }
}
