// SPDX-License-Identifier: GPL-3.0-or-later
package com.resonance.music

import java.text.Normalizer
import java.util.Locale

/**
 * Phase 0 (Quick Win) DiversityEngine v1:
 * - Canonical clone deduplication (live, acoustic, remaster, remix, karaoke, Brazilian `part.` / `ao vivo`)
 * - Artist cooldown window (default 4 tracks between repeats of the same primary artist)
 * - Disliked & session early-skipped filtering
 * - Frozen Horizon helper so adaptive queue updates never mutate the next 2 tracks in Up Next.
 */
internal object DiversityEngine {
    const val DEFAULT_ARTIST_COOLDOWN = 4
    const val FROZEN_HORIZON_COUNT = 2

    private val combiningMarks = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val bracketedNoise = Regex(
        """[\(\[][^\)\]]*(?:ao\s+vivo|ac[uú]stico|live|acoustic|remaster(?:ed)?|remix|slowed|sped\s+up|karaoke|instrumental|radio\s+edit|deluxe|official|clipe|video|audio|lyric|feat\.?|ft\.?|part\.?|participa[cç][aã]o|vers[aã]o|version|edit|mix|mtg|8d)[^\)\]]*[\)\]]""",
        RegexOption.IGNORE_CASE
    )
    private val trailingNoise = Regex(
        """\s*[-–—|]\s*(?:ao\s+vivo|ac[uú]stico|live|acoustic|remaster(?:ed)?|remix|slowed|sped\s+up|karaoke|instrumental|radio\s+edit|deluxe|official.*|clipe.*|vers[aã]o.*|version.*|mtg.*|\d{4}\s*remaster).*$""",
        RegexOption.IGNORE_CASE
    )
    private val featSuffix = Regex("""\s+(?:feat\.?|ft\.?|part\.?|participa[cç][aã]o)\s+.*$""", RegexOption.IGNORE_CASE)
    private val nonAlnum = Regex("[^a-z0-9]+")
    private val lowValueVariant = Regex(
        """\b(?:karaoke|slowed|sped\s+up|8d\s+audio|reverb|nightcore|chipmunk|backing\s+track)\b""",
        RegexOption.IGNORE_CASE
    )

    internal fun foldAscii(raw: String): String =
        Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(combiningMarks, "")
            .lowercase(Locale.ROOT)

    internal fun primaryArtistKey(track: Track): String {
        val raw = track.artists.firstOrNull { it.isNotBlank() }
            ?: track.artistLabel.substringBefore(",").substringBefore(" feat.").substringBefore(" ft.").substringBefore(" part.")
        return nonAlnum.replace(foldAscii(raw), " ").trim()
    }

    internal fun canonicalTitle(rawTitle: String): String {
        val ascii = foldAscii(rawTitle)
        val stripped = ascii
            .replace(bracketedNoise, " ")
            .replace(trailingNoise, " ")
            .replace(featSuffix, " ")
        return nonAlnum.replace(stripped, " ").trim()
    }

    internal fun canonicalTrackKey(track: Track): String {
        val title = canonicalTitle(track.title)
        val artist = primaryArtistKey(track)
        return if (title.isBlank()) track.id else "$title|$artist"
    }

    internal fun isLowValueVariant(title: String): Boolean = lowValueVariant.containsMatchIn(foldAscii(title))

    /**
     * Index in [queue] where adaptive queue rewrites are allowed to begin.
     * Tracks in `(currentIndex + 1)..<(frozenHorizonTailStart)` stay locked so Up Next never jumps unexpectedly.
     */
    internal fun frozenHorizonTailStart(
        currentIndex: Int,
        queueSize: Int,
        frozenCount: Int = FROZEN_HORIZON_COUNT
    ): Int = (currentIndex + 1 + frozenCount.coerceAtLeast(0)).coerceIn(0, queueSize.coerceAtLeast(0))

    internal fun selectBatch(
        candidates: List<Track>,
        existingQueue: List<Track>,
        seedTrack: Track? = existingQueue.lastOrNull(),
        dislikedIds: Set<String> = emptySet(),
        earlySkippedIds: Set<String> = emptySet(),
        minArtistGap: Int = DEFAULT_ARTIST_COOLDOWN,
        limit: Int = SIMILAR_BATCH
    ): List<Track> {
        if (candidates.isEmpty() || limit <= 0) return emptyList()
        val seedAllowsLowValue = seedTrack != null && isLowValueVariant(seedTrack.title)
        val existingIds = existingQueue.mapTo(mutableSetOf(), Track::id)
        val existingCanon = existingQueue.mapTo(mutableSetOf(), ::canonicalTrackKey)
        val recentArtists = ArrayDeque<String>(minArtistGap + 1).apply {
            existingQueue.takeLast(minArtistGap).forEach { t ->
                val a = primaryArtistKey(t)
                if (a.isNotBlank()) addLast(a)
            }
        }

        val eligible = ArrayList<Track>(candidates.size)
        val seenIds = HashSet<String>(existingIds)
        val seenCanon = HashSet<String>(existingCanon)
        for (track in candidates) {
            if (track.isPodcast) continue
            if (track.id in seenIds || track.id in dislikedIds || track.id in earlySkippedIds) continue
            if (!seedAllowsLowValue && isLowValueVariant(track.title)) continue
            val canon = canonicalTrackKey(track)
            if (canon in seenCanon) continue
            seenIds += track.id
            seenCanon += canon
            eligible += track
        }

        if (eligible.isEmpty()) return emptyList()

        val selected = ArrayList<Track>(limit)
        val deferred = ArrayList<Track>()
        for (track in eligible) {
            if (selected.size >= limit) break
            val artist = primaryArtistKey(track)
            if (artist.isNotBlank() && artist in recentArtists) {
                deferred += track
            } else {
                selected += track
                if (artist.isNotBlank() && minArtistGap > 0) {
                    if (recentArtists.size >= minArtistGap) recentArtists.removeFirst()
                    recentArtists.addLast(artist)
                }
            }
        }

        // Only relax artist cooldown if we couldn't fill the batch, so autoplay never starves.
        for (track in deferred) {
            if (selected.size >= limit) break
            selected += track
        }
        return selected
    }
}
