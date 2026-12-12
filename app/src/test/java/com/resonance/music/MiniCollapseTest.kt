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

    // Geometry in dp-like units: mini 92 tall, 8 gap, bubble 56, navigation row 64.
    private fun geometry(c: Float, beside: Boolean) =
        miniMorphFrame(c, 360f, 360f, 92f, 56f, 8f, 8f, beside, 64f, 28f)

    @Test fun expandedMiniSitsInTheSlotAboveTheNavigationRow() {
        for (beside in listOf(true, false)) {
            val f = geometry(0f, beside)
            assertEquals(0f, f.y, 0f)
            assertEquals(100f, f.slotHeight, 0f)
            // The navigation row starts at slotHeight, so the mini (and its gap) ends exactly where the row begins.
            assertEquals(f.slotHeight, f.y + f.height + 8f, 0f)
        }
    }

    @Test fun bubbleBesideNavigationEndsInsideTheNavigationRow() {
        val f = geometry(1f, beside = true)
        assertEquals(0f, f.slotHeight, 0f)
        assertEquals(4f, f.y, 0f)
        assertTrue(f.y >= 0f && f.y + f.height <= 64f)
        assertEquals(304f, f.x, 0f)
    }

    @Test fun bubbleInTheRowAboveStaysInsideItsSlot() {
        val f = geometry(1f, beside = false)
        assertEquals(0f, f.y, 0f)
        assertEquals(64f, f.slotHeight, 0f)
        assertTrue(f.y + f.height + 8f <= f.slotHeight)
    }

    @Test fun nothingOverlapsTheNavigationRowWhileAnimatingAbove() {
        for (i in 0..20) {
            val f = geometry(i / 20f, beside = false)
            assertTrue(f.y + f.height <= f.slotHeight)
        }
    }

    @Test fun contentFadesFirstAndReturnsOnlyAtTheEndOfTheReopening() {
        assertEquals(1f, frame(0f).miniAlpha, 0f)
        assertEquals(0f, frame(.3f).miniAlpha, 0f)
        assertTrue(frame(.1f).miniAlpha < 1f && frame(.1f).miniAlpha > 0f)
        // Reopening replays the curve backwards: at 0.7 of the way back the content is still invisible.
        assertEquals(0f, frame(.3f).miniAlpha, 0f)
        assertEquals(1f, frame(0f).miniAlpha, 0f)
    }

    @Test fun containerKeepsItsSizeWhileTheContentFades() {
        val early = frame(.1f)
        assertEquals(360f, early.width, 0f)
        assertEquals(200f, early.height, 0f)
        assertTrue(frame(.6f).width < 360f)
    }

    @Test fun coverTravelsContinuouslyFromMiniPositionToBubblePosition() {
        val start = geometry(0f, beside = true)
        val end = geometry(1f, beside = true)
        assertEquals(10f, start.coverX, 0f); assertEquals(1f, start.coverScale, 0f); assertEquals(12f, start.coverRadius, 0f)
        assertEquals(5f, end.coverX, 0f); assertEquals(5f, end.coverY, 0f)
        assertEquals(46f / 48f, end.coverScale, 1e-6f); assertEquals(23f, end.coverRadius, 0f)
        var previousX = Float.MAX_VALUE
        var previousScale = Float.MAX_VALUE
        for (i in 0..40) {
            val f = geometry(i / 40f, beside = true)
            assertTrue(f.coverX <= previousX && f.coverScale <= previousScale)
            previousX = f.coverX; previousScale = f.coverScale
        }
    }

    @Test fun ringAppearsOnlyNearTheEnd() {
        assertEquals(0f, frame(0f).ringAlpha, 0f)
        assertEquals(0f, frame(.6f).ringAlpha, 0f)
        assertEquals(1f, frame(.9f).ringAlpha, 0f)
        assertEquals(1f, frame(1f).ringAlpha, 0f)
    }

    @Test fun radiusGoesFromRoundedRectangleToCircle() {
        assertEquals(40f, miniMorphRadius(0f, 360f, 200f, 40f, 112f), 0f)
        assertEquals(56f, miniMorphRadius(1f, 112f, 112f, 40f, 112f), 0f)
    }

    @Test fun navigationOpensRoomAtTheSameTimeAsTheShrink() {
        assertEquals(0f, frame(.1f).navigationSpacer, 0f)
        assertEquals(128f, frame(1f).navigationSpacer, 0f)
        assertEquals(0f, frame(.5f, beside = false).navigationSpacer, 0f)
    }
}
