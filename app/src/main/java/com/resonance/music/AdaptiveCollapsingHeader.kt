package com.resonance.music

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal val DetailHeaderHeight = 64.dp

private data class TitleSlot(val origin: Offset, val size: IntSize) {
    val centerY get() = origin.y + size.height / 2f
}

internal class CollapsingHeaderState(
    private val list: LazyListState,
    private val titleItemIndex: Int,
    private val travel: Float,
    private val dockLead: Float
) {
    private var hero by mutableStateOf<TitleSlot?>(null)
    private var dock by mutableStateOf<TitleSlot?>(null)
    private var overlayOrigin by mutableStateOf(Offset.Zero)
    private var titleHeight by mutableStateOf(0)

    val ready by derivedStateOf { dock != null && (hero != null || list.firstVisibleItemIndex > titleItemIndex) }
    val progress by derivedStateOf {
        val start = hero
        val end = dock
        when {
            list.firstVisibleItemIndex > titleItemIndex -> 1f
            start == null || end == null -> 0f
            else -> (1f - (start.centerY - end.centerY - dockLead) / travel).coerceIn(0f, 1f)
        }
    }
    val protection get() = progress

    fun heroAnchor() = Modifier
        .onGloballyPositioned { hero = it.titleSlot() }
        .clearAndSetSemantics {}
        .drawWithContent {}

    fun dockAnchor() = Modifier.onGloballyPositioned { dock = it.titleSlot() }
    fun overlayAnchor() = Modifier.onGloballyPositioned { overlayOrigin = it.positionInRoot() }
    fun measureTitle() = Modifier.onGloballyPositioned { titleHeight = it.size.height }

    fun width(progress: Float): Float {
        val end = dock ?: return 0f
        val startWidth = hero?.size?.width?.toFloat() ?: end.size.width.toFloat()
        return interpolate(startWidth, end.size.width.toFloat(), progress)
    }

    fun position(): IntOffset {
        val end = dock ?: return IntOffset.Zero
        val start = hero ?: end
        val fraction = progress
        // Left-aligned hero titles clear the back target before rising into its row.
        val horizontal = if (start.origin.x < end.origin.x) (fraction / .4f).coerceAtMost(1f) else fraction
        val x = interpolate(start.origin.x, end.origin.x, horizontal)
        val y = interpolate(start.centerY, end.centerY, fraction) - titleHeight / 2f
        return IntOffset((x - overlayOrigin.x).roundToInt(), (y - overlayOrigin.y).roundToInt())
    }

    private fun LayoutCoordinates.titleSlot() = TitleSlot(positionInRoot(), size)
    private fun interpolate(start: Float, end: Float, fraction: Float) = start + (end - start) * fraction
}

@Composable
internal fun rememberCollapsingHeader(list: LazyListState, titleItemIndex: Int): CollapsingHeaderState {
    val density = LocalDensity.current
    return remember(list, titleItemIndex, density) {
        with(density) { CollapsingHeaderState(list, titleItemIndex, 76.dp.toPx(), 36.dp.toPx()) }
    }
}

@Composable
internal fun AdaptiveCollapsingHeader(title: String, colors: Tones, back: () -> Unit, state: CollapsingHeaderState) {
    Box(state.overlayAnchor().fillMaxWidth()) {
        if (state.ready) {
            val progress = state.progress
            val width = with(LocalDensity.current) { state.width(progress).toDp() }
            Text(
                title,
                Modifier.offset { state.position() }
                    .widthIn(max = width)
                    .then(state.measureTitle())
                    .semantics { heading() },
                color = colors.ink,
                style = lerp(MaterialTheme.typography.headlineLarge, MaterialTheme.typography.titleLarge, progress),
                maxLines = if (progress == 1f) 1 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(Modifier.fillMaxWidth().padding(top = LocalSurfaceContinuity.current.top)) {
            Box(Modifier.fillMaxWidth().height(DetailHeaderHeight)
                .padding(start = 72.dp, end = 16.dp).then(state.dockAnchor()))
            ContentTopBar(title, colors, back, titleOpacity = 0f)
        }
    }
}
