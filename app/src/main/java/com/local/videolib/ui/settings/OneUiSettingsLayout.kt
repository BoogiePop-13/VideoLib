package com.local.videolib.ui.settings

import android.graphics.Color
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.use
import com.local.videolib.ui.components.headerAccent
import com.local.videolib.ui.components.readableGlassAccent
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import dev.oneuiproject.oneui.layout.ToolbarLayout
import kotlin.math.roundToInt
import com.local.videolib.R
import com.local.videolib.ui.theme.oneUiAccentColor
import dev.oneuiproject.oneui.design.R as OneUiR

/** Shares the sample's native app bar across full-window preferences and Compose content. */
internal class OneUiSettingsLayout(private val root: ToolbarLayout) {
    private var bottomInset = 0
    private val accentColor = root.context.oneUiAccentColor()
    private val primary = ComposeColor(accentColor)
    private val glassIcon = root.context.obtainStyledAttributes(intArrayOf(R.attr.videoLibOnAccent)).use {
        readableGlassAccent(primary, ComposeColor(it.getColor(0, Color.WHITE)), 3f)
    }
    private val navigationIcon = root.toolbar.navigationIcon
    private val backButton = root.toolbar.children.filterIsInstance<ImageButton>().firstOrNull {
        it.drawable === root.toolbar.navigationIcon
    }

