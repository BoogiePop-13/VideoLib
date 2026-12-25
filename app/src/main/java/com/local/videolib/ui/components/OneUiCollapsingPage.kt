package com.local.videolib.ui.components

import android.content.Context
import android.content.res.Configuration
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.Toolbar
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.IntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.descendants
import com.local.videolib.R
import com.local.videolib.ui.settings.OneUiSettingsLayout
import com.local.videolib.ui.settings.OneUiSettingsOverlay
import com.local.videolib.ui.settings.SettingsGlassState
import com.local.videolib.ui.theme.VideoLibTheme
import com.local.videolib.ui.theme.oneUiSettingsTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import dev.oneuiproject.oneui.layout.ToolbarLayout
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/** The approved settings app bar hosts Compose content through native nested-scroll interop. */
@Composable
internal fun OneUiCollapsingPage(
    title: String,
    subtitle: String,
    pageKey: Any,
    scrollOffset: () -> Int,
    onBack: (() -> Unit)?,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    edgeColor: Color = MaterialTheme.colorScheme.surface,
    scrollState: ScrollableState? = null,
    onScrollbarDrag: (Float) -> Unit = {},
    allowActionShadowOverflow: Boolean = false,
    savedExpansion: MutableState<Boolean>? = null,
    titleOpacity: () -> Float = { 1f },
    hasExpandedCover: Boolean = false,
    pinToolbarToTop: Boolean = false,
    actions: @Composable (headerOverlap: () -> Float) -> Unit,
    content: @Composable (headerHeight: IntState, coverExpansion: () -> Float) -> Unit,
) {
    val composition = rememberCompositionContext()
    val currentContent by rememberUpdatedState(content)
    val currentActions by rememberUpdatedState(actions)
    val currentScrollOffset by rememberUpdatedState(scrollOffset)
    val currentScrollState by rememberUpdatedState(scrollState)
    val currentScrollbarDrag by rememberUpdatedState(onScrollbarDrag)
    val currentHaze by rememberUpdatedState(hazeState)
    val canvas = MaterialTheme.colorScheme.surface
    val currentEdgeColor by rememberUpdatedState(edgeColor)
    val accent = MaterialTheme.colorScheme.primary
    key(accent, canvas, allowActionShadowOverflow, pinToolbarToTop) {
        AndroidView(
            factory = { context ->
                OneUiCollapsingPageView(context, allowActionShadowOverflow, pinToolbarToTop).apply {
                    scrollPosition = { currentScrollOffset() }
                    setCompositions(composition,
                        body = {
                            // https://developer.android.com/develop/ui/compose/touch-input/scroll/nested-scroll-modifiers
                            val interop = rememberNestedScrollInteropConnection()
                            val coverExpansion = remember(glass) { { glass.coverExpansion } }
                            Box(Modifier.fillMaxSize().nestedScroll(interop)) {
                                currentContent(headerHeightPx, coverExpansion)
                            }
                        },
                        overlay = {
                            Box(Modifier.fillMaxSize()) {
                                OneUiSettingsOverlay(currentEdgeColor, glass, currentHaze)
                                OneUiPageScrollbar(
                                    currentScrollState,
                                    headerHeightPx,
                                    onGrab = ::beginScrollbarDrag,
                                    beforeSeek = ::collapseBeforeScrollbarSeek,
                                    onDrag = currentScrollbarDrag,
                                )
                            }
                        },
                        actions = { currentActions(remember(glass) { { glass.pillFraction } }) },
                    )
                }
            },
            update = { host ->
                host.update(title, subtitle, pageKey, onBack, savedExpansion, hasExpandedCover)
                host.setTitleOpacity(titleOpacity())
            },
            onRelease = { host -> host.close() },
            modifier = modifier.fillMaxSize(),
        )
    }
}

