package com.wave.music

internal enum class AccountLibrarySection { Playlists, LikedSongs, Albums, Artists }

/**
 * Tracks which account-library sections still need a successful answer for the current session
 * generation. A valid empty answer completes a section; a failed/offline answer leaves only that
 * section pending, so the next visit retries just the missing collection.
 */
internal class AccountLibraryStatus {
    private var generation: Long = -1L
    private val pending = linkedSetOf<AccountLibrarySection>()

    fun prepare(generation: Long, forceRefresh: Boolean): Set<AccountLibrarySection> {
        if (this.generation != generation) {
            this.generation = generation
            pending.clear()
            pending.addAll(AccountLibrarySection.entries)
        }
        if (forceRefresh) pending.addAll(AccountLibrarySection.entries)
        return pending.toSet()
    }

    fun complete(section: AccountLibrarySection) {
        pending.remove(section)
    }

    fun clear() {
        generation = -1
        pending.clear()
    }
}
