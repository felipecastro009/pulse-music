package com.resonance.music

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlaybackGeometryTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun orbitalFaceAndCoverHaveClearanceAndKeepShapeWhilePaused() {
        // assertDoesNotExist passes without any Compose root, so the first required lookup used to be the
        // click and failed with "No compose hierarchies found"; wait for the resumed Home before both.
        compose.waitUntil(timeoutMillis = 10_000) {
            runCatching {
                compose.onAllNodesWithContentDescription("Reproduzir Maré de Neon").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        compose.onNodeWithTag("orbital-capsule", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Reproduzir Maré de Neon").performClick()
        fun bounds(key: String): Rect = compose.onNodeWithTag(key, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val outer = bounds("orbital-capsule")
        val face = bounds("orbital-face")
        val art = bounds("orbital-artwork")
        val density = compose.activity.resources.displayMetrics.density
        // Messages carry the measured values so a device failure names the exact geometry.
        val measured = "densidade=$density cápsula=$outer face=$face capa=$art"
        assertTrue("O disco deve ser quadrado: $measured", abs(face.width - face.height) <= 1f)
        assertTrue("O disco deve medir 40 dp: $measured", abs(face.width / density - 40f) <= .5f)
        assertTrue("A cápsula deve medir 48 dp: $measured", abs(outer.height / density - 48f) <= .5f)
        assertTrue("A capa deve medir 48 dp: $measured", abs(art.width / density - 48f) <= .5f)
        assertTrue("Capa e controles devem ter a mesma linha central: $measured", kotlin.math.abs(outer.center.y - art.center.y) <= 1f)
        assertTrue("A face deve ter folga em todo o perímetro: $measured", face.left > outer.left &&
            face.right < outer.right && face.top > outer.top && face.bottom < outer.bottom)
        val slider = bounds("mini-progress")
        assertTrue("O slider do mini player deve ter alvo de 48 dp: slider=$slider $measured",
            abs(slider.height / density - 48f) <= .5f)
        compose.onNodeWithContentDescription("Pausar").performClick()
        val paused = bounds("orbital-face")
        assertTrue("Pausa preserva o disco: antes=$face depois=$paused",
            abs(face.width - paused.width) <= 1f && abs(face.height - paused.height) <= 1f &&
                abs(face.left - paused.left) <= 1f && abs(face.top - paused.top) <= 1f)
    }
}
