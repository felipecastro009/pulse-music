package com.resonance.music

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import kotlin.math.PI
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawOutline
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val cookieMorph by lazy { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }

/** The normalized Material shape morph scaled to the layer size. */
private class MorphShape(val morph: Morph, val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress)
        path.transform(android.graphics.Matrix().apply { setScale(size.width, size.height) })
        return Outline.Generic(path.asComposePath())
    }
}

/** Rounded rectangle until the circle is complete, then the circle morphs into the Material cookie shape. */
internal fun miniBubbleShape(radius: Float, cookie: Float): Shape =
    if (cookie > 0f) MorphShape(cookieMorph, cookie) else RoundedCornerShape(radius)

private class MorphClip(val width: Float, val height: Float, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rounded(RoundRect(Rect(0f, 0f, width, height), CornerRadius(radius)))
}

internal val MiniPlayerMaxWidth = 440.dp
internal val MiniSlotGap = 8.dp
private val MiniMinContentWidth = 164.dp
private val MiniCoverInset = FloatingTokens.miniInset
private val BubbleCoverInset = 6.dp
private val RingThickness = 2.5.dp
private val RingAmplitude = 1.25.dp
private val RingInset = .5.dp

/**
 * Surface of the morphing container: the translucent mini player background that grows into the bubble. The
 * corner radius is derived from [progress] while drawing, so nothing recomposes during the animation.
 */
@Composable
internal fun MiniPlayerShell(
    progress: State<Float>, playback: Playback, colors: Tones, fraction: State<Float>, onOpen: () -> Unit, interactive: Boolean
) {
    val continuity = LocalSurfaceContinuity.current
    val glass = continuity.floatingGlass && miniLabelsLegible(colors, continuity.miniOpacity)
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val openLabel = stringResource(R.string.open_player)
    val label = openLabel + ", " + playback.track.title
    val percent = remember { java.text.NumberFormat.getPercentInstance() }
    Box(
        Modifier.fillMaxSize().testTag("mini-bubble")
            .tonalTranslucency(FloatingTokens.miniTop(colors), miniPlayerBase(colors),
                if (glass) continuity.miniOpacity else if (continuity.enabled) MiniTranslucency else 1f, tonalVeil = !glass, pill = true)
            .drawWithContent {
                drawContent()
                val cookie = miniCookieProgress(progress.value)
                val half = .5.dp.toPx()
                if (cookie > 0f) {
                    val outline = miniBubbleShape(0f, cookie).createOutline(size, layoutDirection, this)
                    drawOutline(outline, colors.ink.copy(alpha = .11f), style = Stroke(1.dp.toPx()))
                } else {
                    val radius = miniMorphRadius(progress.value, size.width, size.height,
                        FloatingTokens.miniRadius.toPx(), MiniBubbleSize.toPx())
                    drawRoundRect(colors.ink.copy(alpha = .11f), Offset(half, half),
                        Size(size.width - half * 2, size.height - half * 2), CornerRadius(radius),
                        style = Stroke(1.dp.toPx()))
                }
            }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = interactive,
                onClickLabel = openLabel, onClick = onOpen)
            .then(if (interactive) Modifier.semantics {
                contentDescription = label + ", " + percent.format(fraction.value.coerceIn(0f, 1f).toDouble())
            } else Modifier.clearAndSetSemantics { })
    )
}

/**
 * Track progress around the bubble cover, in the mini player's wave language: the played arc is a wave that grows
 * over the first wavelength and flattens while paused or with reduced motion, the rest is a dotted track. Starts
 * at the top and runs clockwise. Colors, dash pattern, amplitude animation and phase speed match
 * ExpressiveProgress; the radius leaves room for the amplitude between the cover and the bubble edge.
 */
