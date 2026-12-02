package com.resonance.music

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

/** V9-04-F01: floating labels keep 4.5:1 over the lightest and darkest content behind them. */
class FloatingLabelContrastTest {
    private val backdrops = listOf(Color.White, Color.Black)
    private val edge = SurfaceContinuity(ContinuityMode.Hybrid, 0.dp, 0.dp, 0.dp, Color.Black, Color.Black)

    @Test fun compositionFollowsAlphaBlending() {
        assertEquals(Color.White, Color.Black.copy(alpha = 0f).over(Color.White))
        assertEquals(Color.Black, Color.Black.over(Color.White))
        assertEquals(21f, translucentContrast(Color.Black, Color.White, 1f, Color.Black), .01f)
        assertEquals(1f, translucentContrast(Color.Black, Color.White, 0f, Color.Black), .01f)
    }

    @Test fun optionFKeepsTheMiniPlayerMoreOpaqueThanTheNavigation() {
        assertTrue(edge.navigationOpacity < edge.miniOpacity)
        assertTrue(edge.miniOpacity < 1f)
    }

    @Test fun navigationLabelsKeepAaContrastOverAnyContent() {
        // Graphite capsule for dark pages, cream capsule for light pages, without and with full music pigment.
        // A white seed gives the lightest pigment the palette can produce, which lifts the graphite capsule most.
        val music = listOf(null, Neutral, contextual(Color.White, false), contextual(Color(0xFFE0A020), true))
        val surfaces = listOf(Neutral, Neutral.copy(surface = Color.White)).flatMap { page ->
            music.map { FloatingTokens.navigationSurface(page, it, 1f) }
        }
        surfaces.forEach { surface ->
            // Mirrors FloatingNavigation: idle label ink at 74% alpha over the vertical tonal gradient.
            val ink = if (surface.luminance() < .25f) FloatingTokens.graphiteInk else readableOn(surface)
            val label = ink.copy(alpha = .74f)
            listOf(lerp(surface, ink, .045f), surface).forEach { stop ->
                backdrops.forEach { backdrop ->
                    val ratio = translucentContrast(label, stop, edge.navigationOpacity, backdrop)
                    assertTrue("navegação $surface sobre $backdrop: $ratio", ratio >= 4.5f)
                }
            }
        }
    }

    @Test fun miniPlayerLabelsKeepAaContrastOverAnyContent() {
        listOf(Neutral, FloatingTokens.missingArtwork).forEach { colors ->
            val labels = listOf(colors.ink, lerp(colors.ink, colors.container, .12f))
            listOf(FloatingTokens.miniTop(colors), miniPlayerBase(colors)).forEach { stop ->
                labels.forEach { label ->
                    backdrops.forEach { backdrop ->
                        val ratio = translucentContrast(label, stop, edge.miniOpacity, backdrop)
                        assertTrue("mini player $stop sobre $backdrop: $ratio", ratio >= 4.5f)
                    }
                }
            }
        }
    }
}
