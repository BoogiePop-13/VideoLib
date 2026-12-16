package com.local.videolib.ui

import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import com.local.videolib.ui.components.ContinuousRoundedShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import com.local.videolib.ui.components.GrayIconButton as IconButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.local.videolib.R
import com.local.videolib.data.MediaPaths
import com.local.videolib.ui.components.LibraryInputPill
import com.local.videolib.ui.components.animateGrayColor

@Composable
internal fun RenamePill(manager: MediaManagementViewModel, active: Boolean) {
    val current = manager.dialog.takeIf { it is ManagementDialog.RenameVideo || it is ManagementDialog.RenameFolder }
    var lastRequest by remember { mutableStateOf<ManagementDialog?>(null) }
    SideEffect { if (current != null) lastRequest = current }
    val request = current ?: lastRequest ?: return
    val initial = when (request) {
        is ManagementDialog.RenameVideo -> request.video.name
        is ManagementDialog.RenameFolder -> request.folder.name
        else -> return
    }
    val isVideo = request is ManagementDialog.RenameVideo
    val label = if (isVideo) "重命名视频" else "重命名文件夹"
    var value by rememberSaveable(request, stateSaver = TextFieldValue.Saver) {
        val end = if (isVideo) initial.lastIndexOf('.').takeIf { it > 0 } ?: initial.length else initial.length
        mutableStateOf(TextFieldValue(initial, selection = TextRange(0, end)))
    }
    val validationError = runCatching {
        if (isVideo) MediaPaths.videoName(value.text, initial) else MediaPaths.folderName(value.text)
    }.exceptionOrNull()?.message
    val canConfirm = active && validationError == null && !manager.busy && manager.systemRequest == null
    val confirmColor by animateGrayColor(Color.Black.copy(alpha = if (canConfirm) 1f else 0.3f))
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun cancelRename() {
        if (!active || manager.dialog !== request) return
        focus.clearFocus(force = true)
        keyboard?.hide()
        manager.dialog = null
    }
    if (active) {
        // The rename overlay must receive Back before the IME. Unregister as soon
        // as editing ends, even while AnimatedContent keeps the outgoing pill alive.
        val dispatcher = LocalActivity.current?.onBackInvokedDispatcher
        val cancel by rememberUpdatedState(::cancelRename)
        DisposableEffect(dispatcher) {
            val callback = OnBackInvokedCallback { cancel() }
            dispatcher?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback)
            onDispose { dispatcher?.unregisterOnBackInvokedCallback(callback) }
        }
    }

    fun confirm() {
        if (!canConfirm) return
        when (request) {
            is ManagementDialog.RenameVideo -> manager.renameVideo(request.video, value.text)
            is ManagementDialog.RenameFolder -> manager.renameFolder(request.folder, request.videos, value.text)
        }
    }
    Box(Modifier.fillMaxWidth().height(56.dp)) {
        LibraryInputPill(
            active = active,
            input = { inputModifier ->
                BasicTextField(
                    value = value, onValueChange = { value = it }, enabled = active, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.Black),
                    cursorBrush = SolidColor(Color.Black),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    modifier = inputModifier.semantics {
                        contentDescription = label
                        if (validationError != null) error(validationError)
                    },
                    decorationBox = { inner ->
                        if (value.text.isEmpty()) Text("输入新名称", color = Color.Black.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyLarge)
                        inner()
                    },
                )
            },
            actions = {
                IconButton(onClick = ::cancelRename, enabled = active) {
                    Icon(painterResource(R.drawable.ic_lucide_close), "取消重命名", tint = Color.Black, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = ::confirm, enabled = canConfirm) {
                    Icon(painterResource(R.drawable.ic_lucide_check), "确认重命名", tint = confirmColor, modifier = Modifier.size(20.dp))
                }
            },
        )
        if (validationError != null && active) Text(
            validationError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopStart).offset(y = (-24).dp).padding(horizontal = 18.dp)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f), ContinuousRoundedShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
