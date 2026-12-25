package com.local.videolib.ui.settings

import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.app.AlertDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import androidx.core.view.NestedScrollingParent3
import androidx.core.os.bundleOf
import androidx.preference.ListPreference
import androidx.preference.ListPreferenceDialogFragmentCompat
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceCategory
import androidx.preference.Preference
import androidx.appcompat.util.SeslRoundedCorner.ROUNDED_CORNER_ALL
import androidx.appcompat.util.SeslRoundedCorner.ROUNDED_CORNER_NONE
import com.local.videolib.R
import com.local.videolib.data.SortOption
import com.local.videolib.ui.components.LibraryPillSurface
import com.local.videolib.ui.components.useOneUiDialogGlass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.roundToInt

private const val PreferenceDialogTag = "androidx.preference.PreferenceFragment.DIALOG"

@Stable
internal class SettingsGlassState {
    var pillFraction by mutableFloatStateOf(0f)
    var backBounds by mutableStateOf(Rect.Zero)
    var hasExpandedCover = false
    var coverExpansion by mutableFloatStateOf(0f)
}

/** Native preferences share an activity-level edge overlay and retain native nested scrolling. */
abstract class OneUiGlassPreferenceFragment :
    PreferenceFragmentCompat(), PreferenceFragmentCompat.OnPreferenceDisplayDialogCallback {
    private var binding: AutoCloseable? = null

    override fun onPreferenceDisplayDialog(caller: PreferenceFragmentCompat, preference: Preference): Boolean {
        if (caller !== this || preference !is ListPreference) return false
        val fragmentManager = parentFragmentManager
        if (fragmentManager.findFragmentByTag(PreferenceDialogTag) == null) {
            val dialog = OneUiListPreferenceDialogFragment.forPreference(preference.key)
            @Suppress("DEPRECATION")
            dialog.setTargetFragment(this, 0)
            dialog.show(fragmentManager, PreferenceDialogTag)
        }
        return true
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val preferences = requireNotNull(super.onCreateView(inflater, container, savedInstanceState))
        val canvas = ContextCompat.getColor(requireContext(), R.color.settings_canvas)
        preferences.background = null
        // Empty viewport space belongs to the page canvas.
        listView.setBackgroundColor(canvas)
        // SESL caches the bottom fill before header-driven row offsets and can cover options.
        // The list background already paints the space below the last card.
        listView.seslSetFillBottomEnabled(false)
        listView.seslSetFillBottomColor(canvas)
        // SESL draws a separate fixed viewport mask above its per-row card corners.
        mListRoundedCorner?.apply {
            roundedCorners = ROUNDED_CORNER_NONE
            setRoundedCornerColor(ROUNDED_CORNER_ALL, android.graphics.Color.TRANSPARENT)
        }
        val cardRows = ArrayList<Preference>()
        for (sectionIndex in 0 until preferenceScreen.preferenceCount) {
            val section = preferenceScreen.getPreference(sectionIndex) as? PreferenceCategory ?: continue
            section.seslSetSubheaderRoundedBackground(ROUNDED_CORNER_NONE)
            for (rowIndex in 0 until section.preferenceCount) {
                val row = section.getPreference(rowIndex)
                row.seslSetRoundedBg(
                    SettingsGlassGeometry.sectionRowCorners(rowIndex, section.preferenceCount),
                )
                cardRows += row
            }
        }
        listView.addItemDecoration(SettingsCardBackground(
            ContextCompat.getColor(requireContext(), R.color.settings_card_surface), cardRows,
        ))
        val activity = requireActivity() as OneUiSettingsActivity
        binding = activity.attachPreferences(listView, ::setPadding)
        val settingsContainer = activity.findViewById<View>(R.id.settings_container)
        val preferenceHost = SettingsPreferenceHost(preferences, settingsContainer)
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AndroidView(
                    factory = { preferenceHost },
                    modifier = Modifier.fillMaxSize().hazeSource(activity.hazeState),
                )
            }
        }
    }

    override fun onDestroyView() {
        binding?.close()
        binding = null
        super.onDestroyView()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView.seslSetLastRoundedCorner(false)
    }
}

// AndroidView captures native nesting but its Compose relay does not forward a slow touch's stop event.
private class SettingsPreferenceHost(content: View, private val settingsContainer: View) :
    FrameLayout(content.context), NestedScrollingParent3 {
    private val coordinator = settingsContainer.parent as CoordinatorLayout

    init {
        addView(content, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    override fun onStartNestedScroll(child: View, target: View, axes: Int, type: Int): Boolean =
        coordinator.onStartNestedScroll(settingsContainer, target, axes, type)

    override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) =
        coordinator.onNestedScrollAccepted(settingsContainer, target, axes, type)

    override fun onNestedPreScroll(target: View, dx: Int, dy: Int, consumed: IntArray, type: Int) =
        coordinator.onNestedPreScroll(target, dx, dy, consumed, type)

    override fun onNestedScroll(
        target: View, dxConsumed: Int, dyConsumed: Int, dxUnconsumed: Int, dyUnconsumed: Int, type: Int,
    ) = coordinator.onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, type)

    override fun onNestedScroll(
        target: View, dxConsumed: Int, dyConsumed: Int, dxUnconsumed: Int, dyUnconsumed: Int,
        type: Int, consumed: IntArray,
    ) = coordinator.onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, type, consumed)

    override fun onNestedPreFling(target: View, velocityX: Float, velocityY: Float): Boolean =
        coordinator.onNestedPreFling(target, velocityX, velocityY)

    override fun onNestedFling(target: View, velocityX: Float, velocityY: Float, consumed: Boolean): Boolean =
        coordinator.onNestedFling(target, velocityX, velocityY, consumed)

    override fun onStopNestedScroll(target: View, type: Int) = coordinator.onStopNestedScroll(target, type)
}

