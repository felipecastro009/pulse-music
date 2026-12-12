package com.resonance.music

import androidx.compose.ui.geometry.Offset
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniRingTest {
    private val radius = 25f
    private val wavelength = 28f
    private val maxAmplitude = 1.25f
    private val waves = ringWaveCount(radius, wavelength)

    private fun point(f: Float, sweep: Float, amplitude: Float, phase: Float = .7f, taper: Float = 9f) =
        ringWavePoint(100f, 100f, radius, amplitude, waves, f, sweep, phase, taper)

    private fun distance(o: Offset) = hypot(o.x - 100f, o.y - 100f)

    @Test fun waveCountIsAWholeNumberNearTheMiniWavelength() {
        assertEquals(6, waves)
        assertEquals(1, ringWaveCount(2f, 28f))
    }

    @Test fun theFullArcClosesWithoutASeam() {
        for (phase in listOf(0f, 1.3f, 4.2f)) {
            val start = point(0f, 1f, maxAmplitude, phase)
            val end = point(1f, 1f, maxAmplitude, phase)
            assertEquals(start.x, end.x, 1e-3f); assertEquals(start.y, end.y, 1e-3f)
        }
    }

    @Test fun theArcStartsAtTheTopAndRunsClockwise() {
        val top = point(0f, .5f, maxAmplitude)
        assertEquals(100f, top.x, 1e-3f); assertEquals(100f - radius, top.y, 1e-3f)
        val quarter = point(.25f, 1f, 0f)
        assertEquals(100f + radius, quarter.x, 1e-3f); assertEquals(100f, quarter.y, 1e-3f)
    }

    @Test fun amplitudeIsZeroAtZeroProgressAndGrowsOverTheFirstWavelength() {
        assertEquals(0f, ringAmplitude(0f, wavelength, maxAmplitude), 0f)
        assertEquals(maxAmplitude / 2f, ringAmplitude(14f, wavelength, maxAmplitude), 1e-6f)
        assertEquals(maxAmplitude, ringAmplitude(28f, wavelength, maxAmplitude), 1e-6f)
        assertEquals(maxAmplitude, ringAmplitude(500f, wavelength, maxAmplitude), 1e-6f)
    }

    @Test fun pausedMeansAFlatCircle() {
        // The animated amplitude factor is 0 while paused, so the peak passed to the point function is 0.
        val peak = ringAmplitude(100f, wavelength, maxAmplitude * 0f)
        for (i in 0..40) assertEquals(radius, distance(point(i / 40f, .8f, peak)), 1e-3f)
    }

    @Test fun pointsStayInsideTheOuterRadius() {
        for (i in 0..200) {
            val f = i / 200f
            assertTrue(distance(point(f, 1f, maxAmplitude, phase = f * 9f)) <= radius + maxAmplitude + 1e-3f)
            assertTrue(distance(point(f, 1f, maxAmplitude, phase = f * 9f)) >= radius - maxAmplitude - 1e-3f)
        }
    }

    @Test fun theWaveIsFlatAtBothEndsOfAPartialArc() {
        assertEquals(radius, distance(point(0f, .4f, maxAmplitude)), 1e-3f)
        assertEquals(radius, distance(point(.4f, .4f, maxAmplitude)), 1e-3f)
        assertTrue(kotlin.math.abs(distance(point(.2f, .4f, maxAmplitude, phase = 0f)) - radius) > .1f)
    }
}
