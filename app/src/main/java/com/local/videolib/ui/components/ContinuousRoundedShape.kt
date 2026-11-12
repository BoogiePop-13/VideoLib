package com.local.videolib.ui.components

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.tan

/** A short tangent transition from a straight edge onto a unit-radius circle. */
internal data class CornerTransition(
    val first: Offset,
    val second: Offset,
    val end: Offset,
)

private const val MaximumTransitionAngle = 18f
private const val StraightExtensionRatio = 0.2f
private val FullCornerTransition = calculateCornerTransition(MaximumTransitionAngle)

private fun calculateCornerTransition(angleDegrees: Float): CornerTransition {
    val halfAngleTangent = tan(angleDegrees * PI / 360.0)
    val tangentSquared = halfAngleTangent * halfAngleTangent
    // These controls give zero curvature at the line and 1/r at the circular arc.
    return CornerTransition(
        Offset((halfAngleTangent * (1.0 - 3.0 * tangentSquared) / 4.0).toFloat(), 0f),
        Offset(halfAngleTangent.toFloat(), 0f),
        Offset((2.0 * halfAngleTangent / (1.0 + tangentSquared)).toFloat(),
            (2.0 * tangentSquared / (1.0 + tangentSquared)).toFloat()),
    )
}

internal fun continuousCornerTransition(angleDegrees: Float): CornerTransition {
    val angle = angleDegrees.coerceIn(0f, MaximumTransitionAngle)
    return if (angle == MaximumTransitionAngle) FullCornerTransition else calculateCornerTransition(angle)
}

/** Equal-radius arcs at a pill tip continue around the same circle. */
internal fun continuousTransitionAngle(edgeLength: Float, radius: Float,
    adjacentRadius: Float = radius, smoothing: Float = 1f): Float {
    if (radius <= 0f) return 0f
    val extent = maxOf(edgeLength, abs(radius - adjacentRadius))
    return MaximumTransitionAngle * (extent / radius).coerceIn(0f, 1f) * smoothing.coerceIn(0f, 1f)
}

/** Each corner eases into at most half of its adjoining straight edge. */
internal fun continuousStraightExtension(transition: CornerTransition, radius: Float, edgeLength: Float): Float =
    minOf(transition.second.x * radius.coerceAtLeast(0f) * StraightExtensionRatio, edgeLength.coerceAtLeast(0f) / 2f)

internal data class ContinuousCornerRadii(
    val topLeft: Float,
    val topRight: Float,
    val bottomRight: Float,
    val bottomLeft: Float,
)

internal fun continuousCornerRadii(size: Size, topLeft: Float, topRight: Float,
    bottomRight: Float, bottomLeft: Float): ContinuousCornerRadii {
    if (size.width <= 0f || size.height <= 0f) return ContinuousCornerRadii(0f, 0f, 0f, 0f)
    val leftTop = topLeft.coerceAtLeast(0f)
    val rightTop = topRight.coerceAtLeast(0f)
    val rightBottom = bottomRight.coerceAtLeast(0f)
    val leftBottom = bottomLeft.coerceAtLeast(0f)
    val scale = minOf(
        size.width / maxOf(size.width, leftTop + rightTop, leftBottom + rightBottom),
        size.height / maxOf(size.height, leftTop + leftBottom, rightTop + rightBottom),
    )
    return ContinuousCornerRadii(leftTop * scale, rightTop * scale, rightBottom * scale, leftBottom * scale)
}

/** Shared by the glass outline, menu masks, shadows and selection fills. */
internal fun continuousRoundedPath(bounds: Rect, topLeft: Float, topRight: Float = topLeft,
    bottomRight: Float = topLeft, bottomLeft: Float = topLeft, smoothing: Float = 1f): Path {
    val path = Path()
    if (bounds.width <= 0f || bounds.height <= 0f) return path
    val radii = continuousCornerRadii(bounds.size, topLeft, topRight, bottomRight, bottomLeft)
    val topEdge = (bounds.width - radii.topLeft - radii.topRight).coerceAtLeast(0f)
    val rightEdge = (bounds.height - radii.topRight - radii.bottomRight).coerceAtLeast(0f)
    val bottomEdge = (bounds.width - radii.bottomLeft - radii.bottomRight).coerceAtLeast(0f)
    val leftEdge = (bounds.height - radii.topLeft - radii.bottomLeft).coerceAtLeast(0f)
    path.moveTo(bounds.left + radii.topLeft + topEdge / 2f, bounds.top)
    path.addContinuousCorner(Offset(bounds.right - radii.topRight, bounds.top),
        radii.topRight, 0,
        continuousTransitionAngle(topEdge, radii.topRight, radii.topLeft, smoothing),
        continuousTransitionAngle(rightEdge, radii.topRight, radii.bottomRight, smoothing), topEdge, rightEdge)
    path.addContinuousCorner(Offset(bounds.right, bounds.bottom - radii.bottomRight),
        radii.bottomRight, 1,
        continuousTransitionAngle(rightEdge, radii.bottomRight, radii.topRight, smoothing),
        continuousTransitionAngle(bottomEdge, radii.bottomRight, radii.bottomLeft, smoothing), rightEdge, bottomEdge)
    path.addContinuousCorner(Offset(bounds.left + radii.bottomLeft, bounds.bottom),
        radii.bottomLeft, 2,
        continuousTransitionAngle(bottomEdge, radii.bottomLeft, radii.bottomRight, smoothing),
        continuousTransitionAngle(leftEdge, radii.bottomLeft, radii.topLeft, smoothing), bottomEdge, leftEdge)
    path.addContinuousCorner(Offset(bounds.left, bounds.top + radii.topLeft),
        radii.topLeft, 3,
        continuousTransitionAngle(leftEdge, radii.topLeft, radii.bottomLeft, smoothing),
        continuousTransitionAngle(topEdge, radii.topLeft, radii.topRight, smoothing), leftEdge, topEdge)
    path.close()
    return path
}

