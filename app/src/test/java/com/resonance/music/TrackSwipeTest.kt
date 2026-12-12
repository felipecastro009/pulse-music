package com.resonance.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackSwipeTest {
    private val travel = 400f
    private val range = 144f

    @Test fun neighborIndexStopsAtQueueEdges() {
        assertEquals(1, swipeNeighborIndex(0, 3, towardNext = true))
        assertNull(swipeNeighborIndex(2, 3, towardNext = true))
        assertNull(swipeNeighborIndex(0, 3, towardNext = false))
        assertEquals(1, swipeNeighborIndex(2, 3, towardNext = false))
        assertNull(swipeNeighborIndex(0, 0, towardNext = true))
    }

    @Test fun nextNeighborEntersFromTheRightAndFollowsTheFinger() {
        val frame = trackSwipeFrame(-100f, travel, range, towardNext = true, hasNeighbor = true)
        assertTrue(frame.neighborVisible)
        assertEquals(300f, frame.neighborOffset, 0.001f)
        assertEquals(-travel + travel, trackSwipeFrame(-travel, travel, range, true, true).neighborOffset, 0.001f)
    }

    @Test fun previousNeighborEntersFromTheLeft() {
        val frame = trackSwipeFrame(100f, travel, range, towardNext = false, hasNeighbor = true)
        assertTrue(frame.neighborVisible)
        assertEquals(-300f, frame.neighborOffset, 0.001f)
    }

    @Test fun titlesCrossfadeProportionallyAndSumToOne() {
        val half = trackSwipeFrame(-72f, travel, range, true, true)
        assertEquals(.5f, half.neighborTitleAlpha, 0.001f)
        assertEquals(.5f, half.currentTitleAlpha, 0.001f)
        val full = trackSwipeFrame(-300f, travel, range, true, true)
        assertEquals(1f, full.neighborTitleAlpha, 0.001f)
        assertEquals(0f, full.currentTitleAlpha, 0.001f)
    }

    @Test fun revertingBeforeReleaseUndoesTheReveal() {
        val frame = trackSwipeFrame(0f, travel, range, true, true)
        assertFalse(frame.neighborVisible)
        assertEquals(1f, frame.currentTitleAlpha, 0.001f)
        assertEquals(0f, frame.neighborTitleAlpha, 0.001f)
    }

    @Test fun noNeighborOrWrongDirectionRevealsNothing() {
        val none = trackSwipeFrame(-100f, travel, range, true, false)
        assertFalse(none.neighborVisible)
        assertEquals(1f, none.currentTitleAlpha, 0.001f)
        val opposite = trackSwipeFrame(60f, travel, range, towardNext = true, hasNeighbor = true)
        assertFalse(opposite.neighborVisible)
    }

    @Test fun dragFollowsFingerTowardANeighborUpToTravel() {
        assertEquals(-50f, resistedSwipeOffset(-20f, -30f, true, true, travel, 96f), 0.001f)
        assertEquals(-travel, resistedSwipeOffset(-390f, -50f, true, true, travel, 96f), 0.001f)
    }

    @Test fun dragIsDampedAndCappedWithoutANeighbor() {
        assertEquals(-10.5f, resistedSwipeOffset(0f, -30f, hasNext = false, hasPrevious = true, travel, 96f), 0.001f)
        assertEquals(-96f, resistedSwipeOffset(-95f, -200f, false, true, travel, 96f), 0.001f)
        assertEquals(10.5f, resistedSwipeOffset(0f, 30f, hasNext = true, hasPrevious = false, travel, 96f), 0.001f)
    }

    @Test fun previousOnlyChangesTrackInTheFirstThreeSeconds() {
        assertTrue(previousChangesTrack(elapsedMsFromFraction(.01f, 200)))
        assertFalse(previousChangesTrack(elapsedMsFromFraction(.5f, 200)))
        assertEquals(90_000L, elapsedMsFromFraction(.5f, 0))
    }
}
