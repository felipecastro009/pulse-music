package com.resonance.music

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

class FloatingVisibilityTest {
    @Test fun catalogAndImmersiveDestinationsUseOnePolicy() {
        for (tab in 0..2) {
            for (loaded in listOf(false, true)) {
                val visible = FloatingVisibilityRequest(tab, loaded, false, 0f).resolve()
                assertEquals(tab, visible.tab)
                assertEquals(loaded, visible.miniPlayer)
                assertTrue(visible.controlsInteractive)
                val typing = FloatingVisibilityRequest(tab, loaded, true, 0f).resolve()
                assertFalse(typing.hasFooter)
                assertFalse(typing.controlsInteractive)
            }
        }
        assertFalse(FloatingVisibilityRequest(null, true, false, 0f).resolve().hasFooter)
    }

    @Test fun gestureFadesContinuouslyAndKeepsTheMiniPlayerAnchor() {
        for (step in 0..10) {
            val progress = step / 10f
            val visible = FloatingVisibilityRequest(1, true, false, progress).resolve()
            assertEquals(1f - progress, visible.navigationOpacity, .0001f)
            assertTrue(visible.miniPlayer)
            assertEquals(step == 0, visible.controlsInteractive)
        }
    }

    // V9-04-F02: the capsule measured ~308dp; the approved maximum is 288dp at any font scale.
    @Test fun navigationWidthStaysAt288DpAcrossFontScales() {
        for (fontScale in listOf(1f, 1.5f)) {
            val density = Density(2.625f, fontScale)
            for (screen in listOf(360.dp, 412.dp, 600.dp)) {
                val available = with(density) { (screen - 32.dp).roundToPx().toDp() }
                assertEquals(288.dp, FloatingTokens.navigationWidth(available))
            }
        }
        assertEquals(268.dp, FloatingTokens.navigationWidth(268.dp))
    }
}
