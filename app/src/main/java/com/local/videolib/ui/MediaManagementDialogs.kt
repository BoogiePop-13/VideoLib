package com.local.videolib.ui

import android.app.Activity
import android.provider.MediaStore
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import com.local.videolib.ui.components.ContinuousRoundedShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import com.local.videolib.ui.components.GrayButton as Button
import com.local.videolib.ui.components.GrayTextButton as TextButton
import com.local.videolib.ui.components.GrayIconButton as IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.local.videolib.data.*
import com.local.videolib.R
import com.local.videolib.ui.components.LibraryDropdownMenu
import com.local.videolib.ui.components.PillMenuMorphState
import com.local.videolib.ui.components.LibraryDropdownMenuItem
import com.local.videolib.ui.components.LibraryPillSelectionColor
import com.local.videolib.ui.components.animateGrayColor
import com.local.videolib.ui.components.GrayIndication
import com.local.videolib.ui.components.LibraryPillBackgroundColor
import com.local.videolib.ui.components.LibraryPillHazeStyle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

@Composable
fun MediaManagementDialogs(
    manager: MediaManagementViewModel,
    hazeState: HazeState,
    folders: List<FolderItem> = emptyList(),
    parentFolder: FolderItem? = null,
    refreshError: String? = null,
    onLibraryChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        manager.systemResult(it.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(manager.systemRequest, manager.requestRevision) {
        val request = manager.systemRequest ?: return@LaunchedEffect
        if (request.launched) return@LaunchedEffect
        request.launched = true
        try {
            val uris = request.batches[request.batchIndex].map { it.uri }
            // System confirmation performs trash/restore/delete; WRITE only grants permission.
            val pending = when (request.action) {
                SystemMediaAction.WRITE -> MediaStore.createWriteRequest(context.contentResolver, uris)
                SystemMediaAction.TRASH -> MediaStore.createTrashRequest(context.contentResolver, uris, true)
                SystemMediaAction.RESTORE -> MediaStore.createTrashRequest(context.contentResolver, uris, false)
                SystemMediaAction.DELETE -> MediaStore.createDeleteRequest(context.contentResolver, uris)
            }
            launcher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
        } catch (_: Exception) { manager.systemLaunchFailed() }
    }
    LaunchedEffect(manager.libraryRevision) {
        if (manager.libraryRevision > 0) onLibraryChanged()
    }
    LaunchedEffect(manager.message) {
        manager.message?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); manager.message = null }
    }
    LaunchedEffect(refreshError) {
        refreshError?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }

    val current = manager.dialog
    when (current) {
        is ManagementDialog.VideoMenu, is ManagementDialog.FolderMenu,
        is ManagementDialog.RenameVideo, is ManagementDialog.RenameFolder -> Unit
        is ManagementDialog.VideoDetails -> VideoDetailsDialog(current.video.uri, current.video.name, { manager.dialog = null }, hazeState)
        ManagementDialog.CreateFolder -> CreateFolderDialog(folders, parentFolder, hazeState, dismiss = { manager.dialog = null }) { volume, parent, name ->
            manager.createFolder(volume, parent, name)
        }
        is ManagementDialog.Transfer -> DestinationDialog(
            if (current.copy) "复制到" else "移动到", folders,
            actionLabel = if (current.copy) "复制" else "移动",
            hazeState = hazeState,
            hint = if (current.folders.isNotEmpty()) "只处理所选文件夹内的视频，其他文件保留。" else "同名视频会自动添加序号。",
            dismiss = { manager.dialog = null },
        ) { volume, parent, child ->
            val path = runCatching { if (child.isBlank()) parent else MediaPaths.child(parent, child) }
                .getOrElse { manager.message = it.message; return@DestinationDialog }
            manager.transfer(current.videos, current.folders, volume, path, current.copy)
        }
        is ManagementDialog.RemoveFolders -> AlertDialog(
            onDismissRequest = { manager.dialog = null }, title = { Text("移入回收站") },
            text = { Text("将所选文件夹中的 ${current.videos.size} 个视频移入系统回收站。照片和其他文件保留；空文件夹仅移除本应用的记录。") },
            confirmButton = { TextButton(onClick = { manager.request(SystemMediaAction.TRASH, current.videos, current.folders) }) { Text("继续") } },
            dismissButton = { TextButton(onClick = { manager.dialog = null }) { Text("取消") } },
        )
        is ManagementDialog.DeleteForever -> AlertDialog(
            onDismissRequest = { manager.dialog = null }, title = { Text("永久删除 ${current.videos.size} 个视频？") },
            text = { Text("此操作无法恢复。") },
            confirmButton = { TextButton(onClick = { manager.request(SystemMediaAction.DELETE, current.videos) }) { Text("永久删除") } },
            dismissButton = { TextButton(onClick = { manager.dialog = null }) { Text("取消") } },
        )
        null -> Unit
    }
    TransferTaskDialogs(manager, hazeState)
    if (manager.busy && manager.transferTask == null) AlertDialog(
        onDismissRequest = {}, title = { Text("正在处理") },
        text = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            CircularProgressIndicator(Modifier.size(28.dp)); Text(manager.progress.ifEmpty { "请稍候…" })
        } }, confirmButton = {},
    )
}

