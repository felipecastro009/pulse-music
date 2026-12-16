package com.wave.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashTimelineTest {
    @Test fun crestRisesToTheScriptedPeakAndReturns() {
        assertEquals(1.06f, splashCrestHeightFactor(0f), .001f)
        assertEquals(.43f, splashCrestHeightFactor(.52f), .001f)
        assertEquals(1.06f, splashCrestHeightFactor(1f), .001f)
    }

    @Test fun motionIsContinuousAtTheTurn() {
        val before = splashCrestHeightFactor(.519f)
        val turn = splashCrestHeightFactor(.52f)
        val after = splashCrestHeightFactor(.521f)
        assertTrue(before >= turn && after >= turn)
        assertTrue(before - turn < .01f)
        assertTrue(after - turn < .01f)
    }

    @Test fun paperHoldsUntilTheCrestTurnsThenDissolves() {
        assertEquals(1f, splashPaperAlpha(0f), .001f)
        assertEquals(1f, splashPaperAlpha(.62f), .001f)
        assertEquals(0f, splashPaperAlpha(1f), .001f)
        assertTrue(splashPaperAlpha(.9f) in 0f..1f)
    }

    @Test fun processGateClaimsOnlyTheFirstColdOpening() {
        // The JVM test process is fresh; no other test consumes this gate.
        assertTrue(WaveSplashGate.claim())
        assertFalse(WaveSplashGate.claim())
    }
}
