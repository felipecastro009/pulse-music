package com.resonance.music

import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi

enum class AudioQuality { High, Normal, DataSaver }

enum class EqualizerPreset { Off, Studio, BassBoost, Vocal, Acoustic }

internal data class AudioStreamInfo(
    val codec: String,
    val bitrateKbps: Int,
    val isOffline: Boolean = false
) {
    val label: String
        get() = buildList {
            if (isOffline) add("OFFLINE")
            if (codec.isNotBlank()) add(codec.uppercase())
            if (bitrateKbps > 0) add("$bitrateKbps KBPS")
        }.joinToString(" · ")
}

/**
 * Wraps Android's native hardware-accelerated [Equalizer] and [LoudnessEnhancer] attached to ExoPlayer's audio session.
 * All operations are guarded so OEM audio HAL quirks can never crash playback.
 */
@OptIn(UnstableApi::class)
internal class AudioEffectsController {
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var equalizer: Equalizer? = null
    private var loudness: LoudnessEnhancer? = null

    fun apply(audioSessionId: Int, preset: EqualizerPreset, normalizeLoudness: Boolean) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        if (attachedSessionId != audioSessionId) {
            release()
            attachedSessionId = audioSessionId
        }
        applyEqualizer(audioSessionId, preset)
        applyLoudness(audioSessionId, normalizeLoudness)
    }

    private fun applyEqualizer(sessionId: Int, preset: EqualizerPreset) {
        if (preset == EqualizerPreset.Off) {
            runCatching { equalizer?.enabled = false }
            return
        }
        runCatching {
            val eq = equalizer ?: Equalizer(0, sessionId).also { equalizer = it }
            val bands = eq.numberOfBands.toInt()
            if (bands <= 0) return
            val range = eq.bandLevelRange
            val minLevel = range[0].toInt()
            val maxLevel = range[1].toInt()
            // Normalized 5-band curves in millibels (-1f..+1f scaled gently to +/- 450 mB for clean studio sound)
            val curve = when (preset) {
                EqualizerPreset.Off -> floatArrayOf(0f, 0f, 0f, 0f, 0f)
                EqualizerPreset.Studio -> floatArrayOf(0.25f, 0.10f, 0.0f, 0.18f, 0.30f)
                EqualizerPreset.BassBoost -> floatArrayOf(0.85f, 0.50f, 0.05f, 0.0f, 0.10f)
                EqualizerPreset.Vocal -> floatArrayOf(-0.25f, 0.10f, 0.55f, 0.45f, 0.10f)
                EqualizerPreset.Acoustic -> floatArrayOf(0.35f, 0.20f, 0.10f, 0.30f, 0.40f)
            }
            for (b in 0 until bands) {
                val mappedIdx = ((b.toFloat() / (bands - 1).coerceAtLeast(1)) * (curve.size - 1)).toInt()
                    .coerceIn(0, curve.lastIndex)
                val targetMb = (curve[mappedIdx] * 450f).toInt().coerceIn(minLevel, maxLevel).toShort()
                eq.setBandLevel(b.toShort(), targetMb)
            }
            eq.enabled = true
        }
    }

    private fun applyLoudness(sessionId: Int, enabled: Boolean) {
        if (!enabled) {
            runCatching { loudness?.enabled = false }
            return
        }
        runCatching {
            val enh = loudness ?: LoudnessEnhancer(sessionId).also { loudness = it }
            // Gentle +280 mB studio loudness lift without clipping
            enh.setTargetGain(280)
            enh.enabled = true
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { loudness?.release() }
        equalizer = null
        loudness = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }
}
