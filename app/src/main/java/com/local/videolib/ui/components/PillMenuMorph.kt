package com.local.videolib.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import com.local.videolib.R
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CompletableDeferred
import kotlin.math.roundToInt

@Stable
internal class PillMenuMorphState(val contentLayer: GraphicsLayer) {
    var sourceBounds by mutableStateOf(Rect.Zero)
    internal var transitionState by mutableStateOf(MutableTransitionState(false))
    internal var overlayAttached by mutableStateOf(false)
    internal var requestedExpanded by mutableStateOf(false)
    internal var overlayReady by mutableStateOf(false)
    val popupVisible: Boolean
        get() = overlayAttached && (requestedExpanded || transitionState.currentState || transitionState.targetState || !transitionState.isIdle)
    var sourceElevation by mutableStateOf(0.dp)
    var sourceOpacity by mutableFloatStateOf(1f)
    internal var sourceShape: Shape by mutableStateOf(ContinuousPillShape)
    internal var sourceBackgroundColor: Color by mutableStateOf(LibraryPillBackgroundColor)
    internal var sourceBlurOpacity by mutableFloatStateOf(1f)
    internal var afterClose: (() -> Unit)? = null
}

@Composable
internal fun rememberPillMenuMorphState(): PillMenuMorphState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { PillMenuMorphState(layer) }
}

internal fun Modifier.capturePillMenuContent(state: PillMenuMorphState): Modifier = drawWithContent {
    state.contentLayer.record { this@drawWithContent.drawContent() }
    drawLayer(state.contentLayer)
}

internal typealias PillMenuActionDispatcher = (() -> Unit) -> Unit
internal val LocalPillMenuAction = staticCompositionLocalOf<PillMenuActionDispatcher?> { null }
internal val LocalPillMenuInputEnabled = staticCompositionLocalOf { true }

private class PillMenuOverlayEntry(val state: PillMenuMorphState, val content: @Composable () -> Unit)

@Stable
private class PillMenuOverlayHostState {
    val entries = mutableStateListOf<PillMenuOverlayEntry>()
    var origin by mutableStateOf(Offset.Zero)
}

private val LocalPillMenuOverlayHost = staticCompositionLocalOf<PillMenuOverlayHostState?> { null }

/** Keep the source and its expanding menu in the same window and render frame. */
@Composable
internal fun PillMenuOverlayHost(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val host = remember { PillMenuOverlayHostState() }
    val menuVisible = host.entries.any { it.state.popupVisible }
    CompositionLocalProvider(LocalPillMenuOverlayHost provides host) {
        Box(modifier.fillMaxSize().onGloballyPositioned { host.origin = it.boundsInWindow().topLeft }) {
            Box(Modifier.matchParentSize().then(if (menuVisible) Modifier.clearAndSetSemantics { } else Modifier), content = content)
            host.entries.forEach { entry -> key(entry.state) { entry.content() } }
        }
    }
}

/** Register while closed, so opening never waits for a new window or an overlay attachment. */
@Composable
internal fun PillMenuMorphPopup(state: PillMenuMorphState, expanded: Boolean, onDismiss: () -> Unit,
    hazeState: HazeState, above: Boolean, shadowElevation: Dp, contentWidth: Modifier,
    content: @Composable ColumnScope.() -> Unit) {
    val host = checkNotNull(LocalPillMenuOverlayHost.current) { "A pill menu needs an overlay host in its own window" }
    state.requestedExpanded = expanded
    state.transitionState.targetState = expanded && state.overlayReady
    val overlayContent by rememberUpdatedState<@Composable () -> Unit> {
        PillMenuMorphPanel(state, onDismiss, hazeState, above, shadowElevation, host.origin, contentWidth, content)
    }
    DisposableEffect(host, state) {
        val entry = PillMenuOverlayEntry(state) { overlayContent() }
        host.entries.add(entry)
        state.overlayAttached = true
        onDispose {
            state.overlayAttached = false
            state.overlayReady = false
            state.requestedExpanded = false
            state.transitionState = MutableTransitionState(false)
            state.afterClose = null
            host.entries.remove(entry)
        }
    }
}