    init {
        val coordinator = root.findViewById<CoordinatorLayout>(OneUiR.id.toolbarlayout_coordinator_layout)
        root.findViewById<View>(OneUiR.id.tbl_main_content_parent).visibility = View.GONE
        // These are direct root children, outside ToolbarLayout's bounded main-content container.
        for (id in intArrayOf(R.id.settings_container, R.id.settings_glass_container)) {
            val layer = root.findViewById<View>(id)
            (layer.layoutParams as CoordinatorLayout.LayoutParams).behavior = FullWindowContentBehavior(root)
        }
        root.clipChildren = false
        root.clipToPadding = false
        coordinator.clipChildren = false
        coordinator.clipToPadding = false
        root.mainRoundedCorners = ToolbarLayout.MainRoundedCorners.NONE
        root.appBarLayout.apply {
            fitsSystemWindows = false
            setBackgroundColor(Color.TRANSPARENT)
            foreground = null
            outlineProvider = null
            elevation = 0f
            stateListAnimator = null
            bringToFront()
        }
        root.findViewById<CollapsingToolbarLayout>(OneUiR.id.toolbarlayout_collapsing_toolbar).apply {
            fitsSystemWindows = false
            setBackgroundColor(Color.TRANSPARENT)
            foreground = null
            outlineProvider = null
            contentScrim = null
            statusBarScrim = null
            setExpandedTitleColor(accentColor)
            setCollapsedTitleTextColor(accentColor)
        }
        root.toolbar.apply {
            background = null
            foreground = null
            outlineProvider = null
            elevation = 0f
            setTitleTextColor(accentColor)
        }
        root.toolbar.children.filterIsInstance<TextView>().forEach { title ->
            title.background = null
            title.foreground = null
            title.outlineProvider = null
            title.elevation = 0f
            title.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }
        backButton?.apply {
            val diameter = resources.getDimensionPixelSize(R.dimen.settings_back_diameter)
            val iconSize = resources.getDimensionPixelSize(R.dimen.settings_back_icon_size)
            val inset = (diameter - iconSize) / 2
            layoutParams = (layoutParams as androidx.appcompat.widget.Toolbar.LayoutParams).apply {
                width = diameter
                height = diameter
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
            }
            // The native 72-unit chevron sits 3 units left of the viewport center.
            val opticalOffset = (iconSize / 24f).roundToInt()
            val correction = if (layoutDirection == View.LAYOUT_DIRECTION_RTL) -opticalOffset else opticalOffset
            setPadding(inset + correction, inset, inset - correction, inset)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            imageTintList = ColorStateList.valueOf(accentColor)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            bottomInset = safe.bottom
            // Only fixed header placement uses outer padding. The list extends behind it.
            root.setPadding(safe.left, safe.top, safe.right, 0)
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    fun attach(
        list: RecyclerView,
        glass: SettingsGlassState,
        setContentPadding: (Int, Int, Int, Int) -> Unit,
    ): AutoCloseable {
        val collapsingToolbar = root.findViewById<View>(OneUiR.id.toolbarlayout_collapsing_toolbar)
        val appBarParams = collapsingToolbar.layoutParams as AppBarLayout.LayoutParams
        // Let a continuous drag reverse direction at the beginning of the list.
        appBarParams.scrollFlags = appBarParams.scrollFlags or AppBarLayout.LayoutParams.SESL_SCROLL_FLAG_NO_SCROLL_HOLD
        val horizontalPadding = list.applySettingsScrollbarStyle(accentColor)
        root.toolbar.contentInsetStartWithNavigation = horizontalPadding +
            root.resources.getDimensionPixelSize(R.dimen.settings_back_diameter) +
            root.resources.getDimensionPixelSize(R.dimen.settings_title_back_spacing)
        val barPosition = IntArray(2)
        val listPosition = IntArray(2)
        val fogFeather = root.resources.getDimensionPixelSize(R.dimen.settings_edge_fog_feather)
        val bottomSpacing = root.resources.getDimensionPixelSize(R.dimen.settings_content_bottom_spacing)
        list.clipToPadding = false
        // Apply horizontal insets before the first row is measured and anchored.
        setContentPadding(
            horizontalPadding + root.paddingLeft, list.paddingTop,
            horizontalPadding + root.paddingRight, list.paddingBottom,
        )
        fun updatePadding() {
            if (list.width > 0 && list.height > 0) {
                root.appBarLayout.getLocationInWindow(barPosition)
                list.getLocationInWindow(listPosition)
                val headerBottom = barPosition[1] + root.appBarLayout.height - listPosition[1]
                val topPadding = headerBottom.coerceAtLeast(0)
                val bottomPadding = SettingsGlassGeometry.edgeExtent(bottomInset, fogFeather) + bottomSpacing
                val leftPadding = horizontalPadding + root.paddingLeft
                val rightPadding = horizontalPadding + root.paddingRight
                if (list.paddingTop != topPadding || list.paddingBottom != bottomPadding ||
                    list.paddingLeft != leftPadding || list.paddingRight != rightPadding) {
                    val topDelta = topPadding - list.paddingTop
                    setContentPadding(leftPadding, topPadding, rightPadding, bottomPadding)
                    // RecyclerView keeps existing row coordinates when its padding changes.
                    // Move those rows with the header so the next drag still starts at the top.
                    list.offsetChildrenVertical(topDelta)
                }
            }
        }
        val header = observeHeader(list, glass, ::updatePadding,
            contentTop = { origin -> origin + (list.getChildAt(0)?.y ?: list.paddingTop.toFloat()) },
            contentLeft = { origin -> origin + (list.getChildAt(0)?.left ?: list.paddingLeft) },
        )
        val scrollbarDrag = list.attachSettingsScrollbarDrag()
        return AutoCloseable {
            scrollbarDrag.close()
            header.close()
        }
    }

    /** Compose supplies its first-item offset while the native app bar owns nested scrolling. */
    fun attachContent(
        content: View,
        glass: SettingsGlassState,
        horizontalPadding: Int,
        scrollOffset: () -> Int,
        onHeaderBottomChanged: (Int) -> Unit,
    ): AutoCloseable {
        root.toolbar.setContentInsetsRelative(horizontalPadding, horizontalPadding)
        root.toolbar.contentInsetStartWithNavigation = horizontalPadding +
            root.resources.getDimensionPixelSize(R.dimen.settings_back_diameter) +
            root.resources.getDimensionPixelSize(R.dimen.settings_title_back_spacing)
        val position = IntArray(2)
        var headerBottom = 0
        fun updatePadding() {
            if (root.appBarLayout.height <= 0 || content.width <= 0 || content.height <= 0) return
            root.appBarLayout.getLocationInWindow(position)
            headerBottom = position[1] + root.appBarLayout.height
            content.getLocationInWindow(position)
            onHeaderBottomChanged((headerBottom - position[1]).coerceAtLeast(0))
        }
        return observeHeader(content, glass, ::updatePadding,
            contentTop = { headerBottom.toFloat() - scrollOffset() },
            contentLeft = { origin -> origin + horizontalPadding + root.paddingLeft },
        )
    }

    fun setBackAction(onBack: (() -> Unit)?) {
        val icon = if (onBack != null) navigationIcon else null
        if (root.toolbar.navigationIcon !== icon) root.toolbar.navigationIcon = icon
        root.toolbar.setNavigationOnClickListener { onBack?.invoke() }
    }

    private fun observeHeader(
        content: View,
        glass: SettingsGlassState,
        updatePadding: () -> Unit,
        contentTop: (Int) -> Float,
        contentLeft: (Int) -> Int,
    ): AutoCloseable {
        val contentPosition = IntArray(2)
        val toolbarPosition = IntArray(2)
        val backPosition = IntArray(2)
        val titleColors = root.toolbar.children.filterIsInstance<TextView>().map { it to it.textColors }.toList()
        var appliedTitleAlpha = -1
        val appBarListener = AppBarLayout.OnOffsetChangedListener { _, _ -> updatePadding() }
        val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updatePadding() }
        root.appBarLayout.addOnOffsetChangedListener(appBarListener)
        content.addOnLayoutChangeListener(layoutListener)
        val listener = ViewTreeObserver.OnPreDrawListener {
            if (content.width > 0 && content.height > 0) {
                updatePadding()
                content.getLocationInWindow(contentPosition)
                root.toolbar.getLocationInWindow(toolbarPosition)
                val headerTop = toolbarPosition[1].toFloat()
                val headerBottom = headerTop + root.toolbar.height
                val collapse = SettingsGlassGeometry.collapseProgress(
                    root.appBarLayout.top, root.appBarLayout.totalScrollRange,
                )
                val fraction = collapse * SettingsGlassGeometry.headerOverlapProgress(
                    headerTop, headerBottom, contentTop(contentPosition[1]),
                )
                glass.pillFraction = fraction
                val titleAlpha = ((1f - fraction) * 255f).roundToInt()
                if (appliedTitleAlpha != titleAlpha) {
                    val tint = headerAccent(primary, glassIcon, fraction).toArgb()
                    if (backButton != null && backButton.imageTintList?.defaultColor != tint) {
                        backButton.imageTintList = ColorStateList.valueOf(tint)
                    }
                    // SESL owns view alpha. Text color handles the compact header's content overlap.
                    for ((title, colors) in titleColors) {
                        val faded = if (titleAlpha == 255) colors else colors.withAlpha(
                            (Color.alpha(colors.defaultColor) * titleAlpha / 255f).roundToInt(),
                        )
                        title.setTextColor(faded)
                    }
                    appliedTitleAlpha = titleAlpha
                }
                val back = backButton
                if (back != null && back.parent != null && back.isVisible) {
                    back.getLocationInWindow(backPosition)
                    back.translationX = SettingsGlassGeometry.alignedBackTranslation(
                        back.translationX, backPosition[0], contentLeft(contentPosition[0]),
                    )
                    back.getLocationInWindow(backPosition)
                    glass.backBounds = androidx.compose.ui.geometry.Rect(
                        backPosition[0].toFloat(), backPosition[1].toFloat(),
                        (backPosition[0] + back.width).toFloat(), (backPosition[1] + back.height).toFloat(),
                    )
                } else glass.backBounds = androidx.compose.ui.geometry.Rect.Zero
            }
            true
        }
        root.viewTreeObserver.addOnPreDrawListener(listener)
        return AutoCloseable {
            root.viewTreeObserver.takeIf { it.isAlive }?.removeOnPreDrawListener(listener)
            root.appBarLayout.removeOnOffsetChangedListener(appBarListener)
            content.removeOnLayoutChangeListener(layoutListener)
            for ((title, colors) in titleColors) title.setTextColor(colors)
        }
    }
}

private class FullWindowContentBehavior(private val root: View) : AppBarLayout.ScrollingViewBehavior() {
    override fun onMeasureChild(
        parent: CoordinatorLayout,
        child: View,
        parentWidthMeasureSpec: Int,
        widthUsed: Int,
        parentHeightMeasureSpec: Int,
        heightUsed: Int,
    ): Boolean {
        val width = SettingsGlassGeometry.viewportExtent(
            View.MeasureSpec.getSize(parentWidthMeasureSpec), root.paddingLeft, root.paddingRight,
        )
        val height = SettingsGlassGeometry.viewportExtent(
            View.MeasureSpec.getSize(parentHeightMeasureSpec), root.paddingTop, root.paddingBottom,
        )
        child.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        return true
    }

    override fun onLayoutChild(parent: CoordinatorLayout, child: View, layoutDirection: Int): Boolean {
        val left = -root.paddingLeft
        val top = -root.paddingTop
        child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
        return true
    }

    override fun onDependentViewChanged(parent: CoordinatorLayout, child: View, dependency: View) = false
}
