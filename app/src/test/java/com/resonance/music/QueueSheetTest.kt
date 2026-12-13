package com.resonance.music

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueSheetTest {
    @Test fun slowDragClosesOnlyPastTheThreshold() {
        assertFalse(queueSheetCloses(.20f, 0f))
        assertTrue(queueSheetCloses(.30f, 0f))
    }

    @Test fun flingDecidesByDirectionEvenOverAShortDrag() {
        assertTrue(queueSheetCloses(.05f, PlayerFlingFractionVelocity + .1f))
        assertFalse(queueSheetCloses(.60f, -PlayerFlingFractionVelocity - .1f))
    }

    @Test fun sheetCoversAboutThreeQuartersAndLeavesRoomForTheHeader() {
        assertEquals(720f, queueSheetHeight(1000.dp, 264.dp).value, .01f)
        assertEquals(636f, queueSheetHeight(900.dp, 264.dp).value, .01f)
        assertEquals(500f, queueSheetHeight(764.dp, 264.dp).value, .01f)
        // Never below half of the screen, even when the header reserve would shrink it further.
        assertEquals(250f, queueSheetHeight(500.dp, 264.dp).value, .01f)
    }

    @Test fun regularPlayerLeavesBeforeTheHeaderArrives() {
        assertEquals(1f, queuePlayerAlpha(0f), 0f)
        assertEquals(0f, queuePlayerAlpha(.46f), 0f)
        assertEquals(0f, queueHeaderAlpha(.45f), 0f)
        assertEquals(1f, queueHeaderAlpha(1f), 0f)
        for (open in listOf(0f, .2f, .45f, .6f, 1f)) assertTrue(queuePlayerAlpha(open) == 0f || queueHeaderAlpha(open) == 0f)
    }
}
