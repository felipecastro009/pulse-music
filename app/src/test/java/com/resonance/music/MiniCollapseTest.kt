package com.resonance.music

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniCollapseTest {
    private val collapse = 24f
    private val expand = 12f

    private fun run(vararg deltas: Float): MiniScrollState =
        deltas.fold(MiniScrollState()) { s, d -> miniScrollStep(s, d, collapse, expand) }

    @Test fun smallScrollDownKeepsTheMiniPlayerOpen() {
        assertFalse(run(10f, 10f).collapsed)
    }

    @Test fun scrollingDownPastTheLimitCollapsesOnce() {
        val state = run(10f, 10f, 10f)
        assertTrue(state.collapsed)
        assertEquals(0f, state.accumulated, 0f)
        assertTrue(run(30f, 30f, 30f).collapsed)
    }

    @Test fun reversingByTheExpandLimitReopens() {
        assertFalse(run(40f, -6f, -6f).collapsed)
        assertTrue(run(40f, -6f).collapsed)
        assertFalse(run(40f, -13f).collapsed)
    }

    @Test fun directionChangeRestartsTheAccumulatedDistance() {
        // 20 down, 5 up, 20 down never reaches 24 in a single direction.
        assertFalse(run(20f, -5f, 20f).collapsed)
        // Jitter while collapsed does not reopen: 8 up then 20 down then 8 up.
        val collapsed = run(40f)
        val jitter = listOf(-8f, 20f, -8f).fold(collapsed) { s, d -> miniScrollStep(s, d, collapse, expand) }
        assertTrue(jitter.collapsed)
    }

    @Test fun zeroDeltaChangesNothing() {
        val state = MiniScrollState(false, 7f)
        assertEquals(state, miniScrollStep(state, 0f, collapse, expand))
    }

    @Test fun bubbleSitsBesideTheBarOnlyWhenItFits() {
        assertEquals(MiniBubblePlacement.BesideNavigation, miniBubblePlacement(411.dp, 1f))
        assertEquals(MiniBubblePlacement.BesideNavigation, miniBubblePlacement(360.dp, 1f))
        assertEquals(MiniBubblePlacement.AboveNavigation, miniBubblePlacement(320.dp, 1f))
        assertEquals(MiniBubblePlacement.AboveNavigation, miniBubblePlacement(411.dp, 1.5f))
    }
}

class MiniMorphTest {
    private fun frame(c: Float, beside: Boolean = true) =
        miniMorphFrame(c, 360f, 360f, 200f, 112f, 16f, 16f, beside, 120f, 40f)

    @Test fun startIsTheFullMiniPlayer() {
        val f = frame(0f)
        assertEquals(360f, f.width, 0f); assertEquals(200f, f.height, 0f); assertEquals(0f, f.x, 0f)
        assertEquals(1f, f.miniAlpha, 0f); assertEquals(0f, f.bubbleAlpha, 0f)
        assertEquals(216f, f.slotHeight, 0f); assertEquals(0f, f.navigationSpacer, 0f)
    }

    @Test fun endIsTheBubbleAtTheEdge() {
        val f = frame(1f)
        assertEquals(112f, f.width, 0f); assertEquals(112f, f.height, 0f); assertEquals(248f, f.x, 0f)
        assertEquals(56f, f.radius, 0f); assertEquals(0f, f.miniAlpha, 0f); assertEquals(1f, f.bubbleAlpha, 0f)
        assertEquals(0f, f.slotHeight, 0f); assertEquals(128f, f.navigationSpacer, 0f); assertEquals(4f, f.y, 0f)
    }

    @Test fun aboveNavigationKeepsARowForTheBubble() {
        val f = frame(1f, beside = false)
        assertEquals(128f, f.slotHeight, 0f); assertEquals(0f, f.y, 0f); assertEquals(0f, f.navigationSpacer, 0f)
    }

    @Test fun overshootIsClamped() {
        assertEquals(frame(1f), frame(1.08f)); assertEquals(frame(0f), frame(-0.05f))
    }

    @Test fun containerNeverGoesTransparentAndWidthShrinksMonotonically() {
        var previous = Float.MAX_VALUE
        for (i in 0..20) {
            val f = frame(i / 20f)
            assertTrue(f.width <= previous); previous = f.width
            assertTrue(1f - (1f - f.miniAlpha) * (1f - f.bubbleAlpha) >= .9f)
        }
    }
}
