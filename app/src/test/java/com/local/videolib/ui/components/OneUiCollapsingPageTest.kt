package com.local.videolib.ui.components

import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.ViewCompat
import androidx.core.view.children
import androidx.core.view.descendants
import com.local.videolib.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
class OneUiCollapsingPageTest {
    private lateinit var activity: ActivityController<AppCompatActivity>
    private lateinit var host: OneUiCollapsingPageView

    @Before fun createPage() {
        activity = Robolectric.buildActivity(AppCompatActivity::class.java)
        activity.get().setTheme(R.style.Theme_VideoLib_Settings)
        activity.setup().visible()
        host = OneUiCollapsingPageView(activity.get())
        activity.get().setContentView(host)
        host.update("视频", "12 个视频", "videos", null)
        layoutWindow()
    }

    @After fun destroyPage() {
        if (::host.isInitialized) host.close()
        if (::activity.isInitialized) activity.pause().stop().destroy()
    }

    @Test fun entryUsesACompactHeaderAboveAFullWindowBody() {
        assertEquals(-host.root.appBarLayout.totalScrollRange, host.root.appBarLayout.top)
        val position = IntArray(2)
        host.root.appBarLayout.getLocationInWindow(position)
        assertEquals(position[1] + host.root.appBarLayout.height, host.headerHeightPx.intValue)
        assertEquals(host.height, host.root.findViewById<FrameLayout>(R.id.settings_container).height)
        assertEquals(0f, host.glass.pillFraction, 0f)
    }

    @Test fun enabledActionShadowsCanExtendPastNativeToolbarAncestors() {
        val overflowHost = OneUiCollapsingPageView(activity.get(), allowActionShadowOverflow = true)
        try {
            val actionView = overflowHost.root.toolbar.children.filterIsInstance<ComposeView>().single()
            val actionContainers = generateSequence<ViewGroup>(actionView) { it.parent as? ViewGroup }
                .takeWhile { it !== overflowHost.root }
                .toList()
            assertTrue(overflowHost.root.appBarLayout in actionContainers)
            actionContainers.forEach { group ->
                assertFalse(group.javaClass.simpleName, group.clipChildren)
                assertFalse(group.javaClass.simpleName, group.clipToPadding)
            }
            assertTrue(host.root.toolbar.clipChildren)
        } finally {
            overflowHost.close()
        }
    }

