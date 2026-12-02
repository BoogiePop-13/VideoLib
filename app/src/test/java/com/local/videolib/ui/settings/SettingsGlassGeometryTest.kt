package com.local.videolib.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsGlassGeometryTest {
    @Test fun viewportIncludesSpaceBehindStatusBar() {
        assertEquals(892, SettingsGlassGeometry.viewportExtent(864, 28, 0))
    }

    @Test fun viewportIncludesBothSideInsetsInLandscape() {
        assertEquals(892, SettingsGlassGeometry.viewportExtent(852, 28, 12))
    }

    @Test fun viewportWithoutInsetsKeepsItsFullExtent() {
        assertEquals(412, SettingsGlassGeometry.viewportExtent(412, 0, 0))
    }

    @Test fun topEdgeFollowsActualStatusBar() {
        assertEquals(36, SettingsGlassGeometry.edgeExtent(24, 12))
    }

    @Test fun bottomEdgeFollowsActualGestureArea() {
        assertEquals(28, SettingsGlassGeometry.edgeExtent(16, 12))
    }

    @Test fun hiddenSystemBarHasNoBlurZone() {
        assertEquals(0, SettingsGlassGeometry.edgeExtent(0, 12))
    }

    @Test fun largerInsetsKeepOnlyTheirFeatherMargin() {
        assertEquals(60, SettingsGlassGeometry.edgeExtent(48, 12))
    }

    @Test fun collapseFollowsNativeOffsetAndRange() {
        assertEquals(0f, SettingsGlassGeometry.collapseProgress(0, 200), 0f)
        assertEquals(0.5f, SettingsGlassGeometry.collapseProgress(-100, 200), 0f)
        assertEquals(1f, SettingsGlassGeometry.collapseProgress(-200, 200), 0f)
        assertEquals(0f, SettingsGlassGeometry.collapseProgress(20, 200), 0f)
        assertEquals(1f, SettingsGlassGeometry.collapseProgress(-300, 200), 0f)
    }

    @Test fun compactWindowWithoutExpandRangeUsesContentOverlap() {
        assertEquals(1f, SettingsGlassGeometry.collapseProgress(0, 0), 0f)
    }

    @Test fun compactHeaderAtTopKeepsItsTitleAndBareArrow() {
        assertEquals(0f, SettingsGlassGeometry.headerOverlapProgress(24f, 96f, 96f), 0f)
        assertEquals(0f, SettingsGlassGeometry.headerOverlapProgress(24f, 96f, 110f), 0f)
    }

    @Test fun headerHalfCoveredByContentHasHalfFeedback() {
        assertEquals(0.5f, SettingsGlassGeometry.headerOverlapProgress(24f, 96f, 60f), 0f)
    }

    @Test fun deeplyScrolledContentKeepsFloatingSurfaceFullyVisible() {
        assertEquals(1f, SettingsGlassGeometry.headerOverlapProgress(24f, 96f, -100f), 0f)
    }

    @Test fun landscapeFeedbackFollowsItsShorterToolbar() {
        assertEquals(0.5f, SettingsGlassGeometry.headerOverlapProgress(0f, 56f, 28f), 0f)
    }

    @Test fun unmeasuredHeaderDoesNotStartAnOverlayTransition() {
        assertEquals(0f, SettingsGlassGeometry.headerOverlapProgress(0f, 0f, -10f), 0f)
    }

    @Test fun expandedHeaderKeepsItsNativeTitleTransition() {
        val collapse = SettingsGlassGeometry.collapseProgress(0, 200)
        val overlap = SettingsGlassGeometry.headerOverlapProgress(24f, 96f, 0f)
        assertEquals(0f, collapse * overlap, 0f)
    }

    @Test fun backButtonMovesToTheCardEdge() {
        assertEquals(6f, SettingsGlassGeometry.alignedBackTranslation(0f, 4, 10), 0f)
    }

    @Test fun repeatedAlignmentKeepsTheSamePosition() {
        assertEquals(6f, SettingsGlassGeometry.alignedBackTranslation(6f, 10, 10), 0f)
    }

    @Test fun backButtonFollowsChangedWindowInsets() {
        assertEquals(36f, SettingsGlassGeometry.alignedBackTranslation(6f, 10, 40), 0f)
    }

    @Test fun firstSectionRowHasTopCorners() {
        assertEquals(3, SettingsGlassGeometry.sectionRowCorners(0, 4))
    }

    @Test fun middleSectionRowHasStraightEdges() {
        assertEquals(0, SettingsGlassGeometry.sectionRowCorners(1, 4))
    }

    @Test fun lastSectionRowClosesBothBottomCorners() {
        assertEquals(12, SettingsGlassGeometry.sectionRowCorners(3, 4))
    }

    @Test fun singleRowSectionHasAllFourCorners() {
        assertEquals(15, SettingsGlassGeometry.sectionRowCorners(0, 1))
    }
}
