package com.resonance.music

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private class MorphClip(val width: Float, val height: Float, val radius: Float) : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rounded(RoundRect(Rect(0f, 0f, width, height), CornerRadius(radius)))
}

internal val MiniPlayerMaxWidth = 440.dp
internal val MiniSlotGap = 8.dp

/**
 * One container for the mini player and its bubble. A single [progress] (0 = mini, 1 = bubble) drives the
 * container size, position, corner radius and the cross fade, read only inside layout and layer lambdas so the
 * animation never recomposes. The mini content is measured at full width and clipped by the shrinking
 * container, so its cover stays put while the pill closes around it. The mini is dropped from composition once
 * its alpha reaches zero, which also removes any hidden touch target.
 */
@Composable
internal fun MiniPlayerMorph(
    progress: State<Float>, collapsed: Boolean, beside: Boolean, navigationHeight: State<Int>,
    miniHeight: MutableIntState, modifier: Modifier = Modifier,
    bubble: @Composable (interactive: Boolean) -> Unit, mini: @Composable () -> Unit
) {
    val miniShown by remember { derivedStateOf { progress.value < .5f } }
    val bubbleShown by remember { derivedStateOf { progress.value > .001f } }
    val bubbleInteractive by remember { derivedStateOf { progress.value >= .5f } }
    val density = LocalDensity.current
    Layout(
        content = {
            if (miniShown) androidx.compose.foundation.layout.Box(
                Modifier.layoutId("mini").onSizeChanged { miniHeight.intValue = it.height }
            ) { mini() }
            if (bubbleShown) androidx.compose.foundation.layout.Box(Modifier.layoutId("bubble")) {
                bubble(collapsed || bubbleInteractive)
            }
        },
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)
    ) { measurables, constraints ->
        val availableWidth = constraints.maxWidth
        val miniWidth = minOf(availableWidth, with(density) { MiniPlayerMaxWidth.roundToPx() })
        val bubbleSize = with(density) { MiniBubbleSize.roundToPx() }
        val miniPlaceable = measurables.firstOrNull { it.layoutId == "mini" }
            ?.measure(Constraints(minWidth = miniWidth, maxWidth = miniWidth))
        val bubblePlaceable = measurables.firstOrNull { it.layoutId == "bubble" }
            ?.measure(Constraints.fixed(bubbleSize, bubbleSize))
        val frame = miniMorphFrame(
            progress.value, availableWidth.toFloat(), miniWidth.toFloat(), miniHeight.intValue.toFloat(),
            bubbleSize.toFloat(), with(density) { MiniSlotGap.toPx() }, with(density) { MiniBubbleGap.toPx() },
            beside, navigationHeight.value.toFloat(), with(density) { FloatingTokens.miniRadius.toPx() }
        )
        val bottom = maxOf(frame.slotHeight, frame.y + frame.height).roundToInt()
        layout(availableWidth, bottom) {
            val x = frame.x.roundToInt()
            val y = frame.y.roundToInt()
            miniPlaceable?.placeWithLayer(x, y) {
                alpha = frame.miniAlpha
                shape = MorphClip(frame.width, frame.height, frame.radius)
                clip = true
            }
            bubblePlaceable?.placeWithLayer(x, y) { alpha = frame.bubbleAlpha }
        }
    }
}
