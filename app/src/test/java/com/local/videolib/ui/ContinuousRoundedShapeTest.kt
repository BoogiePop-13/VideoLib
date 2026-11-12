package com.local.videolib.ui.components

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class ContinuousRoundedShapeTest {
    @Test fun straightContactBuildsCurvatureGradually() {
        val transition = continuousCornerTransition(18f)
        val radius = 28f
        val extension = continuousStraightExtension(transition, radius, 176f) / radius
        val initialHandleLength = transition.first.x + extension
        val curvatureGrowth = 2f * transition.end.y /
            (9f * initialHandleLength * initialHandleLength * initialHandleLength)
        assertTrue("Straight-contact curvature growth was $curvatureGrowth", curvatureGrowth < 60f)
    }

    @Test fun circularPartsKeepTheirRoundness() {
        for (angle in listOf(0.25f, 1f, 3f, 9f, 18f)) {
            val transition = continuousCornerTransition(angle)
            for (edgeLength in listOf(0f, 0.01f, 1f, 176f)) {
                val start = Offset(-continuousStraightExtension(transition, 28f, edgeLength) / 28f, 0f)
                for (step in 0..100) {
                    val point = cubicPoint(start, transition, step / 100f)
                    val radialDistance = sqrt(point.x * point.x + (point.y - 1f) * (point.y - 1f))
                    assertEquals(1f, radialDistance, 0.001f)
                }
            }
        }
    }

    @Test fun straightEdgesMeetCornersWithZeroCurvature() {
        val transition = continuousCornerTransition(18f)
        val start = Offset(-continuousStraightExtension(transition, 28f, 176f) / 28f, 0f)
        assertEquals(0f, curvature((transition.first - start) * 3f,
            (transition.second - transition.first * 2f + start) * 6f), 0f)
    }

    @Test fun fullTransitionLimitsCurvatureOvershoot() {
        val transition = continuousCornerTransition(18f)
        val start = Offset(-continuousStraightExtension(transition, 28f, 176f) / 28f, 0f)
        for (step in 0..100) {
            val t = step / 100f
            val u = 1f - t
            val velocity = (transition.first - start) * (3f * u * u) +
                (transition.second - transition.first) * (6f * u * t) +
                (transition.end - transition.second) * (3f * t * t)
            val acceleration = (transition.second - transition.first * 2f + start) * (6f * u) +
                (transition.end - transition.second * 2f + transition.first) * (6f * t)
            assertTrue(curvature(velocity, acceleration) <= 1.05f)
        }
    }

    @Test fun straightExtensionStaysNearTheJunction() {
        val transition = continuousCornerTransition(18f)
        assertEquals(0.887f, continuousStraightExtension(transition, 28f, 176f), 0.001f)
    }

    @Test fun straightExtensionRequiresRadiusAndStraightEdge() {
        val transition = continuousCornerTransition(18f)
        assertEquals(0f, continuousStraightExtension(transition, 0f, 176f), 0f)
        assertEquals(0f, continuousStraightExtension(transition, 28f, 0f), 0f)
        assertEquals(0f, continuousStraightExtension(transition, -1f, 176f), 0f)
        assertEquals(0f, continuousStraightExtension(transition, 28f, -1f), 0f)
    }

    @Test fun neighboringExtensionsFitWithoutReversingTheStraightEdge() {
        for (edge in listOf(0f, 0.01f, 1f, 8f, 176f)) {
            for (radius in listOf(0f, 3f, 14f, 28f, 32f)) {
                for (adjacent in listOf(0f, 3f, 14f, 28f, 32f)) {
                    val first = continuousStraightExtension(
                        continuousCornerTransition(continuousTransitionAngle(edge, radius, adjacent)), radius, edge)
                    val second = continuousStraightExtension(
                        continuousCornerTransition(continuousTransitionAngle(edge, adjacent, radius)), adjacent, edge)
                    assertTrue(first in 0f..edge / 2f)
                    assertTrue(second in 0f..edge / 2f)
                    assertTrue(first + second <= edge)
                }
            }
        }
    }

    @Test fun transitionJoinsTheCircleWithItsExactCurvature() {
        for (angle in listOf(0.25f, 1f, 3f, 9f, 18f)) {
            val transition = continuousCornerTransition(angle)
            val velocity = (transition.end - transition.second) * 3f
            val acceleration = (transition.end - transition.second * 2f + transition.first) * 6f
            assertEquals(1f, curvature(velocity, acceleration), 0.001f)
        }
    }

    @Test fun transitionEndsOnTheCircleWithItsTangentDirection() {
        val transition = continuousCornerTransition(18f)
        val end = transition.end
        assertEquals(1f, end.x * end.x + (end.y - 1f) * (end.y - 1f), 0.00001f)
        val velocity = end - transition.second
        val circleTangent = Offset(1f - end.y, end.x)
        assertEquals(0f, velocity.x * circleTangent.y - velocity.y * circleTangent.x, 0.00001f)
    }

    @Test fun smoothControlsStayOrderedInsideTheirCornerBounds() {
        val transition = continuousCornerTransition(18f)
        val start = Offset(-continuousStraightExtension(transition, 28f, 176f) / 28f, 0f)
        val points = listOf(start, transition.first, transition.second, transition.end)
        points.zipWithNext().forEach { (a, b) ->
            assertTrue(b.x >= a.x && b.y >= a.y)
            assertTrue(b.x in 0f..1f && b.y in 0f..1f)
        }
    }

    @Test fun pillTipsContinueAroundTheirOriginalCircle() {
        for (radius in listOf(3f, 14f, 22f, 28f, 32f)) {
            assertEquals(0f, continuousTransitionAngle(0f, radius), 0f)
        }
    }

    @Test fun transitionsStayWithinEighteenDegreesOfTheLine() {
        assertEquals(18f, continuousTransitionAngle(200f, 28f), 0f)
        assertEquals(18f, continuousTransitionAngle(200f, 28f, smoothing = 2f), 0f)
        assertEquals(0f, continuousTransitionAngle(200f, 28f, smoothing = -1f), 0f)
    }

    @Test fun shortStraightEdgesGraduallyIntroduceTheTransition() {
        assertEquals(0f, continuousTransitionAngle(0f, 28f), 0f)
        assertEquals(9f, continuousTransitionAngle(14f, 28f), 0f)
        assertEquals(18f, continuousTransitionAngle(28f, 28f), 0f)
    }

    @Test fun circleToMenuMorphGraduallyIntroducesOnlyTheLocalTransition() {
        for (step in 0..10) {
            val progress = step / 10f
            assertEquals(18f * progress, continuousTransitionAngle(100f, 28f, smoothing = progress), 0.00001f)
        }
    }

    @Test fun unequalNeighboringCornersReceiveAGentleJoin() {
        assertTrue(continuousTransitionAngle(0f, 28f, adjacentRadius = 14f) > 0f)
    }

    @Test fun zeroRadiusAndZeroAngleHaveNoTransitionExtent() {
        assertEquals(0f, continuousTransitionAngle(100f, 0f), 0f)
        val transition = continuousCornerTransition(0f)
        assertPoint(Offset.Zero, transition.first)
        assertPoint(Offset.Zero, transition.second)
        assertPoint(Offset.Zero, transition.end)
        assertEquals(0f, continuousStraightExtension(transition, 28f, 176f), 0f)
    }

    @Test fun oversizedUniformCornersFitTheShortSide() {
        val radii = continuousCornerRadii(Size(232f, 56f), 100f, 100f, 100f, 100f)
        assertEquals(ContinuousCornerRadii(28f, 28f, 28f, 28f), radii)
    }

    @Test fun asymmetricCornersScaleTogetherWithoutOverlapping() {
        val radii = continuousCornerRadii(Size(60f, 30f), 40f, 20f, 15f, 0f)
        assertEquals(ContinuousCornerRadii(30f, 15f, 11.25f, 0f), radii)
        assertTrue(radii.topLeft + radii.bottomLeft <= 30f)
        assertTrue(radii.topRight + radii.bottomRight <= 30f)
    }

    @Test fun emptyBoundsHaveZeroCornerExtent() {
        assertEquals(ContinuousCornerRadii(0f, 0f, 0f, 0f),
            continuousCornerRadii(Size.Zero, 20f, 20f, 20f, 20f))
    }

    @Test fun squarePillControlsUseGeometricCircles() {
        val outline = ContinuousPillShape.createOutline(Size(44f, 44f), LayoutDirection.Ltr, Density(1f))
        assertTrue(outline is Outline.Rounded)
        assertEquals(22f, (outline as Outline.Rounded).roundRect.topLeftCornerRadius.x, 0f)
    }

    @Test fun themeCornerCopiesKeepTheirResolvedSizes() {
        val original = ContinuousRoundedShape(28.dp)
        val copy = original.copy(topStart = CornerSize(4.dp))
        assertEquals(4f, copy.topStart.toPx(Size(120f, 80f), Density(1f)), 0f)
        assertEquals(28f, copy.bottomEnd.toPx(Size(120f, 80f), Density(1f)), 0f)
        assertEquals(ContinuousRoundedShape(28.dp), original.copy())
    }

    private fun assertPoint(expected: Offset, actual: Offset) {
        assertEquals(expected.x, actual.x, 0.00001f)
        assertEquals(expected.y, actual.y, 0.00001f)
    }

    private fun curvature(velocity: Offset, acceleration: Offset): Float {
        val speedSquared = velocity.x * velocity.x + velocity.y * velocity.y
        return abs(velocity.x * acceleration.y - velocity.y * acceleration.x) / (speedSquared * sqrt(speedSquared))
    }

    private fun cubicPoint(start: Offset, transition: CornerTransition, t: Float): Offset {
        val u = 1f - t
        return start * (u * u * u) + transition.first * (3f * u * u * t) +
            transition.second * (3f * u * t * t) + transition.end * (t * t * t)
    }
}
