package com.resonance.music

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Fraction of the sheet's travel a slow drag must cover before the queue sheet closes. */
internal const val QueueSheetCloseFraction = .25f

/** Share of the viewport the queue sheet covers when the compact player header leaves room for it. */
internal const val QueueSheetViewportFraction = .72f

/** Vertical room kept for the compact player header (status bar included) above the queue sheet. */
internal val QueueHeaderReserve = 264.dp

/**
 * Decides whether the queue sheet closes when released. [fraction] is how far it was pulled down (0 open, 1 closed) and
 * [fractionVelocity] the downward speed in travel fractions per second. A fling decides by direction, like the player.
 */
internal fun queueSheetCloses(fraction: Float, fractionVelocity: Float): Boolean = when {
    fractionVelocity > PlayerFlingFractionVelocity -> true
    fractionVelocity < -PlayerFlingFractionVelocity -> false
    else -> fraction > QueueSheetCloseFraction
}

/** Sheet height: [QueueSheetViewportFraction] of the viewport, shrunk to leave [reserve] for the header, never below half. */
internal fun queueSheetHeight(viewport: Dp, reserve: Dp): Dp =
    minOf(viewport * QueueSheetViewportFraction, viewport - reserve).coerceAtLeast(viewport * .5f)

/** Opacity of the regular player while the queue opens (open = 1). It is gone before the compact header appears. */
internal fun queuePlayerAlpha(open: Float): Float = (1f - open * 2.2f).coerceIn(0f, 1f)

/** Opacity of the compact header while the queue opens (open = 1); it fades in after the regular player is gone. */
internal fun queueHeaderAlpha(open: Float): Float = ((open - .45f) / .55f).coerceIn(0f, 1f)