@Composable
internal fun MediaManagementMenu(manager: MediaManagementViewModel, hazeState: HazeState, morphState: PillMenuMorphState, active: Boolean = true) {
    val current = manager.dialog
    var lastMenu by remember { mutableStateOf<ManagementDialog?>(null) }
    val isMenu = active && (current is ManagementDialog.VideoMenu || current is ManagementDialog.FolderMenu)
    SideEffect { if (isMenu) lastMenu = current }
    val menu = if (isMenu) current else lastMenu
    LibraryDropdownMenu(
        expanded = isMenu,
        onDismissRequest = { manager.dialog = null }, hazeState = hazeState,
        aboveAnchor = true,
        shadowElevation = 0.dp,
        morphState = morphState,
    ) {
        when (val current = menu) {
            is ManagementDialog.VideoMenu -> {
                if (current.videos.size == 1) LibraryDropdownMenuItem("重命名", pillStyle = true) {
                    current.videos.singleOrNull()?.let { manager.dialog = ManagementDialog.RenameVideo(it) }
                }
                LibraryDropdownMenuItem("移动到", pillStyle = true) { manager.dialog = ManagementDialog.Transfer(current.videos, emptyList(), false) }
                LibraryDropdownMenuItem("复制到", pillStyle = true) { manager.dialog = ManagementDialog.Transfer(current.videos, emptyList(), true) }
                if (current.videos.size == 1) LibraryDropdownMenuItem("视频详情", pillStyle = true) {
                    manager.dialog = ManagementDialog.VideoDetails(current.videos.single())
                }
            }
            is ManagementDialog.FolderMenu -> {
                LibraryDropdownMenuItem("移动到", pillStyle = true) { manager.dialog = ManagementDialog.Transfer(current.videos, current.folders, false) }
                LibraryDropdownMenuItem("复制到", pillStyle = true) { manager.dialog = ManagementDialog.Transfer(current.videos, current.folders, true) }
            }
            else -> Unit
        }
    }
}

