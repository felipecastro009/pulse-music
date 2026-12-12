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