@Composable
internal fun MiniProgressRing(colors: Tones, fraction: State<Float>, playing: Boolean) {
    val wave = MotionSystem.decorative(playing)
    val amplitude by animateFloatAsState(
        if (wave) 1f else 0f, if (MotionSystem.reducedMotion()) snap() else tween(MotionSystem.state), label = "ring-amplitude"
    )
    val previousPhase = remember { FloatArray(1) }
    val phase = if (wave) rememberInfiniteTransition(label = "ring-wave").animateFloat(
        0f, 6.2831855f, infiniteRepeatable(tween(1050, easing = LinearEasing)), label = "ring-phase"
    ) else null
    val density = LocalDensity.current
    val dots = remember(density) {
        with(density) { PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 3.dp.toPx())) }
    }
    val path = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        val stroke = RingThickness.toPx()
        val radius = size.minDimension / 2f - RingInset.toPx() - stroke / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val circumference = 2f * PI.toFloat() * radius
        val wavelength = 28.dp.toPx()
        val waves = ringWaveCount(radius, wavelength)
        val played = fraction.value.coerceIn(0f, 1f)
        val arcLength = played * circumference
        val currentPhase = phase?.value?.also { previousPhase[0] = it } ?: previousPhase[0]
        // Dotted remaining track, after a 4 dp gap like the mini player.
        val gapFraction = (4.dp.toPx() / circumference).coerceAtMost(1f - played)
        val remainingStart = played + gapFraction
        if (remainingStart < 1f) drawArc(
            colors.ink.copy(alpha = .42f), -90f + 360f * remainingStart, 360f * (1f - remainingStart), false,
            Offset(center.x - radius, center.y - radius), Size(radius * 2f, radius * 2f),
            style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, pathEffect = dots)
        )
        if (arcLength > 0f) {
            val maxAmplitude = RingAmplitude.toPx() * amplitude
            val peak = ringAmplitude(arcLength, wavelength, maxAmplitude)
            val taper = minOf(9.dp.toPx(), arcLength * .36f)
            val steps = (arcLength / 3.dp.toPx()).toInt().coerceAtLeast(2)
            path.rewind()
            for (step in 0..steps) {
                val f = played * step / steps
                val point = ringWavePoint(center.x, center.y, radius, peak, waves, f, played, currentPhase, taper)
                if (step == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            drawPath(path, colors.accent, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

/** The one cover shown while the morph runs; it travels and scales instead of being swapped for a second image. */
@Composable
internal fun MiniMorphCover(playback: Playback, colors: Tones) {
    val track = playback.track
    Crossfade(
        track.artwork to track.record.artworkUrl,
        animationSpec = MotionSystem.tweenSpec(MotionSystem.color),
        label = "mini-morph-art"
    ) { (art, url) -> PlaybackArtwork(art, Modifier.fillMaxSize(), 0.dp, colors, url) }
}

/**
 * One container for the mini player and its bubble, driven by a single [progress] (0 = mini, 1 = bubble) that is
 * read only in layout and layer lambdas, so the animation never recomposes. Layers from the bottom: the shell,
 * the mini player (measured at full width and clipped by the shrinking shell, fading out first), the traveling
 * cover and the progress ring. The mini is dropped from composition once it is fully transparent.
 */
@Composable
internal fun MiniPlayerMorph(
    progress: State<Float>, collapsed: Boolean, beside: Boolean, navigationHeight: State<Int>,
    miniHeight: MutableIntState, modifier: Modifier = Modifier,
    shell: @Composable (interactive: Boolean) -> Unit, cover: @Composable () -> Unit,
    ring: @Composable () -> Unit, mini: @Composable (coverHidden: Boolean) -> Unit
) {
    val miniShown by remember { derivedStateOf { progress.value < .25f } }
    val shellShown by remember { derivedStateOf { progress.value > .001f } }
    val ringShown by remember { derivedStateOf { progress.value > .55f } }
    val interactive by remember { derivedStateOf { progress.value >= .25f } }
    // The overlay cover also stays up briefly after the reopening, until the mini's own cover has been drawn.
    var holdCover by remember { mutableStateOf(false) }
    val settled by remember { derivedStateOf { progress.value <= .001f } }
    LaunchedEffect(settled) {
        if (settled) { delay(300); holdCover = false } else holdCover = true
    }
    Layout(
        content = {
            if (shellShown) Box(Modifier.layoutId("shell")) { shell(collapsed || interactive) }
            if (miniShown) Box(Modifier.layoutId("mini").onSizeChanged { miniHeight.intValue = it.height }) {
                mini(shellShown || holdCover)
            }
            // Composed from the start so its image is loaded long before the morph begins (no placeholder flash).
            Box(Modifier.layoutId("cover")) { cover() }
            if (ringShown) Box(Modifier.layoutId("ring")) { ring() }
        },
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)
    ) { measurables, constraints ->
        val availableWidth = constraints.maxWidth
        val miniWidth = minOf(availableWidth, MiniPlayerMaxWidth.roundToPx())
        val bubbleSize = MiniBubbleSize.roundToPx()
        val coverSize = FloatingTokens.miniArtworkSize.roundToPx()
        fun find(id: String) = measurables.firstOrNull { it.layoutId == id }
        val frame = miniMorphFrame(
            progress.value, availableWidth.toFloat(), miniWidth.toFloat(), miniHeight.intValue.toFloat(),
            bubbleSize.toFloat(), MiniSlotGap.toPx(), MiniBubbleGap.toPx(),
            beside, navigationHeight.value.toFloat(), FloatingTokens.miniRadius.toPx(),
            miniCover = coverSize.toFloat(), miniCoverInset = MiniCoverInset.toPx(),
            bubbleCoverInset = BubbleCoverInset.toPx(), miniCoverRadius = FloatingTokens.miniArtworkRadius.toPx()
        )
        val width = frame.width.roundToInt().coerceAtLeast(1)
        val height = frame.height.roundToInt().coerceAtLeast(1)
        val shellPlaceable = find("shell")?.measure(Constraints.fixed(width, height))
        // The mini content is laid out at the current width (text truncates, like Cider) and clipped by the shell.
        val miniLayoutWidth = width.coerceAtLeast(MiniMinContentWidth.roundToPx())
        val miniPlaceable = find("mini")?.measure(Constraints.fixed(miniLayoutWidth, miniHeight.intValue.coerceAtLeast(0)).copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val coverPlaceable = find("cover")?.measure(Constraints.fixed(coverSize, coverSize))
        val ringPlaceable = find("ring")?.measure(Constraints.fixed(bubbleSize, bubbleSize))
        val bottom = maxOf(frame.slotHeight, frame.y + frame.height).roundToInt()
        layout(availableWidth, bottom) {
            val x = frame.x.roundToInt()
            val y = frame.y.roundToInt()
            shellPlaceable?.placeWithLayer(x, y) {
                alpha = frame.bubbleAlpha
                shape = miniBubbleShape(frame.radius, frame.cookie)
                clip = true
            }
            miniPlaceable?.placeWithLayer(x, y) {
                alpha = frame.miniAlpha
                shape = MorphClip(frame.width, frame.height, frame.radius)
                clip = true
            }
            coverPlaceable?.placeWithLayer((frame.x + frame.coverX).roundToInt(), (frame.y + frame.coverY).roundToInt()) {
                alpha = if (!settled || holdCover) 1f else 0f
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = frame.coverScale
                scaleY = frame.coverScale
                shape = miniBubbleShape(frame.coverRadius, frame.cookie)
                clip = true
            }
            ringPlaceable?.placeWithLayer(x, y) {
                alpha = frame.ringAlpha
                // Clipped by the bubble shape, so the wave never crosses the scalloped edge.
                shape = miniBubbleShape(frame.radius, frame.cookie)
                clip = true
            }
        }
    }
}
