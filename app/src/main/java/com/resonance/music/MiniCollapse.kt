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
