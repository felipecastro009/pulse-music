package com.wave.music

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CompactLayoutTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun orbitalKeepsArtworkAndActionsAt320DpWithLargeText() {
        val model = ViewModelProvider(compose.activity)[MusicModel::class.java]
        val density = compose.activity.resources.displayMetrics.density
        val playerProgress = mutableStateOf(0f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density, 1.5f)) {
                WaveTheme {
                    Box(Modifier.width(320.dp)) {
                        MiniPlayer(model, Playback(listOf(DemoFixtures(model.catalog).longTitle)), Neutral,
                            {}, Modifier, playerProgress, false, {}, {}, {}, {}, false)
                    }
                }
            }
        }
        val cover = compose.onNodeWithTag("orbital-artwork", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val area = compose.onNodeWithTag("orbital-capsule", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(cover.right < area.left)
        compose.onNodeWithContentDescription("Reproduzir").assertIsDisplayed()
        compose.onNodeWithContentDescription("Próxima faixa").assertIsDisplayed()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            instrumentation.targetContext.openFileOutput("v8-compact-320.png", Context.MODE_PRIVATE).use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            bitmap.recycle()
        }
    }
}
