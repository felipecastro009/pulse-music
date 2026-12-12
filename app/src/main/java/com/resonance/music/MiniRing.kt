package com.resonance.music

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Whole waves around the circle, so the wavy arc closes without a seam at 100%. Wavelength is measured on the circumference. */
internal fun ringWaveCount(radius: Float, wavelength: Float): Int =
    (2f * PI.toFloat() * radius / wavelength).roundToInt().coerceAtLeast(1)

/** Same rule as the mini player wave: it grows over the first wavelength of played arc and is flat before that. */
internal fun ringAmplitude(arcLength: Float, wavelength: Float, maxAmplitude: Float): Float =
    maxAmplitude * min(arcLength / wavelength, 1f).coerceAtLeast(0f)

/**
 * Point of the played arc at [fraction] of the full circle (0 = top, clockwise). The radial offset is a sine over
 * [waves] whole periods moved by [phase], tapered to zero over [taper] pixels of arc at both ends like the mini
 * player wave. [sweep] is the played fraction of the circle and [amplitude] the radial peak in pixels.
 */
internal fun ringWavePoint(
    centerX: Float, centerY: Float, radius: Float, amplitude: Float, waves: Int,
    fraction: Float, sweep: Float, phase: Float, taper: Float
): Offset {
    val circumference = 2f * PI.toFloat() * radius
    val position = fraction * circumference
    val length = sweep * circumference
    val envelope = if (taper <= 0f) 1f else minOf(1f, position / taper, (length - position) / taper).coerceAtLeast(0f)
    val r = radius + amplitude * envelope * sin(waves * 2f * PI.toFloat() * fraction - phase)
    val angle = -PI.toFloat() / 2f + 2f * PI.toFloat() * fraction
    return Offset(centerX + r * cos(angle), centerY + r * sin(angle))
}