/** A single glass rectangle morphs between the complete tool pill and the menu. */
@Composable
private fun PillMenuMorphPanel(state: PillMenuMorphState, onDismiss: () -> Unit,
    hazeState: HazeState, above: Boolean, shadowElevation: Dp, hostOrigin: Offset, contentWidth: Modifier,
    content: @Composable ColumnScope.() -> Unit) {
    val expanded = state.requestedExpanded
    @Suppress("DEPRECATION")
    val transition = updateTransition(state.transitionState, label = "PillMenuMorph")
    val progress by transition.animateFloat(transitionSpec = { tween(if (targetState) 260 else 210, easing = FastOutSlowInEasing) }, label = "bounds") { if (it) 1f else 0f }
    val visible = state.popupVisible
    LaunchedEffect(visible) {
        if (!visible) {
            state.overlayReady = false
            val action = state.afterClose
            state.afterClose = null
            action?.invoke()
        }
    }
    if (!visible || state.sourceBounds.isEmpty) return
    val preparedFrame = remember { CompletableDeferred<Unit>() }
    val preparationLayer = rememberGraphicsLayer()
    LaunchedEffect(preparedFrame) {
        preparedFrame.await()
        // Publish readiness before the next draw, never halfway through the current draw.
        withFrameNanos { }
        if (state.popupVisible) state.overlayReady = true
    }
    BackHandler(onBack = onDismiss)
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val density = LocalDensity.current
    val menuCornerRadius = dimensionResource(R.dimen.library_popup_corner_radius)
    val direction = LocalLayoutDirection.current
    val topInset = WindowInsets.safeDrawing.getTop(density)
    val bottomInset = WindowInsets.safeDrawing.getBottom(density)
    val horizontalInset = maxOf(WindowInsets.safeDrawing.getLeft(density, direction), WindowInsets.safeDrawing.getRight(density, direction))
    var frameClip by remember { mutableStateOf(Rect.Zero) }
    var radiusPx by remember { mutableFloatStateOf(0f) }
    var cornerSmoothing by remember { mutableFloatStateOf(1f) }
    SubcomposeLayout(Modifier.fillMaxSize().drawWithContent {
        if (state.overlayReady) {
            drawContent()
        } else {
            // Record the complete first frame offscreen while the original pill stays visible.
            preparationLayer.record { this@drawWithContent.drawContent() }
            preparedFrame.complete(Unit)
        }
    }.focusRequester(focusRequester).focusable().semantics {
        paneTitle = "更多操作"
        isTraversalGroup = true
    }) { constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val margin = 8.dp.roundToPx() + horizontalInset
        val minTop = maxOf(8.dp.roundToPx(), topInset)
        val minBottom = maxOf(8.dp.roundToPx(), bottomInset)
        val maxMenuWidth = minOf(320.dp.roundToPx(), width - 2 * margin).coerceAtLeast(1)
        val maxMenuHeight = (height - minTop - minBottom).coerceAtLeast(1)
        val menu = subcompose("menu") {
            CompositionLocalProvider(
                LocalPillMenuInputEnabled provides (expanded && progress > 0.97f),
                LocalPillMenuAction provides { action ->
                    if (state.afterClose == null) { state.afterClose = action; onDismiss() }
                },
            ) {
                Column(contentWidth.drawWithContent {
                    val clip = frameClip
                    val path = continuousRoundedPath(Rect(0f, 0f, clip.width, clip.height), radiusPx, smoothing = cornerSmoothing)
                    clipPath(path) { this@drawWithContent.drawContent() }
                }.graphicsLayer { alpha = ((progress - 0.3f) / 0.7f).coerceIn(0f, 1f) }
                    .verticalScroll(rememberScrollState(), enabled = expanded && progress > 0.97f).padding(vertical = 8.dp), content = content)
            }
        }.single().measure(Constraints(maxWidth = maxMenuWidth, maxHeight = maxMenuHeight))
        val source = state.sourceBounds.translate(-hostOrigin)
        val target = pillMenuTarget(IntRect(source.left.roundToInt(), source.top.roundToInt(), source.right.roundToInt(), source.bottom.roundToInt()),
            IntSize(width, height), IntSize(menu.width, menu.height), above, margin, minTop, minBottom, direction)
        val targetRect = Rect(target.left.toFloat(), target.top.toFloat(), target.right.toFloat(), target.bottom.toFloat())
        val frame = pillMenuFrame(source, targetRect, progress)
        frameClip = frame
        radiusPx = (source.height / 2) + (menuCornerRadius.toPx() - source.height / 2) * progress
        val sourceIsCircle = state.sourceShape == ContinuousPillShape && source.width == source.height
        cornerSmoothing = if (sourceIsCircle) progress else 1f
        val panelWidth = frame.width.roundToInt().coerceAtLeast(1)
        val panelHeight = frame.height.roundToInt().coerceAtLeast(1)
        val dismiss = subcompose("dismiss") {
            Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss).clearAndSetSemantics { })
        }.single().measure(Constraints.fixed(width, height))
        val background = subcompose("glass") {
            val sourceColor = state.sourceBackgroundColor
            val color = when {
                progress <= 0f || sourceColor == LibraryPillBackgroundColor -> sourceColor
                progress >= 1f -> LibraryPillBackgroundColor
                else -> lerp(sourceColor, LibraryPillBackgroundColor, progress)
            }
            LibraryPillSurface(hazeState, ContinuousRoundedShape(with(density) { radiusPx.toDp() }, cornerSmoothing),
                Modifier.fillMaxSize(),
                shadowElevation = (state.sourceElevation.value + (shadowElevation.value - state.sourceElevation.value) * progress).dp,
                opacity = state.sourceOpacity + (1f - state.sourceOpacity) * progress,
                backgroundColor = color,
                blurOpacity = state.sourceBlurOpacity + (1f - state.sourceBlurOpacity) * progress,
            ) { }
        }.single().measure(Constraints.fixed(panelWidth, panelHeight))
        val sourceIcons = subcompose("sourceIcons") {
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = (1 - progress / 0.35f).coerceIn(0f, 1f) }) {
                val clip = frameClip
                val path = continuousRoundedPath(clip, radiusPx, smoothing = cornerSmoothing)
                clipPath(path) { translate(source.left, source.top) { drawLayer(state.contentLayer) } }
            }
        }.single().measure(Constraints.fixed(width, height))
        layout(width, height) {
            dismiss.place(0, 0)
            background.place(frame.left.roundToInt(), frame.top.roundToInt())
            sourceIcons.place(0, 0)
            menu.place(frame.left.roundToInt(), frame.top.roundToInt())
        }
    }
}
