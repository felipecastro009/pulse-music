package com.resonance.music

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withTimeoutOrNull

private fun Playback.autoplaySeed(offlineOnly: Boolean): Pair<String, String>? {
    if (offlineOnly || !hasStarted || !playing || repeat != RepeatMode.Off || index != queue.lastIndex) return null
    if (track.isPodcast || !track.id.startsWith(YTM_PREFIX)) return null
    return entryId to track.id
}

internal suspend fun PlaybackController.keepAutoplayFilled(
    offlineOnly: StateFlow<Boolean>,
    recommendations: suspend (String) -> List<Track>
) {
    combine(playback, offlineOnly) { state, offline -> state.autoplaySeed(offline) }
        .distinctUntilChanged()
        .collectLatest { seed ->
            if (seed == null) return@collectLatest
            // Retry promptly so even a short final track has time to hand off to the next one.
            for (attempt in 1..2) {
                val recommendationsForSeed = withTimeoutOrNull(8_000) { recommendations(seed.second) }.orEmpty()
                val current = playback.value
                if (current.autoplaySeed(offlineOnly.value) != seed) return@collectLatest
                val additions = recommendationsForSeed.uniqueSuggestions(existing = current.queue, limit = 8)
                if (additions.isNotEmpty()) {
                    additions.forEach(::enqueue)
                    return@collectLatest
                }
                if (attempt == 1) delay(1_500)
            }
        }
}
