package com.resonance.music

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test

class FloatingNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun navigationUses288DpAtDefaultFontScale() {
        assertNavigationWidth(fontScale = 1f)
    }

    @Test fun navigationUses288DpAtLargeFontScale() {
        assertNavigationWidth(fontScale = 1.5f)
    }

    private fun assertNavigationWidth(fontScale: Float) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                ResonanceTheme {
                    Box(Modifier.requiredWidth(360.dp)) {
                        FloatingNavigation(0, Neutral) {}
                    }
                }
            }
        }
        compose.onNodeWithTag("floating-navigation").assertWidthIsEqualTo(288.dp)
    }

    @Test fun navigationKeepsSelectionOnALightSurface() {
        val palette = contextual(Color(0xFFF5BA31), light = true)
        val selected = mutableIntStateOf(0)
        compose.setContent {
            ResonanceTheme {
                Box(Modifier.fillMaxSize().background(palette.surface).padding(bottom = 36.dp),
                    contentAlignment = Alignment.BottomCenter) {
                    FloatingNavigation(selected.intValue, palette) { selected.intValue = it }
                }
            }
        }
        compose.onNodeWithText("Biblioteca").performClick().assertIsSelected()
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val screenshot = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            instrumentation.targetContext.openFileOutput("v6-navigation-light.png", Context.MODE_PRIVATE).use {
                check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            screenshot.recycle()
        }
    }
}
