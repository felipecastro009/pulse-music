package com.resonance.music

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sign

/** Direction accumulator for the mini player bubble. [accumulated] is positive while scrolling down the list. */
internal data class MiniScrollState(val collapsed: Boolean = false, val accumulated: Float = 0f)

/**
 * Hysteresis for collapsing the mini player into a bubble. Scrolling down by [collapseAfter] collapses it;
 * once collapsed, scrolling back up by [expandAfter] reopens it. A change of direction restarts the
 * accumulated distance, so small jitters never toggle the state. [scrollDelta] is positive for scrolling down.
 */
internal fun miniScrollStep(state: MiniScrollState, scrollDelta: Float, collapseAfter: Float, expandAfter: Float): MiniScrollState {
    if (scrollDelta == 0f) return state
    val sameDirection = state.accumulated == 0f || sign(state.accumulated) == sign(scrollDelta)
    val accumulated = if (sameDirection) state.accumulated + scrollDelta else scrollDelta
    return when {
        !state.collapsed && accumulated >= collapseAfter -> MiniScrollState(collapsed = true)
        state.collapsed && accumulated <= -expandAfter -> MiniScrollState(collapsed = false)
        else -> state.copy(accumulated = accumulated)
    }
}

internal val MiniBubbleSize = 56.dp
internal val MiniBubbleGap = 8.dp

internal enum class MiniBubblePlacement { BesideNavigation, AboveNavigation }

/**
 * The bubble sits beside the navigation bar only when the bar keeps a comfortable width. Narrow screens
 * and enlarged fonts (longer tab labels) put it on its own row above the bar, so it never overlaps it.
 */
internal fun miniBubblePlacement(
    totalWidth: Dp, fontScale: Float, horizontalPadding: Dp = 32.dp, comfortableNavigation: Dp = 232.dp
): MiniBubblePlacement {
    val navigationRoom = totalWidth - horizontalPadding - MiniBubbleSize - MiniBubbleGap
    return if (fontScale <= 1.3f && navigationRoom >= comfortableNavigation) MiniBubblePlacement.BesideNavigation
    else MiniBubblePlacement.AboveNavigation
}

/**
 * Geometry and alphas of the mini player <-> bubble morph at one progress value, all in pixels.
 * [x], [y], [width], [height] and [radius] describe the container; [coverX], [coverY], [coverScale] and
 * [coverRadius] place the traveling cover relative to the container's top-left corner (scale is relative to
 * the mini cover size, radius is in container pixels). [miniAlpha] fades the mini content, [bubbleAlpha] the
 * bubble shell under it and [ringAlpha] the playback progress ring.
 */
internal data class MiniMorphFrame(
    val x: Float, val y: Float, val width: Float, val height: Float, val radius: Float,
    val miniAlpha: Float, val bubbleAlpha: Float, val slotHeight: Float, val navigationSpacer: Float,
    val coverX: Float = 0f, val coverY: Float = 0f, val coverScale: Float = 1f, val coverRadius: Float = 0f,
    val ringAlpha: Float = 0f
)

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

private fun smoothRange(t: Float, from: Float, to: Float): Float {
    val x = ((t - from) / (to - from)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** Staged phases of the single morph progress: content fades first, the container shrinks, everything travels. */
internal fun miniContentFade(progress: Float) = smoothRange(progress, 0f, .3f)
internal fun miniShrinkProgress(progress: Float) = smoothRange(progress, .15f, 1f)
internal fun miniTravelProgress(progress: Float) = smoothRange(progress, .1f, 1f)

/** Corner radius from rounded rectangle to circle; never above half of the smaller side. */
internal fun miniMorphRadius(progress: Float, width: Float, height: Float, miniRadius: Float, bubble: Float): Float =
    minOf(mix(miniRadius, bubble / 2f, miniShrinkProgress(progress.coerceIn(0f, 1f))), width / 2f, height / 2f)

/** Vertical room the mini player area takes in the footer: full mini plus gap, down to the bubble row or nothing. */
internal fun miniSlotHeight(progress: Float, miniHeight: Float, gap: Float, bubble: Float, beside: Boolean): Float =
    mix(miniHeight + gap, if (beside) 0f else bubble + gap, miniShrinkProgress(progress.coerceIn(0f, 1f)))

/**
 * Interpolates the whole morph from one progress value (0 = full mini player, 1 = bubble), in the order seen in
 * Cider: texts and buttons fade out in 0 to 0.3, the pill shrinks to a circle over 0.15 to 1, and the container
 * with its cover glides to the end edge (down into the bar row when beside it) over 0.1 to 1. The reverse
 * direction replays the same curves backwards, so the content only returns at the end of the reopening. The
 * cover is one continuous element (translation plus scale), never cropped or swapped. Progress is clamped, so
 * spring overshoot never yields negative sizes.
 */
internal fun miniMorphFrame(
    progress: Float, availableWidth: Float, miniWidth: Float, miniHeight: Float, bubble: Float,
    gap: Float, bubbleGap: Float, beside: Boolean, navigationHeight: Float, miniRadius: Float,
    miniCover: Float = 48f, miniCoverInset: Float = 10f, bubbleCoverInset: Float = 5f, miniCoverRadius: Float = 12f
): MiniMorphFrame {
    val c = progress.coerceIn(0f, 1f)
    val shrink = miniShrinkProgress(c)
    val travel = miniTravelProgress(c)
    val width = mix(miniWidth, bubble, shrink)
    val height = mix(miniHeight, bubble, shrink)
    val bubbleCover = bubble - bubbleCoverInset * 2f
    val coverSize = mix(miniCover, bubbleCover, shrink)
    return MiniMorphFrame(
        x = mix((availableWidth - miniWidth) / 2f, availableWidth - bubble, travel),
        y = if (beside) mix(0f, ((navigationHeight - bubble) / 2f).coerceAtLeast(0f), travel) else 0f,
        width = width, height = height,
        radius = miniMorphRadius(c, width, height, miniRadius, bubble),
        miniAlpha = 1f - miniContentFade(c),
        bubbleAlpha = smoothRange(c, 0f, .15f),
        slotHeight = miniSlotHeight(c, miniHeight, gap, bubble, beside),
        navigationSpacer = if (beside) shrink * (bubble + bubbleGap) else 0f,
        coverX = mix(miniCoverInset, bubbleCoverInset, travel),
        coverY = mix(miniCoverInset, bubbleCoverInset, travel),
        coverScale = coverSize / miniCover,
        coverRadius = mix(miniCoverRadius, bubbleCover / 2f, shrink),
        ringAlpha = smoothRange(c, .6f, .9f)
    )
}

/** True while a screen reader with touch exploration is active; the mini player then never auto-collapses. */
@Composable
internal fun rememberTouchExploration(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager }
    var enabled by remember { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}