@Composable
private fun DestinationForm(
    title: String,
    hazeState: HazeState,
    destinations: List<Destination>,
    selected: Destination,
    onSelect: (Destination) -> Unit,
    dismiss: () -> Unit,
    focusRequester: FocusRequester? = null,
    actions: @Composable (Boolean) -> Unit,
    content: @Composable ColumnScope.(Boolean) -> Unit,
) {
    var choosing by remember { mutableStateOf(false) }
    val dismissOrBack = { if (choosing) choosing = false else dismiss() }
    Dialog(onDismissRequest = dismissOrBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val keyboard = LocalSoftwareKeyboardController.current
        val focus = LocalFocusManager.current
        SideEffect {
            // Only this form window changes; system media confirmations keep their own style.
            (view.parent as? DialogWindowProvider)?.window?.apply {
                if (attributes.dimAmount != 0f || attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                    setDimAmount(0f)
                    clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                }
            }
        }
        LaunchedEffect(Unit) {
            focusRequester?.requestFocus()
            if (focusRequester != null) keyboard?.show()
        }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize().clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = dismissOrBack,
            ).clearAndSetSemantics { })
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(24.dp), contentAlignment = Alignment.Center) {
                val shape = MaterialTheme.shapes.extraLarge
                Surface(
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().height(minOf(360.dp, maxHeight))
                        .semantics { contentDescription = title + "弹窗" },
                    shape = shape, color = Color.Transparent, contentColor = Color.Black,
                    tonalElevation = 0.dp, shadowElevation = 6.dp,
                ) {
                    Box(Modifier.fillMaxSize().clip(shape)
                        .hazeEffect(state = hazeState, style = LibraryPillHazeStyle)
                        .background(LibraryPillBackgroundColor)) {
                        // Keep the glass and outer bounds outside the page transition.
                        AnimatedContent(
                            targetState = choosing,
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            transitionSpec = {
                                val direction = if (targetState) 1 else -1
                                ((fadeIn(tween(180)) + slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { direction * it / 10 }) togetherWith
                                    (fadeOut(tween(120)) + slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -direction * it / 10 }))
                                    .using(SizeTransform(clip = true))
                            },
                            label = "destinationFormPage",
                        ) { page ->
                            val active = page == choosing
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (page) IconButton(onClick = { choosing = false }, enabled = active) {
                                        Icon(painterResource(R.drawable.ic_lucide_back), "返回表单", tint = Color.Black)
                                    }
                                    Text(if (page) "保存位置" else title, style = MaterialTheme.typography.headlineSmall, color = Color.Black)
                                }
                                if (page) {
                                    val listState = rememberLazyListState(initialFirstVisibleItemIndex = destinations.indexOf(selected).coerceAtLeast(0))
                                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState,
                                        contentPadding = PaddingValues(vertical = 4.dp), userScrollEnabled = active) {
                                        items(destinations, key = { it.volume + ":" + it.path }) { destination ->
                                            val selectionColor by animateGrayColor(
                                                LibraryPillSelectionColor.copy(alpha = if (selected == destination) LibraryPillSelectionColor.alpha else 0f),
                                            )
                                            val checkColor by animateGrayColor(Color.Black.copy(alpha = if (selected == destination) 1f else 0f))
                                            Row(Modifier.fillMaxWidth().clip(ContinuousRoundedShape(12.dp))
                                                .background(selectionColor)
                                                .clickable(enabled = active, interactionSource = null, indication = GrayIndication()) { onSelect(destination); choosing = false }.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(destination.path, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    if (destination.volume != MediaStore.VOLUME_EXTERNAL_PRIMARY) Text(destination.volume, style = MaterialTheme.typography.bodySmall)
                                                }
                                                Icon(painterResource(R.drawable.ic_lucide_check), if (selected == destination) "已选择" else null,
                                                    Modifier.size(18.dp), tint = checkColor)
                                            }
                                        }
                                    }
                                } else Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState(), enabled = active), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        content(active)
                                    }
                                    Row(Modifier.fillMaxWidth().clip(ContinuousRoundedShape(16.dp)).background(LibraryPillSelectionColor)
                                        .clickable(enabled = active, interactionSource = null, indication = GrayIndication()) { choosing = true; focus.clearFocus(); keyboard?.hide() }.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Icon(painterResource(R.drawable.ic_lucide_folder), null, Modifier.size(22.dp), tint = Color.Black)
                                        Column(Modifier.weight(1f)) {
                                            Text("保存位置", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(selected.path, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Icon(painterResource(R.drawable.ic_lucide_chevron), "选择位置", Modifier.size(18.dp), tint = Color.Black)
                                    }
                                }
                                Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.BottomEnd) {
                                    if (page) TextButton(onClick = { choosing = false }, enabled = active, colors = ButtonDefaults.textButtonColors(contentColor = Color.Black)) { Text("返回") }
                                    else actions(active)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormActions(dismiss: () -> Unit, label: String, enabled: Boolean, confirm: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = dismiss, colors = ButtonDefaults.textButtonColors(contentColor = Color.Black)) { Text("取消") }
        Button(onClick = confirm, enabled = enabled, shape = ContinuousRoundedShape(22.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White)) { Text(label) }
    }
}

