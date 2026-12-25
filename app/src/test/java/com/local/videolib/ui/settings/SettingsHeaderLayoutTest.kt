package com.local.videolib.ui.settings

import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.LayoutInflater
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.DrawableWrapper
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.ImageButton
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.view.descendants
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.local.videolib.R
import com.local.videolib.ui.components.ScrollbarGripFeedback
import dev.oneuiproject.oneui.layout.ToolbarLayout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsHeaderLayoutTest {
    private lateinit var activity: ActivityController<AppCompatActivity>
    private lateinit var root: ToolbarLayout
    private lateinit var list: RecyclerView
    private lateinit var layout: OneUiSettingsLayout
    private lateinit var binding: AutoCloseable
    private val glass = SettingsGlassState()

    @Before fun createSettingsWindow() {
        activity = Robolectric.buildActivity(AppCompatActivity::class.java)
        activity.get().setTheme(R.style.Theme_VideoLib_Settings)
        activity.setup().visible()
        activity.get().setContentView(R.layout.activity_oneui_settings)
        root = activity.get().findViewById<ToolbarLayout>(R.id.settings_toolbar).apply {
            setTitle("设置")
            showNavigationButtonAsBack = true
        }
        layout = OneUiSettingsLayout(root)
        val content = root.findViewById<FrameLayout>(R.id.settings_container)
        list = (LayoutInflater.from(activity.get()).inflate(
            androidx.preference.R.layout.sesl_preference_recyclerview, content, false,
        ) as RecyclerView).apply {
            isVerticalScrollBarEnabled = true
            scrollBarStyle = View.SCROLLBARS_OUTSIDE_OVERLAY
            val nativeThumb = requireNotNull(AppCompatResources.getDrawable(
                context, androidx.appcompat.R.drawable.sesl_scrollbar_handle_light,
            ))
            // Content insets can be zero even when the displayed handle has transparent sides.
            verticalScrollbarThumbDrawable = object : DrawableWrapper(nativeThumb) {
                override fun getPadding(padding: Rect): Boolean {
                    padding.setEmpty()
                    return false
                }
            }
            val nativePadding = resources.getDimensionPixelSize(androidx.preference.R.dimen.sesl_preference_padding_horizontal)
            setPadding(nativePadding, 0, nativePadding, 0)
            layoutManager = LinearLayoutManager(context)
            itemAnimator = null
            adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun getItemCount() = 40
                override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
                    object : RecyclerView.ViewHolder(TextView(parent.context).apply {
                        layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 80)
                    }) {}
                override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                    (holder.itemView as TextView).text = "选项 $position"
                }
            }
        }
        content.addView(list)
        binding = layout.attach(list, glass, list::setPadding)
        layoutWindow()
    }

    @After fun destroySettingsWindow() {
        if (::binding.isInitialized) binding.close()
        if (::activity.isInitialized) activity.pause().stop().destroy()
    }

    @Test fun initialRowsStartBelowTheCompactHeader() {
        assertEquals(-root.appBarLayout.totalScrollRange, root.appBarLayout.top)
        assertFirstRowFollowsHeader()
        assertEquals(0f, glass.pillFraction, 0f)
    }

    @Test fun expandedHeightUsesTheSharedScaleAndKeepsTheFirstRowAttached() {
        val compactInset = list.paddingTop
        root.setExpanded(true, false)
        layoutWindow()
        val shorterHeight = root.appBarLayout.height
        assertFirstRowFollowsHeader()

        root.appBarLayout.seslSetCustomHeightProportion(false, 0f)
        layoutWindow()
        assertEquals(root.appBarLayout.height * 0.85f, shorterHeight.toFloat(), 1f)
        root.setExpanded(false, false)
        layoutWindow()
        assertEquals(compactInset, list.paddingTop)
        assertFirstRowFollowsHeader()
    }

    @Test fun compactTitleStartsOutsideTheBackCircleWithSpacing() {
        val title = root.toolbar.children.filterIsInstance<TextView>().first { it.text == "设置" }
        val position = IntArray(2)
        title.getLocationInWindow(position)
        val density = root.resources.displayMetrics.density
        assertEquals("Back surface must be measured before checking title spacing", 48 * density, glass.backBounds.width, 0.5f)
        assertEquals("Compact title must clear the full back circle by 8dp", 8 * density,
            position[0] - glass.backBounds.right, 0.5f)
    }

    @Test fun backArrowUsesTheDynamicAccent() {
        val back = root.toolbar.children.filterIsInstance<ImageButton>().first {
            it.drawable === root.toolbar.navigationIcon
        }
        assertEquals(root.context.getColor(R.color.settings_accent), back.imageTintList?.defaultColor)
    }

    @Test fun compactAndExpandedTitlesUseTheDynamicAccentThroughCollapse() {
        val expected = root.context.getColor(R.color.settings_accent) and 0x00ffffff
        val titles = root.appBarLayout.descendants.filterIsInstance<TextView>()
            .filter { it.text.toString() == "设置" }.toList()
        assertTrue("Both native title sizes must be present", titles.size >= 2)
        for (expanded in listOf(false, true, false)) {
            root.setExpanded(expanded, false)
            layoutWindow()
            for (title in titles) {
                assertEquals(expected, title.currentTextColor and 0x00ffffff)
            }
        }
    }

    @Test fun initialRowsUseTheRequestedHorizontalCardInsets() {
        val row = requireNotNull(list.getChildAt(0))
        assertEquals(list.paddingLeft, row.left)
        assertEquals(list.width - list.paddingRight, row.right)
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun cardsTouchTheVisibleScrollbarAndHeaderFollowsTheirEdge() {
        val padding = Rect()
        val nativeThumb = requireNotNull(AppCompatResources.getDrawable(
            list.context, androidx.appcompat.R.drawable.sesl_scrollbar_handle_light,
        ))
        nativeThumb.getPadding(padding)
        assertTrue("The native image has transparent side space", padding.left > 0)
        val inset = list.verticalScrollbarWidth - padding.left
        assertEquals(inset, list.paddingLeft)
        assertEquals(inset, list.paddingRight)
        assertEquals(inset, list.getChildAt(0).left)
        assertEquals(list.width - inset, list.getChildAt(0).right)
        val listPosition = IntArray(2)
        list.getLocationInWindow(listPosition)
        assertEquals((listPosition[0] + inset).toFloat(), glass.backBounds.left, 0.5f)
        val title = root.toolbar.children.filterIsInstance<TextView>().first { it.text == "设置" }
        val titlePosition = IntArray(2)
        title.getLocationInWindow(titlePosition)
        assertEquals(8 * root.resources.displayMetrics.density, titlePosition[0] - glass.backBounds.right, 0.5f)
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun scrollbarUsesTheDynamicAccentWhenRendered() {
        val thumb = requireNotNull(list.verticalScrollbarThumbDrawable)
        val width = thumb.intrinsicWidth
        val thumbHeight = 60
        val bitmap = Bitmap.createBitmap(width, list.height, Bitmap.Config.ARGB_8888)
        try {
            thumb.setBounds(0, 0, width, thumbHeight)
            thumb.draw(Canvas(bitmap))
            assertEquals("The thumb must start hidden", 0, Color.alpha(bitmap.getPixel(width / 2, list.paddingTop + 15)))
            list.scrollBy(0, 40)
            thumb.draw(Canvas(bitmap))
            assertEquals("Restoring a position must stay hidden", 0, Color.alpha(bitmap.getPixel(width / 2, list.paddingTop + 15)))
            dragSettingsList()
            thumb.alpha = 255
            thumb.setBounds(0, 0, width, thumbHeight)
            thumb.draw(Canvas(bitmap))
            val center = width / 2
            val halfThumb = list.resources.getDimensionPixelSize(R.dimen.settings_scrollbar_thumb_length) / 2
            val accent = list.context.getColor(R.color.settings_accent) and 0x00ffffff
            assertEquals(0, Color.alpha(bitmap.getPixel(center, list.paddingTop - 1)))
            assertEquals(accent, bitmap.getPixel(center, list.paddingTop + halfThumb) and 0x00ffffff)
            bitmap.eraseColor(Color.TRANSPARENT)
            thumb.setBounds(0, list.height - thumbHeight, width, list.height)
            thumb.draw(Canvas(bitmap))
            assertEquals(accent, bitmap.getPixel(center, list.height - list.paddingBottom - halfThumb) and 0x00ffffff)
            assertEquals(0, Color.alpha(bitmap.getPixel(center, list.height - list.paddingBottom)))
            assertTrue(list.isScrollbarFadingEnabled)
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun settingsThumbKeepsItsLengthAndDragsOnTheFirstMove() {
        dragSettingsList()
        list.scrollBy(0, -list.computeVerticalScrollRange())
        val wrapper = requireNotNull(list.verticalScrollbarThumbDrawable) as DrawableWrapper
        val thumb = requireNotNull(wrapper.drawable)
        val bitmap = Bitmap.createBitmap(list.width, list.height, Bitmap.Config.ARGB_8888)
        val width = list.verticalScrollbarWidth
        val canvas = Canvas(bitmap)
        try {
            wrapper.alpha = 255
            wrapper.setBounds(list.width - width, 0, list.width, 60)
            wrapper.draw(canvas)
            val normal = Rect(thumb.bounds)
            val expected = list.resources.getDimensionPixelSize(R.dimen.settings_scrollbar_thumb_length)
            assertEquals(expected, normal.height())

            var started = SystemClock.uptimeMillis()
            fun touch(action: Int, y: Float) {
                val event = MotionEvent.obtain(started, SystemClock.uptimeMillis(), action, normal.exactCenterX(), y, 0)
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                try { list.dispatchTouchEvent(event) } finally { event.recycle() }
            }
            val center = normal.exactCenterY()
            val destination = (list.height - list.paddingBottom).toFloat()
            touch(MotionEvent.ACTION_DOWN, center)
            assertEquals(ScrollbarGripFeedback, shadowOf(list).lastHapticFeedbackPerformed())
            assertFalse(list.canScrollVertically(-1))
            assertTrue(list.canScrollVertically(1))
            shadowOf(Looper.getMainLooper()).idleFor(160L, TimeUnit.MILLISECONDS)
            bitmap.eraseColor(Color.TRANSPARENT)
            wrapper.draw(canvas)
            val outset = list.resources.getDimensionPixelSize(R.dimen.settings_scrollbar_grab_outset)
            val paintedWidth = (0 until bitmap.width).count { x -> Color.alpha(bitmap.getPixel(x, normal.centerY())) >= 128 }
            assertEquals(list.resources.getDimension(R.dimen.settings_scrollbar_grab_width), paintedWidth.toFloat(), 1f)
            assertEquals(255, Color.alpha(bitmap.getPixel(normal.centerX(), normal.top - outset + 1)))
            assertEquals(255, Color.alpha(bitmap.getPixel(normal.centerX(), normal.bottom + outset - 2)))
            touch(MotionEvent.ACTION_UP, center)
            assertFalse(list.canScrollVertically(-1))

            wrapper.draw(canvas)
            started = SystemClock.uptimeMillis()
            touch(MotionEvent.ACTION_DOWN, center)
            touch(MotionEvent.ACTION_MOVE, destination)
            touch(MotionEvent.ACTION_UP, destination)
            assertFalse(list.canScrollVertically(1))
            assertTrue(list.isScrollbarFadingEnabled)
        } finally {
            bitmap.recycle()
        }
    }

    private fun dragSettingsList() {
        val time = SystemClock.uptimeMillis()
        fun touch(action: Int, y: Float, dt: Long) {
            val event = MotionEvent.obtain(time, time + dt, action, list.width / 2f, y, 0)
            try { list.dispatchTouchEvent(event) } finally { event.recycle() }
        }
        val startY = list.height * 0.7f
        touch(MotionEvent.ACTION_DOWN, startY, 0)
        touch(MotionEvent.ACTION_MOVE, startY - 80f, 80)
        touch(MotionEvent.ACTION_MOVE, startY - 150f, 160)
        touch(MotionEvent.ACTION_CANCEL, startY - 150f, 200)
    }

    @Test fun measuringScrollbarRestoresItsBoundsAndFadeAlpha() {
        val thumb = requireNotNull(list.verticalScrollbarThumbDrawable)
        val bounds = Rect(3, 5, 27, 85)
        thumb.bounds = bounds
        thumb.alpha = 32
        val inset = list.applySettingsScrollbarStyle(root.context.getColor(R.color.settings_accent))
        val nativeThumb = requireNotNull(AppCompatResources.getDrawable(
            list.context, androidx.appcompat.R.drawable.sesl_scrollbar_handle_light,
        ))
        val padding = Rect()
        nativeThumb.getPadding(padding)
        assertEquals(list.verticalScrollbarWidth - padding.left, inset)
        assertEquals(bounds, thumb.bounds)
        assertEquals(32, thumb.alpha)
    }

    @Test fun smallDownwardDragsExpandWithoutIntroducingListScroll() {
        // Start from the correct anchor so this tests expansion independently of first layout.
        (list.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(0, 0)
        layoutWindow()
        assertTrue(list.startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH))
        repeat(6) {
            val consumed = IntArray(2)
            list.dispatchNestedScroll(0, 0, 0, -12, null, ViewCompat.TYPE_TOUCH, consumed)
            assertEquals(-12, consumed[1])
            layoutWindow()
            assertFirstRowFollowsHeader()
        }
        list.stopNestedScroll(ViewCompat.TYPE_TOUCH)
    }

    @Test fun listReturningToTheTopOnlyExpandsOnAFreshTouchScroll() {
        val initial = headerBottom()
        list.scrollBy(0, 240)
        assertTrue(list.canScrollVertically(-1))
        assertTrue(list.startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH))

        list.scrollBy(0, -240)
        assertFalse(list.canScrollVertically(-1))
        val consumed = IntArray(2)
        list.dispatchNestedScroll(0, -240, 0, -72, null, ViewCompat.TYPE_TOUCH, consumed)
        assertEquals(0, consumed[1])
        list.stopNestedScroll(ViewCompat.TYPE_TOUCH)
        layoutWindow()
        assertEquals(initial, headerBottom())

        assertTrue(list.startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_NON_TOUCH))
        list.dispatchNestedScroll(0, 0, 0, -72, null, ViewCompat.TYPE_NON_TOUCH, consumed)
        assertEquals(0, consumed[1])
        list.stopNestedScroll(ViewCompat.TYPE_NON_TOUCH)
        layoutWindow()
        assertEquals(initial, headerBottom())

        assertTrue(list.startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH))
        list.dispatchNestedScroll(0, 0, 0, -72, null, ViewCompat.TYPE_TOUCH, consumed)
        assertEquals(-72, consumed[1])
        list.stopNestedScroll(ViewCompat.TYPE_TOUCH)
        layoutWindow()
        assertTrue(headerBottom() > initial)
    }

    @Test fun expandingAndPushingUpRestoresTheEntryPosition() {
        val initialBottom = headerBottom()
        root.setExpanded(true, false)
        layoutWindow()
        assertEquals(0, root.appBarLayout.top)
        assertFirstRowFollowsHeader()

        assertTrue(list.startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH))
        var remaining = root.appBarLayout.totalScrollRange
        while (remaining > 0) {
            val distance = minOf(12, remaining)
            val consumed = IntArray(2)
            list.dispatchNestedPreScroll(0, distance, consumed, null, ViewCompat.TYPE_TOUCH)
            assertEquals(distance, consumed[1])
            remaining -= distance
            layoutWindow()
            assertFirstRowFollowsHeader()
        }
        list.stopNestedScroll(ViewCompat.TYPE_TOUCH)
        assertEquals(initialBottom, firstRowTop())
        assertEquals(0f, glass.pillFraction, 0f)
    }

    @Test fun compactTitleFadesInTheFirstTwelveDpAndBackSurfaceKeepsItsOwnProgress() {
        val title = root.toolbar.children.filterIsInstance<TextView>().single { it.text == "设置" }
        val fadeDistance = root.resources.getDimensionPixelSize(R.dimen.settings_compact_title_fade_distance)
        assertEquals(255, Color.alpha(title.currentTextColor))

        list.scrollBy(0, fadeDistance / 2)
        layoutWindow()
        assertTrue(Color.alpha(title.currentTextColor) in 1..254)
        val startingSurface = glass.pillFraction

        list.scrollBy(0, fadeDistance)
        layoutWindow()
        assertEquals(0, Color.alpha(title.currentTextColor))
        assertTrue(glass.pillFraction > startingSurface && glass.pillFraction < 1f)

        list.scrollBy(0, -(fadeDistance + fadeDistance / 2))
        layoutWindow()
        assertEquals(255, Color.alpha(title.currentTextColor))
        assertEquals(0f, glass.pillFraction, 0f)
    }

    @Test fun rebindingDoesNotAccumulateHeaderOrBottomInsets() {
        val topPadding = list.paddingTop
        val bottomPadding = list.paddingBottom
        binding.close()
        binding = layout.attach(list, glass, list::setPadding)
        layoutWindow()
        assertEquals(topPadding, list.paddingTop)
        assertEquals(bottomPadding, list.paddingBottom)
        assertFirstRowFollowsHeader()
    }

    @Test fun systemBarInsetsKeepTheFirstRowBelowTheHeader() {
        ViewCompat.dispatchApplyWindowInsets(root, WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, 28, 0, 24))
            .build())
        layoutWindow()
        assertFirstRowFollowsHeader()
        assertEquals(0f, glass.pillFraction, 0f)
    }

    @Test fun scrolledRowsStayInPlaceDuringAnUnchangedHeaderLayout() {
        list.scrollBy(0, 240)
        val row = requireNotNull(list.getChildAt(0))
        val position = list.getChildAdapterPosition(row)
        val top = row.top
        layoutWindow()
        assertEquals(position, list.getChildAdapterPosition(list.getChildAt(0)))
        assertEquals(top, list.getChildAt(0).top)
        assertTrue(list.canScrollVertically(-1))
        assertTrue(glass.pillFraction > 0f)
    }

    private fun layoutWindow() {
        val density = root.resources.displayMetrics.density
        val width = (412 * density).toInt()
        val height = (892 * density).toInt()
        repeat(4) {
            root.requestLayout()
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, width, height)
            root.viewTreeObserver.dispatchOnPreDraw()
        }
    }

    private fun headerBottom(): Int {
        val position = IntArray(2)
        root.appBarLayout.getLocationInWindow(position)
        return position[1] + root.appBarLayout.height
    }

    private fun firstRowTop(): Int {
        val position = IntArray(2)
        list.getLocationInWindow(position)
        return position[1] + requireNotNull(list.getChildAt(0)).top
    }

    private fun assertFirstRowFollowsHeader() {
        assertEquals(0, list.getChildAdapterPosition(list.getChildAt(0)))
        assertEquals(headerBottom(), firstRowTop())
        assertFalse("Header motion must leave the list at its content start", list.canScrollVertically(-1))
    }
}
