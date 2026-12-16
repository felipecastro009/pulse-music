package com.wave.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashLaunchTest {
    private fun kind(
        firstActivity: Boolean = true,
        recreating: Boolean = false,
        launcher: Boolean = true,
        history: Boolean = false,
        onboarding: Boolean = true,
        reducedMotion: Boolean = false,
        fixture: Boolean = false,
        probe: Boolean = false
    ) = splashLaunchKind(
        firstActivityInProcess = firstActivity,
        recreating = recreating,
        launcherStart = launcher,
        launchedFromHistory = history,
        onboardingCompleted = onboarding,
        reducedMotion = reducedMotion,
        fixture = fixture,
        probe = probe
    )

    @Test fun coldLauncherIsTheOnlyFullOpening() {
        assertEquals(SplashLaunchKind.Full, kind())
        assertEquals(SplashLaunchKind.Reduced, kind(launcher = false))
        assertEquals(SplashLaunchKind.Reduced, kind(history = true))
        assertEquals(SplashLaunchKind.Reduced, kind(firstActivity = false))
        assertEquals(SplashLaunchKind.Reduced, kind(firstActivity = false, launcher = false))
    }

    @Test fun configurationAndGuardsNeverReplayTheOpening() {
        assertEquals(SplashLaunchKind.None, kind(recreating = true))
        assertEquals(SplashLaunchKind.None, kind(onboarding = false))
        assertEquals(SplashLaunchKind.None, kind(reducedMotion = true))
        assertEquals(SplashLaunchKind.None, kind(fixture = true))
        assertEquals(SplashLaunchKind.None, kind(probe = true))
    }

    @Test fun timelineMatchesTheBOpening() {
        assertEquals(0f, splashExpansionProgress(0f), .001f)
        assertEquals(1f, splashExpansionProgress(.52f), .001f)
        assertEquals(1f, splashExpansionProgress(1f), .001f)
        assertEquals(0f, splashWaveFall(.52f), .001f)
        assertEquals(.63f, splashWaveFall(1f), .001f)
        assertEquals(1f, splashReducedPaperAlpha(0f), .001f)
        assertEquals(0f, splashReducedPaperAlpha(1f), .001f)
        assertEquals(1f, splashReducedSymbolAlpha(0f), .001f)
        assertEquals(0f, splashReducedSymbolAlpha(1f), .001f)
        assertTrue(SplashWindowMs in 700..1200)
    }

    @Test fun isolatedSymbolFitsTheNativeSafeCircle() {
        assertTrue(
            "The wave box must fit inside the 192 dp splash mask",
            WaveStartGeometry.symbolDiagonalDp <= WaveStartGeometry.SafeCircleDp / 2f
        )
    }
}
