package com.wave.music

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Geometry shared by the native Android 12+ splash icon and the first Compose frame.
 *
 * The isolated wave is the wave from the launcher icon. The native vector
 * `drawable/ic_wave_start_symbol.xml` draws the same two bands in a 288 dp viewport, with the
 * wave box centred at 160 x 93.9075 dp. Keep the control values below and that XML in sync.
 * The box is inside the 192 dp safe circle of a splash icon without an icon background.
 *
 * The Compose opening starts with these bands at [SymbolWidthDp] in the screen centre, then
 * expands them procedurally to the full-width S1 curve; no raster is scaled.
 */
internal object WaveStartGeometry {
    const val SymbolWidthDp = 160f
    const val SymbolHeightDp = 93.9075f
    const val SafeCircleDp = 192f
    const val CrestPeak = .43f
    const val RibbonLift = .042f
    const val RibbonLag = .03f

    /** Top-edge control heights, normalised to the wave box, fitted from the isolated icon art. */
    val CyanStartTop = floatArrayOf(.22085f, -.44125f, .73114f, .04962f)
    val BlueStartTop = floatArrayOf(.47080f, -.39916f, .89794f, .05234f)

    /** The safe-circle check used by the launch tests; the wave box must fit inside the mask. */
    val symbolDiagonalDp: Float
        get() = kotlin.math.sqrt(
            (SymbolWidthDp / 2f) * (SymbolWidthDp / 2f) +
                (SymbolHeightDp / 2f) * (SymbolHeightDp / 2f)
        )
}

/**
 * Reuses two [Path] objects and all control arrays. [ensure] only relayouts on a new size; each
 * frame rebuilds the two control polygons from the start/peak arrays. That keeps allocations out
 * of the splash frame loop and avoids re-decoding anything during startup.
 */
internal class WaveStartRenderer {
    private var width = -1f
    private var height = -1f
    private var symbolWidth = -1f
    private val crestStart = FloatArray(9)
    private val crestPeak = FloatArray(9)
    private val bodyStart = FloatArray(9)
    private val bodyPeak = FloatArray(9)
    private val crest = Path()
    private val body = Path()

    fun ensure(newWidth: Float, newHeight: Float, newSymbolWidth: Float) {
        if (newWidth == width && newHeight == height && newSymbolWidth == symbolWidth) return
        width = newWidth
        height = newHeight
        symbolWidth = newSymbolWidth
        val symbolHeight = newSymbolWidth * (WaveStartGeometry.SymbolHeightDp / WaveStartGeometry.SymbolWidthDp)
        val boxX = (newWidth - newSymbolWidth) / 2f
        val boxY = (newHeight - symbolHeight) / 2f
        val boxBottom = boxY + symbolHeight

        fillStart(
            crestStart, boxX, boxY, newSymbolWidth, symbolHeight, boxBottom,
            WaveStartGeometry.CyanStartTop
        )
        fillStart(
            bodyStart, boxX, boxY, newSymbolWidth, symbolHeight, boxBottom,
            WaveStartGeometry.BlueStartTop
        )

        val crestY = WaveStartGeometry.CrestPeak * newHeight
        val crestLift = .18f * newHeight
        val crestDrop = .19f * newHeight
        val crestEnd = .02f * newHeight
        // Full-width peak: (0,y), (.32W,y-.18H), (.63W,y+.19H), (W,y-.02H), filled to the bottom.
        crestPeak[0] = 0f
        crestPeak[1] = crestY
        crestPeak[2] = .32f * newWidth
        crestPeak[3] = crestY - crestLift
        crestPeak[4] = .63f * newWidth
        crestPeak[5] = crestY + crestDrop
        crestPeak[6] = newWidth
        crestPeak[7] = crestY - crestEnd
        crestPeak[8] = newHeight

        val band = WaveStartGeometry.RibbonLift * newHeight
        val lag = WaveStartGeometry.RibbonLag * newWidth
        bodyPeak[0] = 0f
        bodyPeak[1] = crestY + band
        bodyPeak[2] = .32f * newWidth + lag
        bodyPeak[3] = crestY + band - crestLift
        bodyPeak[4] = .63f * newWidth + lag
        bodyPeak[5] = crestY + band + crestDrop
        bodyPeak[6] = newWidth
        bodyPeak[7] = crestY + band - crestEnd
        bodyPeak[8] = newHeight
    }

    private fun fillStart(
        out: FloatArray,
        boxX: Float,
        boxY: Float,
        boxW: Float,
        boxH: Float,
        boxBottom: Float,
        top: FloatArray
    ) {
        out[0] = boxX
        out[1] = boxY + top[0] * boxH
        out[2] = boxX + .32f * boxW
        out[3] = boxY + top[1] * boxH
        out[4] = boxX + .63f * boxW
        out[5] = boxY + top[2] * boxH
        out[6] = boxX + boxW
        out[7] = boxY + top[3] * boxH
        out[8] = boxBottom
    }

    fun draw(scope: DrawScope, expansion: Float, fallDy: Float, crestColor: Color, bodyColor: Color) {
        val e = expansion.coerceIn(0f, 1f)
        drawBand(scope, crest, crestStart, crestPeak, e, fallDy, crestColor)
        drawBand(scope, body, bodyStart, bodyPeak, e, fallDy, bodyColor)
    }

    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun drawBand(
        scope: DrawScope,
        path: Path,
        start: FloatArray,
        peak: FloatArray,
        e: Float,
        fallDy: Float,
        color: Color
    ) {
        val x0 = mix(start[0], peak[0], e)
        val y0 = mix(start[1], peak[1], e) + fallDy
        val x1 = mix(start[2], peak[2], e)
        val y1 = mix(start[3], peak[3], e) + fallDy
        val x2 = mix(start[4], peak[4], e)
        val y2 = mix(start[5], peak[5], e) + fallDy
        val x3 = mix(start[6], peak[6], e)
        val y3 = mix(start[7], peak[7], e) + fallDy
        val bottom = mix(start[8], peak[8], e) + fallDy
        path.reset()
        path.moveTo(x0, y0)
        path.cubicTo(x1, y1, x2, y2, x3, y3)
        path.lineTo(x3, bottom)
        path.lineTo(x0, bottom)
        path.close()
        scope.drawPath(path, color)
    }
}
