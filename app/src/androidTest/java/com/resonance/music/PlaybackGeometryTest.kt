package com.resonance.music

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlaybackGeometryTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun orbitalFaceAndCoverHaveClearanceAndKeepShapeWhilePaused() {
        compose.onNodeWithTag("orbital-capsule", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Reproduzir Maré de Neon").performClick()
        fun bounds(key: String): Rect = compose.onNodeWithTag(key, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val outer = bounds("orbital-capsule")
        val face = bounds("orbital-face")
        val art = bounds("orbital-artwork")
        val density = compose.activity.resources.displayMetrics.density
        assertTrue("O disco deve ser quadrado", abs(face.width - face.height) <= 1f)
        assertTrue("O disco deve medir 40 dp", abs(face.width / density - 40f) <= .5f)
        assertTrue("A cápsula deve medir 48 dp", abs(outer.height / density - 48f) <= .5f)
        assertTrue("A capa deve medir 48 dp", abs(art.width / density - 48f) <= .5f)
        assertTrue("Capa e controles devem ter a mesma linha central", kotlin.math.abs(outer.center.y - art.center.y) <= 1f)
        assertTrue("A face deve ter folga em todo o perímetro", face.left > outer.left &&
            face.right < outer.right && face.top > outer.top && face.bottom < outer.bottom)
        val slider = bounds("mini-progress")
        assertTrue("O slider do mini player deve ter alvo de 48 dp", abs(slider.height / density - 48f) <= .5f)
        compose.onNodeWithContentDescription("Pausar").performClick()
        assertTrue("Pausa preserva o disco", face == bounds("orbital-face"))
    }
}