/** Read the inset during measurement so native app-bar motion reaches the same layout pass. */
@Composable
internal fun OneUiHeaderSpacer(headerHeight: IntState, modifier: Modifier = Modifier) {
    Layout(content = {}, modifier = modifier.fillMaxWidth()) { _, constraints ->
        layout(constraints.maxWidth, constraints.constrainHeight(headerHeight.intValue)) {}
    }
}

/** An empty page has no list scroll range, so forward its drag directly to the native app bar. */
@Composable
internal fun OneUiEmptyContent(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val dispatcher = remember { NestedScrollDispatcher() }
    val connection = remember { object : NestedScrollConnection {} }
    val drag = rememberDraggableState { delta ->
        val available = Offset(0f, delta)
        val consumed = dispatcher.dispatchPreScroll(available, NestedScrollSource.UserInput)
        dispatcher.dispatchPostScroll(Offset.Zero, available - consumed, NestedScrollSource.UserInput)
    }
    Box(
        modifier.nestedScroll(connection, dispatcher).draggable(drag, Orientation.Vertical,
            onDragStopped = { velocity ->
                val available = Velocity(0f, velocity)
                val consumed = dispatcher.dispatchPreFling(available)
                dispatcher.dispatchPostFling(Velocity.Zero, available - consumed)
            },
        ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** One native app bar per screen keeps title, gestures, insets and toolbar actions coordinated. */
internal class OneUiCollapsingPageView(
    context: Context,
    allowActionShadowOverflow: Boolean = false,
    pinToolbarToTop: Boolean = false,
) : FrameLayout(context), AutoCloseable {
    private val themed = ContextThemeWrapper(context, context.oneUiSettingsTheme())
    val root = LayoutInflater.from(themed).inflate(R.layout.activity_oneui_settings, this, false) as ToolbarLayout
    val glass = SettingsGlassState()
    // A zero-height first item is skipped by lazy lists before the native bar is measured.
    val headerHeightPx = mutableIntStateOf(
        themed.obtainStyledAttributes(intArrayOf(androidx.appcompat.R.attr.actionBarSize)).use { attributes ->
            maxOf(root.toolbar.layoutParams.height, root.toolbar.minimumHeight,
                attributes.getDimensionPixelSize(0, 0))
        },
    )
    var scrollPosition: () -> Int = { 0 }
    private val remainingHeaderHeight = mutableIntStateOf(0)
    private var scrollbarCollapseRequested = false
    private var pageKey: Any? = null
    private var backAction: (() -> Unit)? = null
    private var savedExpansion: MutableState<Boolean>? = null
    private var titleLabels = emptyList<TextView>()
    private val body = ComposeView(themed)
    private val actions = ComposeView(themed)
    private val overlay = root.findViewById<ComposeView>(R.id.settings_glass_container)
    private val layout: OneUiSettingsLayout
    private val binding: AutoCloseable

    init {
        root.setTitle(" ")
        root.setSubtitle(" ")
        root.showNavigationButtonAsBack = true
        layout = OneUiSettingsLayout(root, pinToolbarToTop)
        root.findViewById<FrameLayout>(R.id.settings_container).addView(body,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val density = resources.displayMetrics.density
        root.toolbar.addView(actions, Toolbar.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.END or Gravity.CENTER_VERTICAL,
        ))
        if (allowActionShadowOverflow) {
            // The toolbar action view is only as large as the pill, so its shadow crosses these bounds.
            generateSequence<ViewGroup>(actions) { it.parent as? ViewGroup }
                .takeWhile { it !== root }
                .forEach {
                    it.clipChildren = false
                    it.clipToPadding = false
                }
        }
        addView(root, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        binding = layout.attachContent(body, glass, (16 * density).roundToInt(),
            scrollOffset = { scrollPosition() },
            onHeaderBottomChanged = { height ->
                val bar = root.appBarLayout
                val range = bar.totalScrollRange
                remainingHeaderHeight.intValue = (range + bar.top).coerceAtLeast(0)
                if (headerHeightPx.intValue != height) {
                    if (range > 0) savedExpansion?.value = -bar.top < range / 2f
                    headerHeightPx.intValue = height
                    body.requestLayout()
                }
            },
        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        layout.updateExpandedHeight()
    }

    fun beginScrollbarDrag() {
        scrollbarCollapseRequested = false
    }

    suspend fun collapseBeforeScrollbarSeek() {
        if (remainingHeaderHeight.intValue == 0) return
        if (!scrollbarCollapseRequested) {
            scrollbarCollapseRequested = true
            root.setExpanded(false, true)
        }
        // A direct list seek bypasses nested scrolling. Wait for the native animation to free its space.
        snapshotFlow { remainingHeaderHeight.intValue }.first { it == 0 }
    }

    fun setCompositions(
        parent: CompositionContext,
        body: @Composable () -> Unit,
        overlay: @Composable () -> Unit,
        actions: @Composable () -> Unit,
    ) {
        for ((view, content) in listOf(this.body to body, this.overlay to overlay, this.actions to actions)) {
            view.setParentCompositionContext(parent)
            view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            view.setContent(content)
        }
    }

    fun update(
        title: String,
        subtitle: String,
        pageKey: Any,
        onBack: (() -> Unit)?,
        savedExpansion: MutableState<Boolean>? = null,
        hasExpandedCover: Boolean = false,
    ) {
        val expansionStateChanged = this.savedExpansion !== savedExpansion
        this.savedExpansion = savedExpansion
        val coverChanged = glass.hasExpandedCover != hasExpandedCover
        glass.hasExpandedCover = hasExpandedCover
        val titleChanged = root.collapsedTitle?.toString() != title
        val subtitleChanged = root.collapsedSubtitle?.toString() != subtitle
        if (titleChanged) root.collapsedTitle = title
        if (subtitleChanged) root.collapsedSubtitle = subtitle
        root.expandedTitle = if (hasExpandedCover) "" else title
        root.expandedSubtitle = if (hasExpandedCover) "" else subtitle
        if (titleChanged || subtitleChanged || coverChanged) {
            titleLabels = root.appBarLayout.descendants.filterIsInstance<TextView>()
                .filter { it.text.toString() == title || it.text.toString() == subtitle }
                .toList()
        }
        if (this.pageKey != pageKey || backAction !== onBack) {
            backAction = onBack
            layout.setBackAction(onBack)
        }
        if (this.pageKey != pageKey || expansionStateChanged) {
            this.pageKey = pageKey
            root.setExpanded(savedExpansion?.value ?: false, false)
        }
    }

    fun setTitleOpacity(opacity: Float) {
        // Keep horizontal fading independent of SESL's vertical collapse and content overlap.
        titleLabels.forEach { if (it.transitionAlpha != opacity) it.transitionAlpha = opacity }
    }

    override fun close() {
        binding.close()
        body.disposeComposition()
        overlay.disposeComposition()
        actions.disposeComposition()
    }
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO, widthDp = 412, heightDp = 892)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 412, heightDp = 892)
@Composable
private fun OneUiCollapsingPagePreview() {
    VideoLibTheme {
        OneUiCollapsingPage("视频", "12 个视频", "preview", { 0 }, null, rememberHazeState(), actions = {}) { header, _ ->
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                OneUiHeaderSpacer(header)
                Text("视频媒体库", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Preview(name = "浅色空页面", uiMode = Configuration.UI_MODE_NIGHT_NO, widthDp = 412, heightDp = 892)
@Preview(name = "纯黑空页面", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 412, heightDp = 892)
@Composable
private fun OneUiEmptyContentPreview() {
    VideoLibTheme {
        OneUiCollapsingPage("文件夹", "0 个文件夹", "preview-empty", { 0 }, null, rememberHazeState(), actions = {}) { _, _ ->
            OneUiEmptyContent(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                Text("没有找到文件夹", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
