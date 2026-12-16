package com.local.videolib.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import kotlin.math.roundToInt
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val EditPillWidth = 280.dp
internal val EditPillHeight = 64.dp

internal data class EditPillAction(
    val label: String,
    @param:DrawableRes val icon: Int,
    val enabled: Boolean = true,
    val loading: Boolean = false,
    val onClick: () -> Unit,
)

/** Content only: the library keeps one glass backdrop outside its mode transitions. */
@Composable
internal fun EditPillContent(
    actions: List<EditPillAction>,
    modifier: Modifier = Modifier,
    menuContent: (@Composable (anchorTopPx: Int) -> Unit)? = null,
) {
    var anchorTop by remember { mutableIntStateOf(0) }
    val bounds = if (menuContent == null) Modifier else Modifier.onGloballyPositioned {
        anchorTop = it.positionInWindow().y.roundToInt()
    }
    Box(modifier.width(EditPillWidth).height(EditPillHeight).then(bounds)) {
        Row(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            actions.forEach { action ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier.fillMaxSize().clip(ContinuousRoundedShape(28.dp))
                            .clickable(enabled = action.enabled, role = Role.Button, onClick = action.onClick),
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val tint by animateGrayColor(Color.Black.copy(alpha = if (action.enabled || action.loading) 1f else 0.3f))
                        if (action.loading) CircularProgressIndicator(Modifier.size(22.dp), color = tint, strokeWidth = 2.dp)
                        else Icon(painterResource(action.icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                        Text(action.label, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, color = tint)
                    }
                }
            }
        }
        // The popup anchors to the complete pill, including its outer padding.
        menuContent?.invoke(anchorTop)
    }
}
