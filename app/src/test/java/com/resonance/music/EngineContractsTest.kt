package com.resonance.music

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineContractsTest {
    @Test fun deterministicSearchPagesCoverExactlyTheMatchingTracks() {
        val catalog: CatalogRepository = Catalog
        val result = catalog.search("mare")
        val first = catalog.searchPage("maré", 0, 1)
        val rest = catalog.searchPage("maré", requireNotNull(first.nextOffset), 50)
        assertEquals(result, first.items + rest.items)
        assertEquals(null, rest.nextOffset)
        assertTrue(catalog.searchPage("none-of-these", 0, 10).items.isEmpty())
    }

    @Test fun pausedMediaRemainsLoadedAndDuplicateQueueEntriesCanBeRemovedIndependently() {
        val engine: PlaybackController = SimulatedPlaybackEngine(CoroutineScope(Dispatchers.Unconfined), Catalog, { 0L })
        val track = Catalog.tracks.first()
        engine.playEntries(listOf(TrackEntry("one", track), TrackEntry("two", track), TrackEntry("three", track)))
        engine.seek(.5f)
        engine.toggle()
        assertEquals(PlaybackPhase.Paused, engine.playback.value.phase)
        assertTrue(engine.playback.value.hasStarted)
        assertFalse(engine.playback.value.playing)
        assertEquals(.5f, engine.progress.value, .001f)
        engine.remove(1)
        assertEquals(listOf("one", "three"), engine.playback.value.entryIds)
        engine.toggle()
        engine.next()
        assertEquals("three", engine.playback.value.entryId)
        assertEquals(0f, engine.progress.value, .001f)
    }
}
