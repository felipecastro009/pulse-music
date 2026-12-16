package com.wave.music

import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** One entry per app process: a configuration change or a second Activity must not replay the full entrance. */
internal object WaveSplashGate {
    private var claimed = false

    /** Claims the single cold-start entrance slot of this process. */
    fun claim(): Boolean {
        if (claimed) return false
        claimed = true
        return true
    }
}

internal enum class SplashLaunchKind { Full, Reduced, None }

/**
 * Classifies the entrance without treating [android.os.Bundle] saves as the launch type.
 *
 * - A first Activity in a new process, opened normally from the launcher: full brand.
 * - A new Activity in an existing process (warm), a non-launcher intent (notification, widget,
 *   media search) or a task opened from history: short symbol bridge only.
 * - A hot resume, a configuration recreation, onboarding, a fixture, a probe or reduced motion:
 *   no Compose entrance.
 */
internal fun splashLaunchKind(
    firstActivityInProcess: Boolean,
    recreating: Boolean,
    launcherStart: Boolean,
    launchedFromHistory: Boolean,
    onboardingCompleted: Boolean,
    reducedMotion: Boolean,
    fixture: Boolean,
    probe: Boolean
): SplashLaunchKind {
    if (recreating || !onboardingCompleted || reducedMotion || fixture || probe) return SplashLaunchKind.None
    if (!firstActivityInProcess) return SplashLaunchKind.Reduced
    return if (launcherStart && !launchedFromHistory) SplashLaunchKind.Full else SplashLaunchKind.Reduced
}

internal enum class WaveSplashMode { Full, Reduced }

internal const val SplashWindowMs = 900
internal const val ReducedWindowMs = 236
private const val ColdSplashGraceMs = 500L
private const val WarmSplashGraceMs = 64L

/** S1 crest height factor: 1.06H at rest, 0.43H at the peak, back to 1.06H by the end. */
internal fun splashCrestHeightFactor(t: Float): Float {
    val time = t.coerceIn(0f, 1f)
    return if (time <= .52f) {
        val rise = MotionSystem.easeOut.transform((time / .52f).coerceIn(0f, 1f))
        1.06f - .63f * rise
    } else {
        val fall = MotionSystem.easeOut.transform(((time - .52f) / .48f).coerceIn(0f, 1f))
        1.06f - .63f * (1f - fall)
    }
}

/**
 * Full opening: the isolated symbol at t=0 becomes the full-width wave at the peak. The curve
 * starts gently (strong in-out) so the first 100 ms read as the waves waking before expansion.
 */
internal fun splashExpansionProgress(t: Float): Float {
    val time = t.coerceIn(0f, 1f)
    if (time >= .52f) return 1f
    return MotionSystem.easeInOut.transform((time / .52f).coerceIn(0f, 1f))
}

/** Vertical travel of the full-width wave after the peak: 0 at the peak, .63H by the end. */
internal fun splashWaveFall(t: Float): Float {
    val time = t.coerceIn(0f, 1f)
    if (time <= .52f) return 0f
    return splashCrestHeightFactor(time) - WaveStartGeometry.CrestPeak
}

/** S1 paper dissolve: opaque until the crest starts falling, transparent at the end of the window. */
internal fun splashPaperAlpha(t: Float): Float {
    val time = t.coerceIn(0f, 1f)
    return 1f - MotionSystem.easeOut.transform(((time - .62f) / .38f).coerceIn(0f, 1f))
}

internal fun splashReducedPaperAlpha(t: Float): Float {
    val time = t.coerceIn(0f, 1f)
    return 1f - MotionSystem.easeOut.transform(((time - .22f) / .78f).coerceIn(0f, 1f))
}

internal fun splashReducedSymbolAlpha(t: Float): Float {
    val time = t.coerceIn(0f, 1f)
    return 1f - MotionSystem.easeOut.transform(((time - .05f) / .80f).coerceIn(0f, 1f))
}

/**
 * Splash B: the native isolated wave on the paper window hands over to the same symbol in Compose,
 * which expands to the full-width S1 wave and dissolves to the already-composed Home. The opening
 * carries no wordmark; the brand name lives in the app, not in this transition. Warm and
 * non-launcher starts use a short symbol fade only.
 */
@Composable
internal fun WaveSplashOverlay(
    mode: WaveSplashMode,
    started: State<Boolean>,
    waitForNativeSplash: Boolean,
    onFinished: () -> Unit
) {
    if (RecomposeCounter.enabled) SideEffect { RecomposeCounter.record("splash") }
    val latestFinished by rememberUpdatedState(onFinished)
    if (MotionSystem.reducedMotion()) {
        LaunchedEffect(Unit) { latestFinished() }
        return
    }

    val progress = remember { Animatable(0f) }
    val renderer = remember { WaveStartRenderer() }
    val density = LocalDensity.current
    val symbolWidthPx = with(density) { WaveStartGeometry.SymbolWidthDp.dp.toPx() }
    val light = isAppLightTheme
    val full = mode == WaveSplashMode.Full
    // The palette is shared by day/night resource aliases and the Compose surface tokens.
    val paper = colorResource(if (light) R.color.wave_start_paper_light else R.color.wave_start_paper_dark)
    val crestColor = colorResource(R.color.wave_start_cyan)
    val bodyColor = colorResource(R.color.wave_start_blue)
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(mode, waitForNativeSplash) {
        // Android 12+ releases the native splash at the first app frame. The Compose layer is
        // already behind it with the same symbol, so it may only start after that first frame.
        // Warm starts have no system splash on the OPPO build; a short grace keeps them immediate.
        var signaled = started.value
        if (!signaled) {
            val grace = if (waitForNativeSplash) ColdSplashGraceMs else WarmSplashGraceMs
            signaled = withTimeoutOrNull(grace) { snapshotFlow { started.value }.first { it } } ?: false
        }
        Log.d("WaveSplash", "overlay mode=$mode waitNative=$waitForNativeSplash signaled=$signaled graceDone")
        val duration = if (full) SplashWindowMs else ReducedWindowMs
        progress.animateTo(1f, tween(duration, easing = LinearEasing))
        if (!finished) {
            finished = true
            Log.d("WaveSplash", "overlay finished mode=$mode")
            latestFinished()
        }
    }

    // Hot reads stay in the layer/draw phases. Reading progress.value in composition recomposed
    // this opening subtree every frame while the native/Compose handoff animated.
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val t = progress.value
                    alpha = if (full) splashPaperAlpha(t) else splashReducedPaperAlpha(t)
                }
                .background(paper)
        )
        Canvas(
            Modifier.fillMaxSize()
                .clipToBounds()
                .graphicsLayer {
                    val t = progress.value
                    alpha = if (full) 1f else splashReducedSymbolAlpha(t)
                }
                .clearAndSetSemantics { }
        ) {
            val t = progress.value
            val expansion = if (full) splashExpansionProgress(t) else 0f
            val fall = if (full) splashWaveFall(t) else 0f
            renderer.ensure(size.width, size.height, symbolWidthPx)
            renderer.draw(this, expansion, fall * size.height, crestColor, bodyColor)
        }
    }
}
