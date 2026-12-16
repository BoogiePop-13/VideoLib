package com.local.videolib.ui

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.components.ContinuousPillShape
import com.local.videolib.ui.components.animateGrayColor
import com.local.videolib.ui.theme.VideoLibTheme

@Composable
internal fun SelectionCircle(
    selected: Boolean,
    modifier: Modifier = Modifier,
    subtle: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val selectedColor = MaterialTheme.colorScheme.primary
    val fillColor by animateGrayColor(
        if (selected) selectedColor else if (subtle) Color.Transparent else MaterialTheme.colorScheme.surface,
    )
    val borderColor by animateGrayColor(
        if (selected) selectedColor else if (subtle) Color.Black.copy(alpha = 0.35f)
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
    )
    // The first long-pressed item is already selected when its circle enters composition.
    val progress = remember { Animatable(0f) }
    LaunchedEffect(selected) {
        if (selected || progress.value > 0f) {
            progress.animateTo(if (selected) 1f else 0f, librarySpring())
        }
    }
    val ink = if (selectedColor.luminance() > 0.18f) Color(0xFF292929) else Color(0xFFD5D5D5)
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(ContinuousPillShape)
            .background(fillColor)
            .border(1.5.dp, borderColor, ContinuousPillShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(Modifier.size(14.dp).drawWithCache {
            // Same geometry as ic_lucide_check, traversed from the short leg to the tip.
            val unit = size.minDimension / 24f
            val check = Path().apply {
                moveTo(4f * unit, 12f * unit)
                lineTo(9f * unit, 17f * unit)
                lineTo(20f * unit, 6f * unit)
            }
            val measure = PathMeasure().apply { setPath(check, false) }
            val segment = Path()
            val stroke = Stroke(width = 2f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind {
                val fraction = progress.value.coerceIn(0f, 1f)
                if (fraction > 0f) {
                    segment.rewind()
                    measure.getSegment(0f, measure.length * fraction, segment, true)
                    drawPath(segment, ink, style = stroke)
                }
            }
        })
    }
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SelectionCirclePreview() {
    VideoLibTheme {
        Row(Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp)) {
            SelectionCircle(selected = false)
            SelectionCircle(selected = true, modifier = Modifier.padding(start = 8.dp))
        }
    }
}
