package com.resonance.music

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

/** P2: main screens inherit the playing track's accent, always at 4.5:1 against the page surfaces. */
class ScreenAccentTest {
    private val seeds = listOf(0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFF00, 0xFF00FFFF, 0xFFFF00FF,
        0xFFE0A020, 0xFFFFFFFF, 0xFF808080).map { Color(it) }
    private val palettes = seeds.flatMap { listOf(contextual(it, true), contextual(it, false)) }
    private val music = palettes + Neutral + FloatingTokens.missingArtwork
    private val pages = listOf(NeutralLight, NeutralDark)

    @After fun restoreTheme() { isAppLightTheme = false }

    @Test fun contrastMatchesWcagReferenceValues() {
        assertEquals(21f, contrast(Color.Black, Color.White), .01f)
        assertEquals(1f, contrast(Color.White, Color.White), .001f)
    }

    @Test fun screenAccentKeepsAaAgainstSurfaceAndContainerInBothThemes() {
        for (page in pages) for (tones in music) {
            val accent = screenAccent(tones, true, page)
            assertTrue(contrast(accent, page.surface) >= 4.5f)
            assertTrue(contrast(accent, page.container) >= 4.5f)
        }
    }

    @Test fun passingTrackAccentIsKeptUntouched() {
        val page = NeutralLight
        val accent = Color(0xFF8A1010)
        assertEquals(accent, screenAccent(Tones(page.surface, page.container, page.ink, accent, Color.White), true, page))
    }

    @Test fun withoutMediaTheNeutralAccentIsUsed() {
        isAppLightTheme = false
        assertEquals(Neutral.accent, screenAccent(null, false))
        assertEquals(NeutralDark.accent, screenAccent(contextual(Color.Red, false), false))
        isAppLightTheme = true
        assertEquals(NeutralLight.accent, screenAccent(null, false))
        assertEquals(NeutralLight.accent, screenAccent(null, true))
    }

    @Test fun accentTextReachesAaOnTonalBackgrounds() {
        for (tones in music) {
            val background = lerp(tones.container, tones.accent, .3f)
            val ink = tones.ink
            val text = accentText(tones.accent, background, ink)
            assertTrue("$tones -> ${contrast(text, background)}", contrast(text, background) >= 4.5f)
        }
    }
}
