package com.resonance.music

import kotlin.math.abs

/** Index of the queue neighbor revealed by a swipe, or null at the edge of the queue. */
internal fun swipeNeighborIndex(index: Int, size: Int, towardNext: Boolean): Int? {
    val target = if (towardNext) index + 1 else index - 1
    return target.takeIf { it in 0 until size && index in 0 until size }
}

/** Neighbor track frozen while a confirmed swipe finishes, so it stays put when the queue index changes. */
internal data class SwipeCommit(val neighbor: Track, val towardNext: Boolean)

/**
 * Geometry of one drag frame. [neighborOffset] is the horizontal translation of the neighbor cover
 * relative to the centered cover; [currentTitleAlpha] and [neighborTitleAlpha] crossfade the meta text.
 */
internal data class TrackSwipeFrame(
    val neighborVisible: Boolean,
    val neighborOffset: Float,
    val currentTitleAlpha: Float,
    val neighborTitleAlpha: Float
)

/**
 * Maps a drag [offset] (negative reveals the next track) to the neighbor cover position and the title crossfade.
 * The neighbor sits [travel] away from the center and follows the finger one to one. The titles crossfade
 * over [crossfadeRange] of drag distance. Without a neighbor, or when the drag points away from it, nothing
 * is revealed and the current title stays opaque.
 */
internal fun trackSwipeFrame(
    offset: Float, travel: Float, crossfadeRange: Float, towardNext: Boolean, hasNeighbor: Boolean
): TrackSwipeFrame {
    val directional = if (towardNext) -offset else offset
    if (!hasNeighbor || travel <= 0f || directional <= 0f) return TrackSwipeFrame(false, 0f, 1f, 0f)
    val mix = (directional / crossfadeRange.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val neighborOffset = if (towardNext) travel + offset else -travel + offset
    return TrackSwipeFrame(true, neighborOffset, 1f - mix, mix)
}

/**
 * Next drag offset. Toward a side without a neighbor the finger moves the cover only by [resistance]
 * and never beyond [resistedMax]; toward a side with a neighbor the cover follows the finger up to [travel].
 */
internal fun resistedSwipeOffset(
    current: Float, dragAmount: Float, hasNext: Boolean, hasPrevious: Boolean,
    travel: Float, resistedMax: Float, resistance: Float = .35f
): Float {
    val raw = current + dragAmount
    val allowed = raw == 0f || (raw < 0f && hasNext) || (raw > 0f && hasPrevious)
    return if (allowed) raw.coerceIn(-travel, travel)
    else (current + dragAmount * resistance).coerceIn(-resistedMax, resistedMax)
}

/** Position in ms from the playback fraction, using the simulated 180 s length when the track has none. */
internal fun elapsedMsFromFraction(fraction: Float, seconds: Int): Long =
    (fraction.coerceIn(0f, 1f) * (if (seconds > 0) seconds else 180) * 1000L).toLong()

/** Mirrors the engine rule: previous() only changes track in the first 3 s, otherwise it restarts the current one. */
internal fun previousChangesTrack(elapsedMs: Long): Boolean = abs(elapsedMs) < 3000L
