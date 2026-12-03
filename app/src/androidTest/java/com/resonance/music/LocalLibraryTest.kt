package com.resonance.music

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLibraryTest {
    @Test fun savedTracksHistoryAndPlaylistEntriesAreStoredLocally() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, LocalLibrary::class.java).build()
        try {
            val dao = db.dao()
            val track = Catalog.tracks.first().copy(artwork = null, seconds = 0)
            val snapshot = track.librarySnapshot()
            val favorite = LibraryFavorite(libraryKey(LibraryKind.Track, track.id), snapshot)
            dao.toggleFavorite(favorite)
            assertEquals(track, libraryTrack(checkNotNull(dao.favorites().first().single().snapshot)))
            dao.toggleFavorite(favorite)
            assertTrue(dao.favorites().first().isEmpty())
            dao.recordPlayback(LibraryHistory(track.id, snapshot, 17))
            assertEquals(track, libraryTrack(dao.history().first().single().snapshot))
            dao.createPlaylistWithTrack("Marés", snapshot)
            val playlist = dao.playlists().first().single()
            assertEquals("Marés", playlist.name)
            val entry = dao.entries(playlist.id).first().single()
            assertEquals(track, libraryTrack(entry.snapshot))
            dao.removeEntry(playlist.id, entry.id)
            assertTrue(dao.entries(playlist.id).first().isEmpty())
        } finally {
            db.close()
        }
    }
}
