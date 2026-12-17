package com.wave.music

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
    val isOffline: Boolean = false,
    val trackId: String? = null,
    val provider: String? = null,
    val format: String? = null,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val matchKind: String? = null,
    val qualityPreference: PlaybackQualityPreference = PlaybackQualityPreference.Automatic,
    /** Set when Lossless had to use a compressed alternative. */
    val fallbackReason: AudioResolutionReason? = null,
    /** Set when no playable source was selected, so the UI can explain why. */
    val resolutionIssue: AudioResolutionReason? = null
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

    fun apply(
        audioSessionId: Int,
        preset: EqualizerPreset,
        normalizeLoudness: Boolean,
        loudnessDb: Float? = null
    ) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        if (attachedSessionId != audioSessionId) {
            release()
            attachedSessionId = audioSessionId
        }
        applyEqualizer(audioSessionId, preset)
        applyLoudness(audioSessionId, normalizeLoudness, loudnessDb)
    }

    /**
     * Computes real EBU R128 linear volume attenuation from YouTube's `loudnessDb` / `perceptualLoudnessDb`.
     * Loud tracks (`loudnessDb > 0`) are attenuated cleanly (`10^(-dB/20)`); quiet tracks stay at 1.0f
     * and receive gentle makeup gain via [LoudnessEnhancer] instead of clipping.
     */
    fun volumeFactorForLoudness(normalizeLoudness: Boolean, loudnessDb: Float?): Float {
        if (!normalizeLoudness || loudnessDb == null || !loudnessDb.isFinite()) return 1f
        if (loudnessDb <= 0f) return 1f
        return Math.pow(10.0, (-loudnessDb / 20.0)).toFloat().coerceIn(0.25f, 1f)
    }

    private fun applyEqualizer(sessionId: Int, preset: EqualizerPreset) {
        // Drive the pure-Kotlin 64-bit Media3 ParametricEqProcessor directly (immune to OEM HAL quirks).
        ParametricEqProcessor.shared.setPreset(preset)
        // Ensure legacy platform Equalizer stays disabled so presets are never double-applied.
        runCatching { equalizer?.enabled = false }
    }

    private fun applyLoudness(sessionId: Int, enabled: Boolean, loudnessDb: Float?) {
        if (!enabled) {
            runCatching { loudness?.enabled = false }
            return
        }
        // Only apply positive makeup gain when the track is genuinely quieter than reference (loudnessDb < -1 dB),
        // or a modest +160 mB fallback when loudness metadata is absent. Loud tracks are attenuated via player.volume.
        val makeupMb = when {
            loudnessDb == null || !loudnessDb.isFinite() -> 160
            loudnessDb < -1f -> ((-loudnessDb) * 70f).toInt().coerceIn(80, 420)
            else -> 0
        }
        if (makeupMb <= 0) {
            runCatching { loudness?.enabled = false }
            return
        }
        runCatching {
            val enh = loudness ?: LoudnessEnhancer(sessionId).also { loudness = it }
            enh.setTargetGain(makeupMb)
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
