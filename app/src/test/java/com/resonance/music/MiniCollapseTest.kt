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
    // Units are arbitrary pixels: pill 360 x 200, bubble 112, gap 16, navigation row 120 tall.
    private fun frame(p: Float, beside: Boolean = true) =
        miniMorphFrame(p, 360f, 360f, 200f, 112f, 16f, 16f, beside, 120f, 40f)

    @Test fun startIsTheFullPillAboveTheBar() {
        val f = frame(0f)
        assertEquals(360f, f.width, 0f); assertEquals(200f, f.height, 0f)
        assertEquals(0f, f.x, 0f); assertEquals(0f, f.y, 0f); assertEquals(216f, f.slotHeight, 0f)
        assertEquals(1f, f.miniAlpha, 0f); assertEquals(0f, f.bubbleAlpha, 0f); assertEquals(0f, f.ringAlpha, 0f)
        assertEquals(0f, f.cookie, 0f); assertEquals(0f, f.labelHidden, 0f); assertEquals(0f, f.navigationSpacer, 0f)
        assertEquals(10f, f.coverX, 0f); assertEquals(10f, f.coverY, 0f); assertEquals(1f, f.coverScale, 0f)
    }

    @Test fun endIsTheBubbleBesideTheBarCenteredOnIt() {
        val f = frame(1f)
        assertEquals(112f, f.width, 0f); assertEquals(112f, f.height, 0f)
        assertEquals(248f, f.x, 0f)
        // Bar center: slot 216 plus half of 120.
        assertEquals(276f, f.y + f.height / 2f, 0f)
        assertEquals(216f, f.slotHeight, 0f); assertEquals(128f, f.navigationSpacer, 0f)
        assertEquals(5f, f.coverX, 0f); assertEquals(5f, f.coverY, 0f)
        assertEquals(102f / 48f, f.coverScale, 1e-6f)
        assertEquals(0f, f.miniAlpha, 0f); assertEquals(1f, f.bubbleAlpha, 0f)
        assertEquals(1f, f.ringAlpha, 0f); assertEquals(1f, f.cookie, 0f); assertEquals(1f, f.labelHidden, 0f)
        assertEquals(56f, f.radius, 0f)
    }

    @Test fun theRightEdgeStaysOnTheEndMargin() {
        for (i in 0..40) { val f = frame(i / 40f); assertEquals(360f, f.x + f.width, 1e-3f) }
    }

    @Test fun theLabelIsGoneBeforeTheBarHasNarrowedMuch() {
        assertEquals(1f, frame(.12f).labelHidden, 0f)
        assertTrue(frame(.06f).labelHidden in .1f..0.9f)
        assertTrue(frame(.12f).navigationSpacer < .6f * 128f)
    }

    @Test fun contentFadesBetween5And25PercentAndIsOnlyClippedInBetween() {
        assertEquals(1f, frame(.05f).miniAlpha, 0f)
        assertEquals(0f, frame(.25f).miniAlpha, 0f)
        assertEquals(.5f, frame(.15f).miniAlpha, 1e-6f)
    }

    @Test fun pillShrinksFastAtFirstAndIsACircleAt45Percent() {
        assertTrue(frame(.2f).width < 360f - .7f * (360f - 112f))
        assertEquals(112f, frame(.45f).width, 1e-3f)
        assertEquals(112f, frame(.45f).height, 1e-3f)
        assertEquals(56f, frame(.45f).radius, 1e-3f)
        var previous = Float.MAX_VALUE
        for (i in 0..40) { val w = frame(i / 40f).width; assertTrue(w <= previous); previous = w }
    }

    @Test fun theCenterHeightHoldsDuringTheShrinkThenDescendsWithoutGoingBack() {
        for (i in 0..16) { val f = frame(i / 40f); assertEquals(100f, f.y + f.height / 2f, 1e-3f) }
        var previous = 0f
        for (i in 16..40) {
            val center = frame(i / 40f).let { it.y + it.height / 2f }
            assertTrue(center >= previous); previous = center
        }
        assertEquals(276f, previous, 1e-3f)
    }

    @Test fun theCoverSlidesToTheOtherEndOfTheTrackOnlyBetween15And45Percent() {
        assertEquals(10f, frame(.15f).coverX, 1e-4f)
        assertEquals(5f, frame(.45f).coverX, 1e-4f)
        val mid = frame(.3f)
        // Still travelling: the cover sits well inside the shrinking pill, not at an edge.
        assertTrue(mid.coverX > 10f)
        assertTrue(mid.coverX + 48f * mid.coverScale < mid.width)
    }

    @Test fun theRingAppearsLateAndTheCookieLast() {
        assertEquals(0f, frame(.8f).ringAlpha, 0f); assertEquals(1f, frame(1f).ringAlpha, 0f)
        assertEquals(0f, frame(.7f).ringAlpha, 0f)
        assertEquals(0f, frame(.8f).cookie, 0f); assertEquals(1f, frame(1f).cookie, 0f)
        assertEquals(0f, frame(.7f).cookie, 0f)
    }

    @Test fun overshootIsClamped() {
        assertEquals(frame(1f), frame(1.08f)); assertEquals(frame(0f), frame(-0.05f))
    }

    @Test fun theShellCoversTheContainerBeforeTheContentFades() {
        assertEquals(1f, frame(.05f).bubbleAlpha, 0f)
        for (i in 0..20) { val f = frame(i / 20f); assertTrue(maxOf(f.miniAlpha, f.bubbleAlpha) >= .5f) }
    }

    @Test fun theLineAboveKeepsTheBubbleInsideItsSlot() {
        val end = frame(1f, beside = false)
        assertEquals(0f, end.y, 0f); assertEquals(128f, end.slotHeight, 0f); assertEquals(0f, end.navigationSpacer, 0f)
        for (i in 0..20) { val f = frame(i / 20f, beside = false); assertTrue(f.y + f.height <= f.slotHeight) }
    }

    @Test fun expandedPillSitsExactlyAboveTheBar() {
        for (beside in listOf(true, false)) {
            val f = frame(0f, beside)
            assertEquals(f.slotHeight, f.y + f.height + 16f, 0f)
        }
    }

    // Time to progress: the app animates p with a 360 ms FastOutSlowIn tween.
    private fun at(ms: Int): Float = MiniMorphEasing.transform(ms / MiniMorphDurationMs.toFloat())

    @Test fun theTweenReproducesTheCaptureTiming() {
        // Cider: label and pill start at 1.40 s, pill is a circle by ~1.56 s, circle lands by 1.72 s, settled at ~1.76 s.
        assertEquals(360, MiniMorphDurationMs)
        assertEquals(0f, at(0), 0f)
        assertTrue(at(120) in .35f..0.47f)
        assertTrue(at(360) >= .97f)
        assertTrue(at(120) >= .4f * .9f)
        var previous = 0f
        for (ms in 0..360 step 10) { assertTrue(at(ms) >= previous); assertTrue(at(ms) <= 1f); previous = at(ms) }
    }

    @Test fun theShrinkIsDoneAroundAThirdOfTheDurationAndTheDescentLastsUntilTheEnd() {
        // Shrink finishes at p = 0.45, which the easing reaches before 160 ms; the descent starts at 0.40.
        assertTrue(at(160) >= .45f)
        assertTrue(at(110) < .40f)
        assertEquals(0f, frame(at(110)).y + frame(at(110)).height / 2f - 100f, 1e-3f)
        assertTrue(frame(at(250)).y + frame(at(250)).height / 2f > 100f)
    }

    @Test fun theOutlineProgressStartsAtTheTopmostSampleNearTheCenter() {
        val xs = floatArrayOf(10f, 20f, 30f, 40f, 50f)
        val ys = floatArrayOf(5f, 0f, 0f, 3f, 8f)
        assertEquals(2, cookieTopIndex(xs, ys, 28f))
        assertEquals(1, cookieTopIndex(xs, ys, 21f))
    }

    @Test fun clockwiseProgressStartsAtTheTopAndWrapsPastTheEnd() {
        assertTrue(cookieProgressRanges(100f, 30f, 0f, true).isEmpty())
        assertEquals(listOf(30f to 55f), cookieProgressRanges(100f, 30f, .25f, true))
        assertEquals(listOf(30f to 100f, 0f to 30f), cookieProgressRanges(100f, 30f, 1f, true))
        assertEquals(listOf(30f to 100f, 0f to 5f), cookieProgressRanges(100f, 30f, .75f, true))
    }

    @Test fun counterclockwiseWindingStillCoversTheSameFractionFromTheTop() {
        assertEquals(listOf(5f to 30f), cookieProgressRanges(100f, 30f, .25f, false))
        assertEquals(listOf(0f to 30f, 70f to 100f), cookieProgressRanges(100f, 30f, .6f, false))
        val total = cookieProgressRanges(100f, 30f, .6f, false).sumOf { (a, b) -> (b - a).toDouble() }
        assertEquals(60.0, total, 1e-6)
    }
}
