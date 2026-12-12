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
        assertTrue(frame(.12f).navigationSpacer < .35f * 128f)
    }

    @Test fun contentFadesBetween10And30PercentAndIsOnlyClippedInBetween() {
        assertEquals(1f, frame(.1f).miniAlpha, 0f)
        assertEquals(0f, frame(.3f).miniAlpha, 0f)
        assertEquals(.5f, frame(.2f).miniAlpha, 1e-6f)
    }

    @Test fun pillShrinksFastAtFirstAndIsACircleAt55Percent() {
        assertTrue(frame(.2f).width < 360f - .5f * (360f - 112f))
        assertEquals(112f, frame(.55f).width, 1e-3f)
        assertEquals(112f, frame(.55f).height, 1e-3f)
        assertEquals(56f, frame(.55f).radius, 1e-3f)
        var previous = Float.MAX_VALUE
        for (i in 0..40) { val w = frame(i / 40f).width; assertTrue(w <= previous); previous = w }
    }

    @Test fun theCenterHeightHoldsDuringTheShrinkThenDescendsWithoutGoingBack() {
        for (i in 0..20) { val f = frame(i / 40f); assertEquals(100f, f.y + f.height / 2f, 1e-3f) }
        var previous = 0f
        for (i in 20..40) {
            val center = frame(i / 40f).let { it.y + it.height / 2f }
            assertTrue(center >= previous); previous = center
        }
        assertEquals(276f, previous, 1e-3f)
    }

    @Test fun theCoverSlidesToTheOtherEndOfTheTrackOnlyBetween25And55Percent() {
        assertEquals(10f, frame(.25f).coverX, 1e-4f)
        assertEquals(5f, frame(.55f).coverX, 1e-4f)
        val mid = frame(.4f)
        // Still travelling: the cover sits well inside the shrinking pill, not at an edge.
        assertTrue(mid.coverX > 10f)
        assertTrue(mid.coverX + 48f * mid.coverScale < mid.width)
    }

    @Test fun theRingAppearsLateAndTheCookieLast() {
        assertEquals(0f, frame(.6f).ringAlpha, 0f); assertEquals(1f, frame(.85f).ringAlpha, 0f)
        assertEquals(0f, frame(.8f).cookie, 0f); assertEquals(1f, frame(1f).cookie, 0f)
        assertEquals(0f, frame(.7f).cookie, 0f)
    }

    @Test fun overshootIsClamped() {
        assertEquals(frame(1f), frame(1.08f)); assertEquals(frame(0f), frame(-0.05f))
    }

    @Test fun theShellCoversTheContainerBeforeTheContentFades() {
        assertEquals(1f, frame(.1f).bubbleAlpha, 0f)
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

    // Underdamped spring step response (mass 1), used by the app with stiffness 200 and damping ratio 0.9.
    private fun spring(t: Float): Float {
        val k = 200f; val z = .9f
        val w = kotlin.math.sqrt(k); val d = w * kotlin.math.sqrt(1f - z * z); val a = z * w
        return (1f - kotlin.math.exp(-a * t) * (kotlin.math.cos(d * t) + a / d * kotlin.math.sin(d * t)))
    }

    @Test fun theSpringReproducesTheCaptureTimingWithoutOvershoot() {
        // Cider: label starts at 1.40 s, pill is a circle by 1.56 s, circle lands by 1.72 s, all settled by 1.76 s.
        assertTrue(spring(.04f) in .08f..0.16f)
        assertTrue(spring(.12f) in .4f..1f)
        assertTrue(spring(.32f) >= .95f)
        assertTrue(spring(.36f) >= .97f)
        var peak = 0f
        for (i in 0..100) peak = maxOf(peak, spring(i * .01f))
        assertTrue(peak <= 1.005f)
    }
}