private data class Destination(val volume: String, val path: String)

private fun folderDestinations(folders: List<FolderItem>): List<Destination> {
    val volumes = (listOf(MediaStore.VOLUME_EXTERNAL_PRIMARY) + folders.map { it.volumeName }).distinct()
    return (volumes.flatMap { volume -> listOf("Movies/", "DCIM/", "Download/").map { Destination(volume, it) } } +
        folders.filter { runCatching { MediaPaths.path(it.relativePath) }.isSuccess }
            .map { Destination(it.volumeName, it.relativePath) }).distinct()
}

@Composable
private fun CreateFolderDialog(folders: List<FolderItem>, parentFolder: FolderItem?, hazeState: HazeState, dismiss: () -> Unit, confirm: (String, String, String) -> Unit) {
    val destinations = remember(folders) { folderDestinations(folders) }
    var selected by remember {
        mutableStateOf(destinations.firstOrNull { it.volume == parentFolder?.volumeName && it.path == parentFolder.relativePath } ?: destinations.first())
    }
    var name by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val error = if (name.isNotBlank()) runCatching { MediaPaths.folderName(name) }.exceptionOrNull()?.message else null
    val canCreate = name.isNotBlank() && error == null && !submitted
    val create = {
        if (canCreate && !submitted) {
            submitted = true
            confirm(selected.volume, selected.path, name)
        }
    }
    DestinationForm("新建文件夹", hazeState, destinations, selected, { selected = it }, dismiss,
        focusRequester = focusRequester, actions = { active -> FormActions(dismiss, "新建", canCreate && active) { create() } }) { active ->
        Text("为视频取一个新去处，空文件夹也会保留。", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(name, { name = it }, label = { Text("文件夹名称") }, placeholder = { Text("例如：旅行视频") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).focusRequester(focusRequester),
            shape = ContinuousRoundedShape(16.dp), singleLine = true, isError = error != null, enabled = active,
            supportingText = if (error != null) { { Text(error) } } else null,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Black.copy(alpha = 0.5f), focusedLabelColor = Color.Black, cursorColor = Color.Black),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { create() }))
    }
}

@Composable
private fun DestinationDialog(
    title: String, folders: List<FolderItem>, actionLabel: String, hazeState: HazeState, hint: String,
    dismiss: () -> Unit, confirm: (String, String, String) -> Unit,
) {
    val destinations = remember(folders) { folderDestinations(folders) }
    var selected by remember { mutableStateOf(destinations.first()) }
    var name by remember { mutableStateOf("") }
    val error = if (name.isNotBlank()) runCatching { MediaPaths.folderName(name) }.exceptionOrNull()?.message else null
    val submit = { if (error == null) confirm(selected.volume, selected.path, name) }
    DestinationForm(title, hazeState, destinations, selected, { selected = it }, dismiss,
        actions = { active -> FormActions(dismiss, actionLabel, error == null && active) { submit() } }) { active ->
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(name, { name = it }, label = { Text("新建子文件夹（可选）") }, placeholder = { Text("留空则使用所选位置") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = ContinuousRoundedShape(16.dp), singleLine = true,
            isError = error != null, enabled = active, supportingText = if (error != null) { { Text(error) } } else null,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Black.copy(alpha = 0.5f), focusedLabelColor = Color.Black, cursorColor = Color.Black),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { submit() }))
    }
}
