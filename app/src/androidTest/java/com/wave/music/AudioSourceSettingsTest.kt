package com.wave.music

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSourceSettingsTest {
    @Test fun sourcePreferencesPersistAndNeverLeaveZeroSources() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteSharedPreferences("audio_sources")
        try {
            val store = AudioSourceSettingsStore(context)
            assertEquals(
                listOf(AudioSourceId.Downloads, AudioSourceId.LocalFiles, AudioSourceId.YouTubeMusic),
                store.settings.value.order
            )
            store.setOrder(listOf(AudioSourceId.YouTubeMusic, AudioSourceId.LocalFiles, AudioSourceId.Downloads))
            store.setQuality(PlaybackQualityPreference.Lossless)
            store.setLosslessOnlyOnWifi(false)
            store.setAllowFallback(false)
            store.setPrioritizeFastStart(false)
            store.setShowQualityInfo(false)
            assertTrue(store.setEnabled(AudioSourceId.Downloads, false))
            assertTrue(store.setEnabled(AudioSourceId.LocalFiles, false))
            assertFalse(store.setEnabled(AudioSourceId.YouTubeMusic, false))

            val reopened = AudioSourceSettingsStore(context)
            val persisted = reopened.settings.value
            assertEquals(
                listOf(AudioSourceId.YouTubeMusic, AudioSourceId.LocalFiles, AudioSourceId.Downloads),
                persisted.order
            )
            assertEquals(setOf(AudioSourceId.YouTubeMusic), persisted.enabled)
            assertEquals(PlaybackQualityPreference.Lossless, persisted.quality)
            assertFalse(persisted.losslessOnlyOnWifi)
            assertFalse(persisted.allowFallback)
            assertFalse(persisted.prioritizeFastStart)
            assertFalse(persisted.showQualityInfo)
        } finally {
            context.deleteSharedPreferences("audio_sources")
        }
    }
}