private val CornerAxes = listOf(Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f), Offset(0f, -1f))

private fun Path.addContinuousCorner(origin: Offset, radius: Float, quarterTurns: Int,
    incomingAngle: Float, outgoingAngle: Float, incomingEdgeLength: Float, outgoingEdgeLength: Float) {
    if (radius <= 0f) {
        lineTo(origin.x, origin.y)
        return
    }
    val axisX = CornerAxes[quarterTurns]
    val axisY = CornerAxes[(quarterTurns + 1) % 4]
    fun position(point: Offset) = origin + (axisX * point.x + axisY * point.y) * radius
    if (incomingAngle > 0f) {
        val transition = continuousCornerTransition(incomingAngle)
        val extension = continuousStraightExtension(transition, radius, incomingEdgeLength) / radius
        val start = position(Offset(-extension, 0f))
        val first = position(transition.first)
        val second = position(transition.second)
        val end = position(transition.end)
        lineTo(start.x, start.y)
        cubicTo(first.x, first.y, second.x, second.y, end.x, end.y)
    } else {
        lineTo(origin.x, origin.y)
    }
    val center = origin + axisY * radius
    arcTo(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius),
        quarterTurns * 90f - 90f + incomingAngle, 90f - incomingAngle - outgoingAngle, false)
    if (outgoingAngle > 0f) {
        val transition = continuousCornerTransition(outgoingAngle)
        val extension = continuousStraightExtension(transition, radius, outgoingEdgeLength) / radius
        val first = position(Offset(1f, 1f - transition.second.x))
        val second = position(Offset(1f, 1f - transition.first.x))
        val end = position(Offset(1f, 1f + extension))
        cubicTo(first.x, first.y, second.x, second.y, end.x, end.y)
    }
}

@Immutable
internal class ContinuousRoundedShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
    private val smoothing: Float = 1f,
    private val circularWhenSquare: Boolean = false,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {
    constructor(corner: CornerSize, smoothing: Float = 1f, circularWhenSquare: Boolean = false) :
        this(corner, corner, corner, corner, smoothing, circularWhenSquare)

    constructor(radius: Dp, smoothing: Float = 1f) : this(CornerSize(radius), smoothing)

    override fun createOutline(size: Size, topStart: Float, topEnd: Float,
        bottomEnd: Float, bottomStart: Float, layoutDirection: LayoutDirection): Outline {
        if (size.width <= 0f || size.height <= 0f) return Outline.Rectangle(Rect.Zero)
        val bounds = Rect(Offset.Zero, size)
        if (circularWhenSquare && size.width == size.height && topStart == size.width / 2f &&
            topEnd == topStart && bottomEnd == topStart && bottomStart == topStart) {
            return Outline.Rounded(RoundRect(bounds, CornerRadius(topStart)))
        }
        return if (layoutDirection == LayoutDirection.Ltr) {
            Outline.Generic(continuousRoundedPath(bounds, topStart, topEnd, bottomEnd, bottomStart, smoothing))
        } else {
            Outline.Generic(continuousRoundedPath(bounds, topEnd, topStart, bottomStart, bottomEnd, smoothing))
        }
    }

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize,
        bottomStart: CornerSize): ContinuousRoundedShape =
        ContinuousRoundedShape(topStart, topEnd, bottomEnd, bottomStart, smoothing, circularWhenSquare)

    override fun equals(other: Any?): Boolean = other is ContinuousRoundedShape &&
        topStart == other.topStart && topEnd == other.topEnd && bottomEnd == other.bottomEnd &&
        bottomStart == other.bottomStart && smoothing == other.smoothing && circularWhenSquare == other.circularWhenSquare

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        result = 31 * result + smoothing.hashCode()
        return 31 * result + circularWhenSquare.hashCode()
    }
}

internal val ContinuousPillShape = ContinuousRoundedShape(CornerSize(50), circularWhenSquare = true)
