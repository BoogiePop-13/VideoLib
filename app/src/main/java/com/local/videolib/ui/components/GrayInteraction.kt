package com.local.videolib.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Pair each end event with its start, so overlapping touches cannot leave a stale tint. */
internal class GrayInteractionState {
    private val active = mutableSetOf<Interaction>()

    fun update(interaction: Interaction): Float {
        when (interaction) {
            is PressInteraction.Press, is FocusInteraction.Focus, is HoverInteraction.Enter -> active.add(interaction)
            is PressInteraction.Release -> active.remove(interaction.press)
            is PressInteraction.Cancel -> active.remove(interaction.press)
            is FocusInteraction.Unfocus -> active.remove(interaction.focus)
            is HoverInteraction.Exit -> active.remove(interaction.enter)
        }
        return when {
            active.any { it is PressInteraction.Press } -> 0.08f
            active.isNotEmpty() -> 0.04f
            else -> 0f
        }
    }
}

/** Draw-only feedback. Idle controls do not run an animation or recompose their contents. */
internal data class GrayIndication(
    val color: Color = Color.Black,
    val shape: Shape = RectangleShape,
    val horizontalInset: Dp = 0.dp,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        GrayIndicationNode(interactionSource, neutralFeedbackColor(color), shape, horizontalInset)
}

private class GrayIndicationNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
    private val shape: Shape,
    private val horizontalInset: Dp,
) : Modifier.Node(), DrawModifierNode {
    private var opacity = Animatable(0f)

    override fun onAttach() {
        opacity = Animatable(0f)
        coroutineScope.launch {
            val state = GrayInteractionState()
            var target = 0f
            var animation: Job? = null
            interactionSource.interactions.collect { interaction ->
                val next = state.update(interaction)
                if (next != target) {
                    target = next
                    animation?.cancel()
                    animation = launch {
                        opacity.animateTo(next, tween(
                            durationMillis = if (next > opacity.value) 90 else 180,
                            easing = FastOutSlowInEasing,
                        ))
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val alpha = opacity.value
        if (alpha > 0f) {
            inset(horizontal = horizontalInset.toPx(), vertical = 0f) {
                drawOutline(shape.createOutline(size, layoutDirection, this), color.copy(alpha = alpha))
            }
        }
    }
}

private fun neutralFeedbackColor(color: Color): Color =
    if (color.luminance() > 0.5f) Color.White else Color.Black

@Composable
internal fun animateGrayColor(target: Color): State<Color> = animateColorAsState(
    targetValue = target,
    animationSpec = tween(180, easing = FastOutSlowInEasing),
    label = "grayStateColor",
)

// Keep Material 3 layout, semantics and touch targets while sharing the same state feedback.
@Composable
internal fun GrayIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    content: @Composable () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier = modifier.indication(interactions, GrayIndication(colors.contentColor, ContinuousPillShape)),
        enabled = enabled,
        colors = colors,
        interactionSource = interactions,
        content = content,
    )
}

@Composable
internal fun GrayTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    TextButton(
        onClick = onClick,
        modifier = modifier.indication(interactions, GrayIndication(colors.contentColor, ContinuousPillShape)),
        enabled = enabled,
        colors = colors,
        shape = ContinuousPillShape,
        interactionSource = interactions,
        content = content,
    )
}

@Composable
internal fun GrayButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ContinuousPillShape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.indication(interactions, GrayIndication(colors.contentColor, shape)),
        enabled = enabled,
        shape = shape,
        colors = colors,
        interactionSource = interactions,
        content = content,
    )
}