    @Test fun headerInsetUpdatesDuringNativeLayout() {
        val initial = host.headerHeightPx.intValue
        host.root.setExpanded(true, false)
        host.requestLayout()
        host.measure(View.MeasureSpec.makeMeasureSpec(host.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(host.height, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, host.measuredWidth, host.measuredHeight)
        assertTrue(host.headerHeightPx.intValue > initial)
        assertEquals(false, host.root.viewTreeObserver.dispatchOnPreDraw())
    }

    @Test fun reducedExpandedHeightPreservesTheCompactInset() {
        val compactInset = host.headerHeightPx.intValue
        host.root.setExpanded(true, false)
        layoutWindow()
        val shorterHeight = host.root.appBarLayout.height
        assertTrue(host.headerHeightPx.intValue > compactInset)

        host.root.appBarLayout.seslSetCustomHeightProportion(false, 0f)
        layoutWindow()
        assertEquals(host.root.appBarLayout.height * 0.85f, shorterHeight.toFloat(), 1f)
        host.root.setExpanded(false, false)
        layoutWindow()
        assertEquals(compactInset, host.headerHeightPx.intValue)
    }

    @Test fun folderCoverReplacesOnlyTheExpandedLabelsAndUsesTheMeasuredOffset() {
        host.update("相机", "20 个视频", "folder:1", {}, hasExpandedCover = true)
        layoutWindow()
        assertEquals("相机", host.root.collapsedTitle)
        assertEquals("20 个视频", host.root.collapsedSubtitle)
        assertEquals("", host.root.expandedTitle)
        assertEquals("", host.root.expandedSubtitle)
        assertEquals(0f, host.glass.coverExpansion, 0f)

        host.root.setExpanded(true, false)
        layoutWindow()
        assertEquals(1f, host.glass.coverExpansion, 0f)
        assertEquals(1f, host.glass.pillFraction, 0f)
        host.root.setExpanded(false, false)
        layoutWindow()
        assertEquals(0f, host.glass.coverExpansion, 0f)

        host.update("相机", "20 个视频", "folder:1", {})
        layoutWindow()
        assertEquals("相机", host.root.expandedTitle)
        assertEquals("20 个视频", host.root.expandedSubtitle)
    }

    @Test fun folderActionsStayNearTheStatusBarWhenTheCoverExpands() {
        val folder = OneUiCollapsingPageView(activity.get(), pinToolbarToTop = true)
        try {
            activity.get().setContentView(folder)
            folder.update("相机", "20 个视频", "folder:1", {}, hasExpandedCover = true)
            layoutWindow(folder)
            val toolbarPosition = IntArray(2)
            folder.root.toolbar.getLocationInWindow(toolbarPosition)
            val compactTop = toolbarPosition[1]
            val compactInset = folder.headerHeightPx.intValue

            folder.root.setExpanded(true, false)
            layoutWindow(folder)
            folder.root.toolbar.getLocationInWindow(toolbarPosition)
            assertEquals(compactTop.toFloat(), toolbarPosition[1].toFloat(), 1f)
            assertTrue(folder.headerHeightPx.intValue > compactInset)
        } finally {
            folder.close()
        }
    }

    @Test fun downwardDragsExpandAndUpwardDragsRestoreTheEntryPosition() {
        val initial = host.headerHeightPx.intValue
        val content = host.root.findViewById<FrameLayout>(R.id.settings_container).getChildAt(0)
        val helper = NestedScrollingChildHelper(content).apply { isNestedScrollingEnabled = true }
        assertTrue(helper.startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH))
        repeat(6) {
            val consumed = IntArray(2)
            helper.dispatchNestedScroll(0, 0, 0, -12, null, ViewCompat.TYPE_TOUCH, consumed)
            assertEquals(-12, consumed[1])
            layoutWindow()
        }
        assertEquals(initial + 72, host.headerHeightPx.intValue)
        repeat(6) {
            val consumed = IntArray(2)
            helper.dispatchNestedPreScroll(0, 12, consumed, null, ViewCompat.TYPE_TOUCH)
            assertEquals(12, consumed[1])
            layoutWindow()
        }
        helper.stopNestedScroll(ViewCompat.TYPE_TOUCH)
        assertEquals(initial, host.headerHeightPx.intValue)
    }

    @Test fun allFourPageTitlesUseTheDynamicAccent() = assertTitleColors()

    @Test @Config(qualifiers = "w412dp-h892dp-port-night")
    fun darkPageTitlesUseTheDynamicAccent() = assertTitleColors()

    @Test fun returningToARootPageClearsTheBackSurface() {
        var backClicks = 0
        host.update("旅行", "3 个视频", "folder:1", { backClicks++ })
        layoutWindow()
        val back = host.root.toolbar.children.filterIsInstance<ImageButton>().first()
        assertEquals(48 * host.resources.displayMetrics.density, host.glass.backBounds.width, 0.5f)
        assertEquals(16 * host.resources.displayMetrics.density, host.glass.backBounds.left, 0.5f)
        assertEquals(host.context.getColor(R.color.settings_accent), back.imageTintList?.defaultColor)
        back.performClick()
        assertEquals(1, backClicks)
        host.update("文件夹", "2 个文件夹", "folders", null)
        layoutWindow()
        assertEquals(0f, host.glass.backBounds.width, 0f)
    }

    @Test fun scrolledContentFadesTheTitleAndRevealsTheBackPill() {
        host.update("回收站", "3 个视频", "trash", {})
        var offset = 0
        host.scrollPosition = { offset }
        layoutWindow()
        val title = host.root.toolbar.children.filterIsInstance<TextView>().first { it.text == "回收站" }
        assertEquals(255, Color.alpha(title.currentTextColor))
        offset = host.root.toolbar.height
        host.root.viewTreeObserver.dispatchOnPreDraw()
        assertEquals(1f, host.glass.pillFraction, 0f)
        assertEquals(0, Color.alpha(title.currentTextColor))
        offset = 0
        host.root.viewTreeObserver.dispatchOnPreDraw()
        assertEquals(0f, host.glass.pillFraction, 0f)
        assertEquals(255, Color.alpha(title.currentTextColor))
    }

    private fun assertTitleColors() {
        val accent = host.context.getColor(R.color.settings_accent) and 0x00ffffff
        for (title in listOf("视频", "文件夹", "旅行", "回收站")) {
            host.update(title, "3 项", title, {})
            layoutWindow()
            assertEquals(-host.root.appBarLayout.totalScrollRange, host.root.appBarLayout.top)
            for (expanded in listOf(true, false)) {
                host.root.setExpanded(expanded, false)
                layoutWindow()
                val titles = host.root.appBarLayout.descendants.filterIsInstance<TextView>()
                    .filter { it.text.toString() == title }.toList()
                assertTrue(titles.size >= 2)
                titles.forEach { assertEquals(accent, it.currentTextColor and 0x00ffffff) }
            }
        }
    }

    private fun layoutWindow(page: OneUiCollapsingPageView = host) {
        val density = page.resources.displayMetrics.density
        val width = (412 * density).toInt()
        val height = (892 * density).toInt()
        repeat(4) {
            page.requestLayout()
            page.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            page.layout(0, 0, width, height)
            page.root.viewTreeObserver.dispatchOnPreDraw()
        }
    }
}