class OneUiListPreferenceDialogFragment : ListPreferenceDialogFragmentCompat() {
    override fun onCreateDialog(savedInstanceState: Bundle?): AlertDialog {
        if (arguments?.getString(ARG_KEY) == "sort") {
            val sort = preference as ListPreference
            return createSortChoiceDialog(requireContext(), SortOption.valueOf(sort.value)) { option ->
                if (sort.callChangeListener(option.name)) sort.value = option.name
            }
        }
        return (super.onCreateDialog(savedInstanceState) as AlertDialog).apply { useOneUiDialogGlass() }
    }

    companion object {
        internal fun forPreference(key: String) = OneUiListPreferenceDialogFragment().apply {
            arguments = bundleOf(ARG_KEY to key)
        }
    }
}

@Composable
internal fun OneUiSettingsOverlay(
    canvas: Color,
    state: SettingsGlassState,
    hazeState: HazeState,
) {
    val density = LocalDensity.current
    val feather = dimensionResource(R.dimen.settings_edge_fog_feather)
    val top = with(density) {
        SettingsGlassGeometry.edgeExtent(WindowInsets.statusBars.getTop(this), feather.roundToPx()).toDp()
    }
    val bottom = with(density) {
        SettingsGlassGeometry.edgeExtent(WindowInsets.navigationBars.getBottom(this), feather.roundToPx()).toDp()
    }
    var origin by androidx.compose.runtime.remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize()
        .onGloballyPositioned { origin = it.positionInWindow() }) {
        if (top > 0.dp) {
            val cover = state.coverExpansion
            SettingsEdgeFog(
                lerp(canvas, Color.Black, cover), true,
                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(top),
                strength = 1f - 0.5f * cover,
            )
        }
        if (bottom > 0.dp) {
            SettingsEdgeFog(canvas, false, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottom))
        }
        if (state.backBounds.width > 0f && state.pillFraction > 0f) {
            val center = state.backBounds.center - origin
            val diameter = with(density) { minOf(state.backBounds.width, state.backBounds.height).toDp() }
            Box(
                Modifier.offset {
                    val radius = with(density) { diameter.toPx() / 2f }
                    IntOffset((center.x - radius).roundToInt(), (center.y - radius).roundToInt())
                }.size(diameter),
            ) {
                LibraryPillSurface(hazeState, CircleShape, Modifier.fillMaxSize(),
                    shadowElevation = 0.dp, opacity = state.pillFraction) {}
            }
        }
    }
}

@Composable
private fun SettingsEdgeFog(canvas: Color, top: Boolean, modifier: Modifier = Modifier, strength: Float = 1f) {
    val brush = androidx.compose.runtime.remember(canvas, top, strength) {
        if (top) Brush.verticalGradient(
            0f to canvas.copy(alpha = 0.94f * strength),
            (1f / 6f) to canvas.copy(alpha = 0.84f * strength),
            (2f / 6f) to canvas.copy(alpha = 0.74f * strength),
            0.5f to canvas.copy(alpha = 0.64f * strength),
            (4f / 6f) to canvas.copy(alpha = 0.44f * strength),
            (5f / 6f) to canvas.copy(alpha = 0.24f * strength),
            1f to canvas.copy(alpha = 0f),
        ) else Brush.verticalGradient(
            0f to canvas.copy(alpha = 0f),
            (1f / 6f) to canvas.copy(alpha = 0.24f),
            (2f / 6f) to canvas.copy(alpha = 0.44f),
            0.5f to canvas.copy(alpha = 0.64f),
            (4f / 6f) to canvas.copy(alpha = 0.74f),
            (5f / 6f) to canvas.copy(alpha = 0.84f),
            1f to canvas.copy(alpha = 0.98f),
        )
    }
    Box(modifier.clipToBounds().background(brush))
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO, widthDp = 412, heightDp = 892)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 412, heightDp = 892)
@Composable
private fun SettingsGlassPreview() {
    val haze = rememberHazeState()
    val canvas = colorResource(R.color.settings_canvas)
    val density = LocalDensity.current
    val glass = androidx.compose.runtime.remember {
        SettingsGlassState().apply {
            pillFraction = 1f
            backBounds = with(density) { Rect(12.dp.toPx(), 28.dp.toPx(), 60.dp.toPx(), 76.dp.toPx()) }
        }
    }
    MaterialTheme {
        Box(Modifier.fillMaxSize().background(canvas)) {
            Column(Modifier.fillMaxSize().hazeSource(haze).padding(horizontal = 20.dp, vertical = 72.dp)) {
                Text("媒体库", color = if (isSystemInDarkTheme()) Color.White else Color.Black)
                Text("视图模式 · 三列", color = if (isSystemInDarkTheme()) Color.White else Color.Black)
            }
            OneUiSettingsOverlay(canvas, glass, haze)
        }
    }
}
