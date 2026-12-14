@file:OptIn(
    androidx.compose.animation.ExperimentalSharedTransitionApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.resonance.music

import android.animation.ValueAnimator
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.cos

internal fun miniPlayerBase(colors: Tones) = lerp(colors.container, colors.surface, .38f)

/** Retângulos de Play/Pause e Próxima, em coordenadas da raiz, numa fração do gesto Orbital → Sculpted. */
internal data class OrbitalControls(val primary: Rect, val next: Rect)

/**
 * Interpola a face principal como a camada compartilhada e afasta Próxima o mínimo necessário para manter
 * [gap] até a face. Próxima desliza até a borda de [area] e, sem folga, é comprimida pela borda interna,
 * como num grupo de botões conectado; nunca sai de [area]. Em 1,0 Sculpted fica intacto.
 */
internal fun orbitalControls(progress: Float, primaryFrom: Rect, primaryTo: Rect, nextTo: Rect, gap: Float, area: Rect): OrbitalControls {
    val primary = interpolateBounds(primaryFrom, primaryTo, progress.coerceIn(0f, 1f))
    val next = if (nextTo.left >= primaryTo.right) {
        val left = maxOf(nextTo.left, primary.right + gap)
        val shift = minOf(left - nextTo.left, (area.right - nextTo.right).coerceAtLeast(0f))
        Rect(left, nextTo.top, maxOf(left, nextTo.right + shift), nextTo.bottom)
    } else {
        val right = minOf(nextTo.right, primary.left - gap)
        val shift = maxOf(right - nextTo.right, (area.left - nextTo.left).coerceAtMost(0f))
        Rect(minOf(right, nextTo.left + shift), nextTo.top, right, nextTo.bottom)
    }
    return OrbitalControls(primary, next)
}

/**
 * Origem do título durante a expansão. Primeiro desce ao lado da capa e só depois desliza para a esquerda,
 * de modo que o título nunca fica a menos de [gap] da capa em movimento.
 */
internal fun titleOrigin(progress: Float, start: Rect, cover: Rect?, gap: Float): Offset {
    val descend = FastOutSlowInEasing.transform(((progress - .19f) / .20f).coerceIn(0f, 1f))
    val slide = FastOutSlowInEasing.transform(((progress - .39f) / .11f).coerceIn(0f, 1f))
    val sideX = maxOf(start.left, (cover?.right ?: start.left) + gap)
    val belowY = maxOf(start.top, (cover?.bottom ?: start.top) + gap)
    return Offset(sideX + (start.left - sideX) * slide, start.top + (belowY - start.top) * descend)
}

/** Última face Orbital medida; origem da geometria compartilhada no player expandido. */
private var orbitalFaceBounds by mutableStateOf<Rect?>(null)

@Composable
internal fun MiniPlayer(
    model: MusicModel, playback: Playback, colors: Tones, expand: () -> Unit,
    modifier: Modifier, progress: Float, sharedArtwork: Boolean,
    panelBounds: (Rect) -> Unit, coverBounds: (Rect) -> Unit, titleBounds: (Rect) -> Unit,
    primaryBounds: (Rect) -> Unit, sharedPrimary: Boolean
) {
    val track = playback.track
    val miniTitleStyle = MaterialTheme.typography.titleMedium.capFontScale()
    val miniArtistStyle = MaterialTheme.typography.bodySmall.capFontScale()
    val continuity = LocalSurfaceContinuity.current
    val glass = continuity.floatingGlass && miniLabelsLegible(colors, continuity.miniOpacity)
    // M-Transicao: mini content fades out rapidly (~120ms / 520ms ≈ 0.24) so the expanding dark sheet stays clean.
    val opacity = (1f - progress / .24f).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(FloatingTokens.miniRadius)
    Column(
        Modifier.fillMaxWidth().onGloballyPositioned { panelBounds(it.resonanceBounds()) }
            .then(modifier).clip(shape).graphicsLayer { alpha = opacity }
            .tonalTranslucency(FloatingTokens.miniTop(colors), miniPlayerBase(colors),
                if (glass) continuity.miniOpacity else if (continuity.enabled) MiniTranslucency else 1f, tonalVeil = !glass)
            .border(1.dp, colors.ink.copy(alpha = .11f), shape)
            .then(if (progress >= .25f) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier)
    ) {
        Row(Modifier.fillMaxWidth().padding(start = FloatingTokens.miniInset, end = FloatingTokens.miniInset,
            top = FloatingTokens.miniInset), verticalAlignment = Alignment.CenterVertically) {
            val miniHaptics = LocalHapticFeedback.current
            val miniView = LocalView.current
            val miniScope = rememberCoroutineScope()
            val miniSwipe = remember { Animatable(0f) }
            val reducedMotion = MotionSystem.reducedMotion()
            val miniThresholdPx = with(LocalDensity.current) { 54.dp.toPx() }
            val miniClampPx = with(LocalDensity.current) { 120.dp.toPx() }
            val miniExitPx = with(LocalDensity.current) { 220.dp.toPx() }
            var miniSettleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
            val miniVelocity = remember { androidx.compose.ui.input.pointer.util.VelocityTracker() }
            Row(Modifier.weight(1f).heightIn(min = 48.dp)
                .clipToBounds()
                .pointerInput(Unit) {
                    var miniArmed = false
                    detectHorizontalDragGestures(
                        onDragStart = {
                            miniArmed = false
                            miniSettleJob?.cancel()
                            miniVelocity.resetTracking()
                        },
                        onDragEnd = {
                            miniArmed = false
                            val delta = miniSwipe.value
                            val vx = miniVelocity.calculateVelocity().x
                            val fastFlick = abs(vx) > 650f
                            if (abs(delta) > miniThresholdPx || fastFlick) {
                                val goNext = if (fastFlick) vx < 0f else delta < 0f
                                miniHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                miniSettleJob = miniScope.launch {
                                    if (!MotionSystem.reducedMotion()) {
                                        miniSwipe.animateTo(
                                            if (goNext) -miniExitPx else miniExitPx,
                                            MotionSystem.tweenSpec(110)
                                        )
                                    }
                                    if (goNext) model.next() else model.previous()
                                    if (!MotionSystem.reducedMotion()) {
                                        miniSwipe.snapTo(if (goNext) miniExitPx * .6f else -miniExitPx * .6f)
                                        miniSwipe.animateTo(0f, MotionSystem.spatialSpec())
                                    } else miniSwipe.snapTo(0f)
                                }
                            } else {
                                miniSettleJob = miniScope.launch { miniSwipe.animateTo(0f, MotionSystem.spatialSpec()) }
                            }
                        },
                        onDragCancel = {
                            miniArmed = false
                            miniSettleJob = miniScope.launch { miniSwipe.animateTo(0f, MotionSystem.spatialSpec()) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            miniVelocity.addPosition(change.uptimeMillis, change.position)
                            val next = (miniSwipe.value + dragAmount).coerceIn(-miniClampPx, miniClampPx)
                            val step = swipeThresholdStep(miniArmed, next, miniThresholdPx)
                            miniArmed = step.armed
                            when (step.event) {
                                SwipeThresholdEvent.Crossed -> miniHaptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                SwipeThresholdEvent.Reverted -> performSwipeDeactivateHaptic(miniView, miniHaptics)
                                SwipeThresholdEvent.None -> Unit
                            }
                            miniScope.launch { miniSwipe.snapTo(next) }
                        }
                    )
                }
                .graphicsLayer {
                    translationX = miniSwipe.value
                    alpha = if (reducedMotion) 1f else (1f - abs(miniSwipe.value / miniExitPx) * .6f).coerceIn(.3f, 1f)
                }
                .clickable(onClickLabel = stringResource(R.string.open_player), onClick = expand),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(FloatingTokens.miniArtworkSize)
                    .onGloballyPositioned { coverBounds(it.resonanceBounds()) }.testTag("orbital-artwork")) {
                    // Stays composed (transparent when the cover travels elsewhere) so its image is never reloaded.
                    Crossfade(
                        track.artwork to track.record.artworkUrl,
                        Modifier.graphicsLayer { alpha = if (sharedArtwork) 0f else 1f },
                        animationSpec = MotionSystem.tweenSpec(MotionSystem.color),
                        label = "mini-art"
                    ) { (art, url) ->
                        PlaybackArtwork(art, Modifier.fillMaxSize(), FloatingTokens.miniArtworkRadius, colors, url)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp)
                    .onGloballyPositioned { titleBounds(it.resonanceBounds()) }) {
                    Text(track.title, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = miniTitleStyle, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            playback.phase == PlaybackPhase.Failed -> stringResource(R.string.state_unavailable)
                            model.realPlayback -> displayArtist(track)
                            else -> stringResource(R.string.simulation_suffix, displayArtist(track))
                        }, color = lerp(colors.ink, colors.container, .12f),
                        style = miniArtistStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(Modifier.clip(CircleShape).background(FloatingTokens.orbitalSurface(colors))
                .border(1.dp, colors.ink.copy(alpha = .055f), CircleShape).testTag("orbital-capsule"),
                verticalAlignment = Alignment.CenterVertically) {
                val haptics = LocalHapticFeedback.current
                val toggleInteraction = remember { MutableInteractionSource() }
                val toggleLabel = stringResource(if (playback.playing) R.string.pause else R.string.play)
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        model.toggle()
                    },
                    modifier = Modifier.size(FloatingTokens.orbitalTarget)
                        .tactilePress(toggleInteraction, .90f)
                        .semantics { contentDescription = toggleLabel },
                    interactionSource = toggleInteraction
                ) {
                    PlaybackFace(playback.playing, colors, CircleShape, 22.dp,
                        Modifier.size(FloatingTokens.orbitalFace).testTag("orbital-face")
                            .onGloballyPositioned { it.resonanceBounds().let { r -> orbitalFaceBounds = r; primaryBounds(r) } }
                            .graphicsLayer { alpha = if (sharedPrimary) 0f else 1f })
                }
                TrackAction(Icons.Default.SkipNext, stringResource(R.string.next_track), colors.ink, model::next)
            }
        }
        Box(Modifier.fillMaxWidth().height(34.dp), contentAlignment = Alignment.Center) {
            ExpressiveProgress(model, playback, colors, compact = true, motionVisible = progress == 0f)
        }
    }
}

@Composable
internal fun Player(
    model: MusicModel, playback: Playback, saved: Set<String>,
    back: () -> Unit, open: (String) -> Unit, colors: Tones,
    modifier: Modifier, panelClip: Modifier, progress: Float, sharedArtwork: Boolean, drawBehindTop: Boolean,
    coverBounds: (Rect) -> Unit, titleBounds: (Rect) -> Unit,
    compactTitle: Rect?, expandedTitle: Rect?, movingCover: Rect?,
    primaryBounds: (Rect) -> Unit, sharedPrimary: Boolean,
    openEpisodeSummary: () -> Unit, openEpisodeSearch: () -> Unit
) {
    val track = playback.track
    var menu by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var fullscreenVideo by remember(track.id) { mutableStateOf(false) }
    val videoMode by model.videoMode.collectAsStateWithLifecycle()
    val videoLoading by model.videoLoading.collectAsStateWithLifecycle()
    val videoUnavailable by model.videoUnavailable.collectAsStateWithLifecycle()
    val videoAvailable by model.videoAvailable.collectAsStateWithLifecycle()
    val canPlayVideo = model.realPlayback && track.id.startsWith(YTM_PREFIX)
    val videoEnabled = canPlayVideo && videoAvailable == true
    val context = LocalContext.current
    val headerHaptics = LocalHapticFeedback.current
    LaunchedEffect(track.id, canPlayVideo) {
        if (canPlayVideo) model.checkVideoAvailability(track.id)
    }
    val collapsed = progress < .25f
    LaunchedEffect(collapsed) {
        if (collapsed) {
            if (showQueue) showQueue = false
            if (videoMode || fullscreenVideo) {
                fullscreenVideo = false
                model.setVideoMode(false)
            }
        }
    }
    // M-Transicao choreography: player content enters after ~180ms/520ms (p = 0.35) with 24dp upward settle + fade.
    val chromeProgress = ((progress - .35f) / .65f).coerceIn(0f, 1f)
    val chrome = MotionSystem.easeOut.transform(chromeProgress)
    val chromeLayer = Modifier.graphicsLayer { alpha = chrome }
    val playerContentLayer = Modifier.graphicsLayer {
        alpha = chrome
        if (!MotionSystem.reducedMotion()) {
            translationY = (1f - chrome) * 24.dp.toPx()
        }
    }
    val swipeOffset = remember { Animatable(0f) }
    val swipeTravelPx = with(LocalDensity.current) { androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp.toPx() }
    var swipeCommit by remember { mutableStateOf<SwipeCommit?>(null) }
    var swipePreviousAllowed by remember { mutableStateOf(true) }
    val nextNeighbor = swipeNeighborIndex(playback.index, playback.queue.size, true)?.let(playback.queue::get)
    val previousNeighbor = if (swipePreviousAllowed) swipeNeighborIndex(playback.index, playback.queue.size, false)?.let(playback.queue::get) else null
    val latestPlayback by rememberUpdatedState(playback)
    val latestNextNeighbor by rememberUpdatedState(nextNeighbor)
    val latestPreviousNeighbor by rememberUpdatedState(previousNeighbor)
    val swipeCrossfadeRange = with(LocalDensity.current) { 144.dp.toPx() }
    // Derived so composition only restarts when the drag direction flips, not on every drag frame.
    val dragTowardNext by remember { derivedStateOf { swipeOffset.value < 0f } }
    val swipeFrame = {
        val towardNext = swipeCommit?.towardNext ?: dragTowardNext
        trackSwipeFrame(swipeOffset.value, swipeTravelPx, swipeCrossfadeRange, towardNext,
            swipeCommit != null || (if (towardNext) nextNeighbor else previousNeighbor) != null)
    }
    val queueDepthScale by animateFloatAsState(
        targetValue = if (showQueue && !MotionSystem.reducedMotion()) 0.94f else 1f,
        animationSpec = MotionSystem.spatialSpec(),
        label = "player-queue-depth-scale"
    )
    val queueDepthAlpha by animateFloatAsState(
        targetValue = if (showQueue) 0.56f else 1f,
        animationSpec = if (MotionSystem.reducedMotion()) snap() else tween(MotionSystem.state),
        label = "player-queue-depth-alpha"
    )
    val reducedMotion = MotionSystem.reducedMotion()
    val artHaptics = LocalHapticFeedback.current
    val artView = LocalView.current
    val artScope = rememberCoroutineScope()
    val latestProgress by rememberUpdatedState(progress)
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val swipeResistedMaxPx = with(LocalDensity.current) { 96.dp.toPx() }
    val swipeExitPx = swipeTravelPx
    val ink = colors.ink
    val surface = colors.surface
    val pillBg = ink.copy(alpha = .12f)
    val topCircleBg = Color.Black.copy(alpha = .28f)

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .then(panelClip)
            .background(if (sharedArtwork) Color.Transparent else surface)
            .then(if (progress < .90f) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier)
    ) {
        val viewportHeight = maxHeight
        val coverHeight = (viewportHeight * 0.555f).coerceIn(260.dp, 490.dp)

        // Full-bleed edge-to-edge artwork stage melting into the dark palette surface (B-Player).
        Box(
            Modifier.fillMaxWidth()
                .height(coverHeight)
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    scaleX = queueDepthScale
                    scaleY = queueDepthScale
                    alpha = queueDepthAlpha
                }
                .clipToBounds()
                .pointerInput(videoMode) {
                    if (videoMode) return@pointerInput
                    var artSettleJob: kotlinx.coroutines.Job? = null
                    var artArmed = false
                    val artVelocity = androidx.compose.ui.input.pointer.util.VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            artArmed = false
                            artSettleJob?.cancel()
                            swipeCommit = null
                            swipePreviousAllowed = previousChangesTrack(
                                elapsedMsFromFraction(model.progress.value, latestPlayback.track.seconds)
                            )
                            artVelocity.resetTracking()
                        },
                        onDragEnd = {
                            artArmed = false
                            val delta = swipeOffset.value
                            val vx = artVelocity.calculateVelocity().x
                            val fastFlick = abs(vx) > 650f
                            if (latestProgress >= .95f && (abs(delta) > swipeThresholdPx || fastFlick)) {
                                val goNext = if (fastFlick) vx < 0f else delta < 0f
                                artHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val target = if (goNext) latestNextNeighbor else latestPreviousNeighbor
                                val before = latestPlayback.track.id
                                artSettleJob = artScope.launch {
                                    if (target != null && !MotionSystem.reducedMotion()) {
                                        swipeCommit = SwipeCommit(target, goNext)
                                        swipeOffset.animateTo(if (goNext) -swipeExitPx else swipeExitPx, MotionSystem.tweenSpec(140))
                                        if (goNext) model.next() else model.previous()
                                        withTimeoutOrNull(600) { snapshotFlow { latestPlayback.track.id }.first { it != before } }
                                        swipeOffset.snapTo(0f)
                                        swipeCommit = null
                                        return@launch
                                    }
                                    if (!MotionSystem.reducedMotion()) {
                                        swipeOffset.animateTo(
                                            if (goNext) -swipeExitPx else swipeExitPx,
                                            MotionSystem.tweenSpec(120)
                                        )
                                    }
                                    if (goNext) model.next() else model.previous()
                                    if (!MotionSystem.reducedMotion()) {
                                        swipeOffset.snapTo(if (goNext) swipeExitPx * .65f else -swipeExitPx * .65f)
                                        swipeOffset.animateTo(0f, MotionSystem.spatialSpec())
                                    } else {
                                        swipeOffset.snapTo(0f)
                                    }
                                }
                            } else {
                                artSettleJob = artScope.launch { swipeOffset.animateTo(0f, MotionSystem.spatialSpec()) }
                            }
                        },
                        onDragCancel = {
                            artArmed = false
                            artSettleJob = artScope.launch { swipeOffset.animateTo(0f, MotionSystem.spatialSpec()) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (latestProgress < .95f) return@detectHorizontalDragGestures
                            change.consume()
                            artVelocity.addPosition(change.uptimeMillis, change.position)
                            val next = resistedSwipeOffset(
                                swipeOffset.value, dragAmount, latestNextNeighbor != null,
                                latestPreviousNeighbor != null, swipeTravelPx, swipeResistedMaxPx
                            )
                            val step = swipeThresholdStep(artArmed, next, swipeThresholdPx)
                            artArmed = step.armed
                            when (step.event) {
                                SwipeThresholdEvent.Crossed -> artHaptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                SwipeThresholdEvent.Reverted -> performSwipeDeactivateHaptic(artView, artHaptics)
                                SwipeThresholdEvent.None -> Unit
                            }
                            artScope.launch { swipeOffset.snapTo(next) }
                        }
                    )
                }
                .then(modifier)
                .onGloballyPositioned { coverBounds(it.resonanceBounds()) }
        ) {
            val peekNeighbor = if (videoMode) null
                else swipeCommit?.neighbor ?: if (dragTowardNext) nextNeighbor else previousNeighbor
            if (peekNeighbor != null) {
                Box(
                    Modifier.fillMaxSize()
                        .then(chromeLayer)
                        .graphicsLayer {
                            val frame = swipeFrame()
                            translationX = frame.neighborOffset
                            alpha = if (frame.neighborVisible) 1f else 0f
                        }
                        .clearAndSetSemantics { }
                ) {
                    PlaybackArtwork(peekNeighbor.artwork, Modifier.fillMaxSize(), 0.dp, colors, peekNeighbor.record.artworkUrl)
                }
            }
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        val offset = swipeOffset.value
                        val swipeFraction = (offset / swipeExitPx).coerceIn(-1f, 1f)
                        translationX = offset
                        alpha = if (reducedMotion) 1f else (1f - abs(swipeFraction) * .45f).coerceIn(.25f, 1f)
                    }
            ) {
                if (!sharedArtwork && !videoMode) {
                    Crossfade(
                        track.artwork to track.record.artworkUrl,
                        animationSpec = if (reducedMotion) snap() else tween(MotionSystem.color),
                        label = "player-art"
                    ) { (art, url) ->
                        PlaybackArtwork(art, Modifier.fillMaxSize(), 0.dp, colors, url)
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = videoMode && !fullscreenVideo,
                    enter = if (reducedMotion) androidx.compose.animation.EnterTransition.None else fadeIn(tween(240, easing = FastOutSlowInEasing)),
                    exit = if (fullscreenVideo || reducedMotion) androidx.compose.animation.ExitTransition.None else fadeOut(tween(180, easing = FastOutSlowInEasing)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                        ExoVideoSurface(
                            player = model.videoPlayer(),
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        )
                        Box(
                            Modifier.align(Alignment.BottomEnd)
                                .padding(horizontal = 16.dp, vertical = 40.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = .58f))
                                .clickable(onClickLabel = stringResource(R.string.video_fullscreen)) {
                                    artHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    fullscreenVideo = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Fullscreen, stringResource(R.string.video_fullscreen), Modifier.size(22.dp), Color.White)
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = videoLoading,
                    enter = if (reducedMotion) androidx.compose.animation.EnterTransition.None else fadeIn(tween(MotionSystem.state)),
                    exit = if (reducedMotion) androidx.compose.animation.ExitTransition.None else fadeOut(tween(MotionSystem.feedback)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = .38f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            color = ink,
                            strokeWidth = 3.dp
                        )
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = videoUnavailable && !videoMode,
                    enter = if (reducedMotion) androidx.compose.animation.EnterTransition.None else fadeIn(tween(MotionSystem.state)),
                    exit = if (reducedMotion) androidx.compose.animation.ExitTransition.None else fadeOut(tween(MotionSystem.feedback)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Box(
                        Modifier.padding(12.dp)
                            .clip(RoundedCornerShape(RadiusTokens.pill))
                            .background(Color.Black.copy(alpha = .72f))
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            stringResource(R.string.video_unavailable),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            // Top scrim for status bar and top overlay buttons contrast.
            Box(
                Modifier.fillMaxWidth()
                    .fillMaxHeight(0.26f)
                    .align(Alignment.TopCenter)
                    .graphicsLayer { alpha = chrome }
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = .36f),
                            1f to Color.Transparent
                        )
                    )
            )
            // Smooth bottom melt from artwork into dark palette surface.
            Box(
                Modifier.fillMaxWidth()
                    .fillMaxHeight(0.54f)
                    .align(Alignment.BottomCenter)
                    .graphicsLayer { alpha = chrome }
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.42f to surface.copy(alpha = .46f),
                            0.78f to surface.copy(alpha = .92f),
                            1f to surface
                        )
                    )
            )
        }

        // Foreground layout: top bar + bottom-anchored B-Player content stack.
        Column(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    scaleX = queueDepthScale
                    scaleY = queueDepthScale
                    alpha = queueDepthAlpha
                }
                .then(
                    if (drawBehindTop) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                    else Modifier.navigationBarsPadding()
                )
        ) {
            // Top overlay bar: Close on left, optional Video toggle in center, More options on right.
            // Always white glyphs on dark translucent scrim over the top edge of the artwork.
            Row(
                Modifier.fillMaxWidth()
                    .then(modifier)
                    .then(chromeLayer)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MisturaCircleButton(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    label = stringResource(R.string.collapse_player),
                    background = topCircleBg,
                    tint = Color.White,
                    circleSize = 44.dp,
                    iconSize = 22.dp,
                    onClick = back
                )
                if (canPlayVideo) {
                    Row(
                        Modifier.clip(CircleShape).background(topCircleBg).padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val musicActive = !videoMode
                        Box(
                            Modifier.heightIn(min = 42.dp)
                                .clip(CircleShape)
                                .background(if (musicActive) Color.White else Color.Transparent)
                                .clickable(onClickLabel = stringResource(R.string.mode_music)) {
                                    headerHaptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    fullscreenVideo = false
                                    model.setVideoMode(false)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.MusicNote,
                                stringResource(R.string.mode_music),
                                Modifier.size(18.dp),
                                tint = if (musicActive) Color(0xFF141418) else Color.White.copy(alpha = .78f)
                            )
                        }
                        Box(
                            Modifier.heightIn(min = 42.dp)
                                .clip(CircleShape)
                                .background(if (videoMode) Color.White else Color.Transparent)
                                .clickable(
                                    enabled = videoEnabled,
                                    onClickLabel = stringResource(R.string.mode_video)
                                ) {
                                    headerHaptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    model.setVideoMode(true)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.SmartDisplay,
                                stringResource(R.string.mode_video),
                                Modifier.size(18.dp),
                                tint = when {
                                    videoMode -> Color(0xFF141418)
                                    videoEnabled -> Color.White.copy(alpha = .78f)
                                    else -> Color.White.copy(alpha = .28f)
                                }
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (track.isPodcast) {
                        MisturaCircleButton(
                            icon = Icons.Default.Search,
                            label = stringResource(R.string.podcast_excerpt_search),
                            background = topCircleBg,
                            tint = Color.White,
                            circleSize = 44.dp,
                            iconSize = 20.dp,
                            onClick = openEpisodeSearch
                        )
                    }
                    MisturaCircleButton(
                        icon = Icons.Default.MoreVert,
                        label = stringResource(R.string.more_options),
                        background = topCircleBg,
                        tint = Color.White,
                        circleSize = 44.dp,
                        iconSize = 20.dp,
                        onClick = { menu = true }
                    )
                }
            }

            // Pushes the B-Player metadata, progress, controls, and footer cleanly into the lower zone.
            Spacer(Modifier.weight(1f))

            Column(
                Modifier.fillMaxWidth()
                    .then(playerContentLayer)
                    .padding(horizontal = 24.dp)
            ) {
                // Title + Artist + Favorite button (B-Player: 30sp Bold, 17sp artist, 48dp circular like).
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        Modifier.weight(1f)
                            .onGloballyPositioned { titleBounds(it.resonanceBounds()) }
                    ) {
                        Box {
                            AnimatedContent(
                                modifier = Modifier.graphicsLayer { alpha = swipeFrame().currentTitleAlpha },
                                targetState = Triple(playback.index, track.id, track.title to displayArtist(track)),
                                transitionSpec = {
                                    if (reducedMotion || swipeCommit != null) fadeIn(snap()) togetherWith fadeOut(snap())
                                    else fadeIn(tween(MotionSystem.state)) togetherWith fadeOut(tween(MotionSystem.feedback))
                                },
                                label = "player-track-meta"
                            ) { (_, _, meta) ->
                                val animateTitle = MotionSystem.decorative(progress >= .95f && !showQueue && !fullscreenVideo && !scrubbing)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        meta.first,
                                        color = ink,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 30.sp,
                                            lineHeight = 33.sp,
                                            letterSpacing = (-0.6).sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth().then(
                                            if (animateTitle) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier
                                        )
                                    )
                                    Text(
                                        meta.second,
                                        color = ink.copy(alpha = .72f),
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 17.sp,
                                            lineHeight = 22.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                            .then(
                                                if (track.isPodcast) Modifier else Modifier.clickable {
                                                    if (track.id.startsWith(YTM_PREFIX)) {
                                                        model.detailTracks[track.id] = track
                                                        open("track-detail/artist/${track.id}")
                                                    } else open("artist/${track.record.id}")
                                                }
                                            )
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                            val titleNeighbor = swipeCommit?.neighbor ?: if (dragTowardNext) nextNeighbor else previousNeighbor
                            if (titleNeighbor != null) {
                                Column(
                                    Modifier.graphicsLayer { alpha = swipeFrame().neighborTitleAlpha }.clearAndSetSemantics { },
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        titleNeighbor.title,
                                        color = ink,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 30.sp,
                                            lineHeight = 33.sp,
                                            letterSpacing = (-0.6).sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        displayArtist(titleNeighbor),
                                        color = ink.copy(alpha = .72f),
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 17.sp,
                                            lineHeight = 22.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    val haptics = LocalHapticFeedback.current
                    val favoriteKey = libraryKey(LibraryKind.Track, track.id)
                    val favorite = favoriteKey in saved
                    val favoriteInteraction = remember { MutableInteractionSource() }
                    val favoriteBg by animateColorAsState(
                        targetValue = if (favorite) ink.copy(alpha = .22f) else pillBg,
                        animationSpec = if (reducedMotion) snap() else tween(180),
                        label = "player-like-bg"
                    )
                    val favoriteLabel = stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite)
                    Box(
                        Modifier.size(48.dp)
                            .tactilePress(favoriteInteraction, .92f)
                            .clip(CircleShape)
                            .background(favoriteBg)
                            .clickable(interactionSource = favoriteInteraction, indication = ripple(), role = Role.Button) {
                                haptics.performHapticFeedback(if (favorite) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                                model.save(favoriteKey, track)
                            }
                            .semantics {
                                contentDescription = favoriteLabel
                                selected = favorite
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            null,
                            Modifier.size(22.dp),
                            tint = ink
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Straight 6dp progress bar with elapsed/remaining times and subtle audio quality badge.
                Column(Modifier.fillMaxWidth()) {
                    MisturaPlayerProgress(
                        model = model,
                        playback = playback,
                        colors = colors,
                        onScrubbing = { scrubbing = it }
                    )
                    Spacer(Modifier.height(10.dp))
                    MisturaPlayerControls(
                        model = model,
                        playing = playback.playing,
                        colors = colors,
                        primaryBounds = primaryBounds,
                        sharedPrimary = sharedPrimary,
                        isPodcast = track.isPodcast
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Footer: Lyrics (or AI Summary for podcasts) on left, "Tocando de" in center, Queue on right.
                val playingFrom by model.playingFrom.collectAsStateWithLifecycle()
                val source = playingFrom.takeUnless { track.isPodcast }
                val playbackSpeed by model.playbackSpeed.collectAsStateWithLifecycle()
                Row(
                    Modifier.fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (track.isPodcast) {
                        MisturaCircleButton(
                            icon = StrokeIcons.Sparkle,
                            label = stringResource(R.string.ai_podcast_summary),
                            background = pillBg,
                            tint = ink,
                            circleSize = 48.dp,
                            iconSize = 22.dp,
                            onClick = openEpisodeSummary
                        )
                    } else {
                        MisturaCircleButton(
                            icon = Icons.Outlined.Lyrics,
                            label = stringResource(R.string.lyrics),
                            background = pillBg,
                            tint = ink,
                            circleSize = 48.dp,
                            iconSize = 22.dp,
                            onClick = { open("lyrics") }
                        )
                    }

                    Box(
                        Modifier.weight(1f).padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            track.isPodcast -> {
                                val speeds = listOf(1f, 1.25f, 1.5f, 2f)
                                val speedLabel = if (playbackSpeed == 1f) "1x" else "${playbackSpeed}x".removeSuffix(".0x").let {
                                    if (it.endsWith("x")) it else "${it}x"
                                }
                                val speedInteraction = remember { MutableInteractionSource() }
                                Box(
                                    Modifier.heightIn(min = 48.dp)
                                        .tactilePress(speedInteraction, .94f)
                                        .clip(CircleShape)
                                        .background(pillBg)
                                        .clickable(interactionSource = speedInteraction, indication = ripple(), role = Role.Button) {
                                            headerHaptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            val idx = speeds.indexOfFirst { abs(it - playbackSpeed) < 0.05f }
                                            model.setPlaybackSpeed(speeds[(idx + 1) % speeds.size])
                                        }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        speedLabel,
                                        color = ink,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            source != null -> {
                                val route = source.route
                                Row(
                                    Modifier.heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .then(if (route != null) Modifier.clickable(role = Role.Button) { open(route) } else Modifier)
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        stringResource(R.string.playing_from) + " ",
                                        color = ink.copy(alpha = .60f),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                        maxLines = 1
                                    )
                                    Text(
                                        source.label,
                                        color = ink,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    MisturaCircleButton(
                        icon = Icons.AutoMirrored.Outlined.QueueMusic,
                        label = stringResource(R.string.queue),
                        background = pillBg,
                        tint = ink,
                        circleSize = 48.dp,
                        iconSize = 22.dp,
                        onClick = { showQueue = true }
                    )
                }
            }
        }

        if (fullscreenVideo && videoMode) {
            FullscreenVideoDialog(
                model = model,
                playback = playback,
                colors = colors,
                onDismiss = { fullscreenVideo = false }
            )
        }
        if (menu) {
            TrackActionsSheet(
                track = track,
                model = model,
                saved = saved,
                colors = colors,
                open = open,
                albumLabelRes = R.string.open_album,
                onDismiss = { menu = false }
            )
        }

        androidx.activity.compose.BackHandler(enabled = showQueue) { showQueue = false }
        val queueReducedMotion = MotionSystem.reducedMotion()
        androidx.compose.animation.AnimatedVisibility(
            visible = showQueue,
            enter = if (queueReducedMotion) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.slideInVertically(MotionSystem.spatialSpec()) { it } + fadeIn(tween(180, easing = MotionSystem.easeOut)),
            exit = if (queueReducedMotion) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.slideOutVertically(MotionSystem.spatialSpec()) { it } + fadeOut(tween(160, easing = MotionSystem.easeOut)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                Modifier.fillMaxSize()
                    .background(colors.surface)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
            ) {
                QueueScreen(model, playback) { showQueue = false }
            }
        }
    }
}

@Composable
private fun MisturaCircleButton(
    icon: ImageVector,
    label: String,
    background: Color,
    tint: Color,
    circleSize: Dp,
    iconSize: Dp,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(48.dp)
            .tactilePress(interaction, .92f)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(circleSize)
                .clip(CircleShape)
                .background(background),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, Modifier.size(iconSize), tint = tint)
        }
    }
}

@Composable
private fun MisturaPlayerControls(
    model: MusicModel,
    playing: Boolean,
    colors: Tones,
    primaryBounds: ((Rect) -> Unit)? = null,
    sharedPrimary: Boolean = false,
    isPodcast: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val prevInteraction = remember { MutableInteractionSource() }
    val centerInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val prevIcon = if (isPodcast) Icons.Rounded.Replay10 else Icons.Rounded.SkipPrevious
    val nextIcon = if (isPodcast) Icons.Rounded.Forward30 else Icons.Rounded.SkipNext
    val prevLabel = stringResource(if (isPodcast) R.string.skip_back_10 else R.string.previous_track)
    val nextLabel = stringResource(if (isPodcast) R.string.skip_forward_30 else R.string.next_track)
    val toggleLabel = stringResource(if (playing) R.string.pause else R.string.play)
    val playColors = Tones(
        surface = colors.surface,
        container = colors.container,
        ink = colors.ink,
        accent = colors.ink,
        onAccent = colors.surface
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(64.dp)
                .tactilePress(prevInteraction, .90f)
                .clip(CircleShape)
                .clickable(interactionSource = prevInteraction, indication = ripple(bounded = false, radius = 32.dp), role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    if (isPodcast) model.seekBySeconds(-10) else model.previous()
                }
                .semantics { contentDescription = prevLabel },
            contentAlignment = Alignment.Center
        ) {
            Icon(prevIcon, null, Modifier.size(34.dp), tint = colors.ink)
        }
        Box(
            Modifier.size(84.dp)
                .tactilePress(centerInteraction, .93f)
                .clip(CircleShape)
                .clickable(interactionSource = centerInteraction, indication = ripple(), role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    model.toggle()
                }
                .semantics { contentDescription = toggleLabel },
            contentAlignment = Alignment.Center
        ) {
            PlaybackFace(
                playing = playing,
                colors = playColors,
                shape = CircleShape,
                iconSize = 34.dp,
                modifier = Modifier.fillMaxSize()
                    .onGloballyPositioned { primaryBounds?.invoke(it.resonanceBounds()) }
                    .graphicsLayer { alpha = if (sharedPrimary) 0f else 1f }
            )
        }
        Box(
            Modifier.size(64.dp)
                .tactilePress(nextInteraction, .90f)
                .clip(CircleShape)
                .clickable(interactionSource = nextInteraction, indication = ripple(bounded = false, radius = 32.dp), role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    if (isPodcast) model.seekBySeconds(30) else model.next()
                }
                .semantics { contentDescription = nextLabel },
            contentAlignment = Alignment.Center
        ) {
            Icon(nextIcon, null, Modifier.size(34.dp), tint = colors.ink)
        }
    }
}

@Composable
private fun MisturaPlayerProgress(
    model: MusicModel,
    playback: Playback,
    colors: Tones,
    onScrubbing: (Boolean) -> Unit = {}
) {
    val fraction = model.progress.collectAsStateWithLifecycle()
    val realSeconds by model.realDurationSeconds.collectAsStateWithLifecycle()
    val effectiveSeconds = if (realSeconds > 0) realSeconds else playback.track.seconds
    val slider = remember { SliderState() }
    var dragging by remember { mutableStateOf(false) }
    val displayFraction = remember(slider, fraction) {
        derivedStateOf { if (dragging) slider.value else fraction.value }
    }
    val progressLabel = stringResource(R.string.track_progress)
    val progressStateFormat = stringResource(R.string.player_progress_state)
    val hapticView = LocalView.current
    val seekHaptics = remember { SeekHapticTracker() }
    val isPodcast = playback.track.isPodcast
    val seekStep = accessibilitySeekStep(isPodcast)
    val seekBackLabel = stringResource(if (isPodcast) R.string.skip_back_30 else R.string.skip_back_10)
    val seekForwardLabel = stringResource(if (isPodcast) R.string.skip_forward_30 else R.string.skip_forward_10)
    val reducedMotion = MotionSystem.reducedMotion()
    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1f else 0.7f,
        animationSpec = if (reducedMotion) snap() else tween(140, easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)),
        label = "player-thumb-scale"
    )
    val thumbAlpha by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(140, easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)),
        label = "player-thumb-alpha"
    )
    LaunchedEffect(slider, fraction) {
        snapshotFlow { fraction.value }.collect { if (!dragging) slider.value = it }
    }
    Column(Modifier.fillMaxWidth()) {
        Slider(
            state = slider,
            onValueChange = {
                val now = android.os.SystemClock.uptimeMillis()
                if (!dragging) onScrubbing(true)
                if (!dragging) seekHaptics.begin(hapticView, it, effectiveSeconds.toFloat(), now)
                else seekHaptics.move(hapticView, it, effectiveSeconds.toFloat(), now)
                dragging = true
                slider.value = it
            },
            onValueChangeFinished = {
                dragging = false
                onScrubbing(false)
                seekHaptics.end(hapticView)
                model.seek(slider.value)
            },
            modifier = Modifier.fillMaxWidth().requiredHeight(48.dp)
                .semantics {
                    contentDescription = progressLabel
                    progressBarRangeInfo = ProgressBarRangeInfo(displayFraction.value.coerceIn(0f, 1f), 0f..1f)
                    progressStateDescription(displayFraction.value, effectiveSeconds) { elapsed, total ->
                        String.format(progressStateFormat, elapsed, total)
                    }?.let { stateDescription = it }
                    customActions = listOf(
                        CustomAccessibilityAction(seekBackLabel) { model.seekBySeconds(-seekStep); true },
                        CustomAccessibilityAction(seekForwardLabel) { model.seekBySeconds(seekStep); true }
                    )
                },
            thumb = {
                Box(
                    Modifier.size(14.dp)
                        .graphicsLayer {
                            scaleX = thumbScale
                            scaleY = thumbScale
                            alpha = thumbAlpha
                        }
                        .background(colors.ink, CircleShape)
                )
            },
            track = { state ->
                Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                    val trackHeight = 6.dp.toPx()
                    val top = (size.height - trackHeight) / 2f
                    val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                    val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                    val playedWidth = (size.width * state.value.coerceIn(0f, 1f)).coerceAtMost(size.width)
                    drawRoundRect(
                        color = colors.ink.copy(alpha = .20f),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, trackHeight),
                        cornerRadius = radius
                    )
                    if (playedWidth > 0f) {
                        val playedLeft = if (rtl) size.width - playedWidth else 0f
                        drawRoundRect(
                            color = colors.ink,
                            topLeft = Offset(playedLeft, top),
                            size = Size(playedWidth, trackHeight),
                            cornerRadius = radius
                        )
                    }
                }
            }
        )
        val audioInfo by model.currentAudioInfo.collectAsStateWithLifecycle()
        val statusBadge = when {
            playback.phase == PlaybackPhase.Failed -> stringResource(R.string.state_unavailable).uppercase()
            !model.realPlayback -> stringResource(R.string.simulation).uppercase()
            else -> audioInfo?.label
        }
        PlaybackTimeLabels(displayFraction, effectiveSeconds, colors.ink, colors.accent, statusBadge)
    }
}

/** "Tocando de" plus the playback source on one line; tappable only when the source has a route. */
@Composable
private fun PlayingFromLine(source: PlayingFrom, colors: Tones, open: (String) -> Unit, modifier: Modifier = Modifier) {
    val route = source.route
    Row(
        modifier.fillMaxWidth().heightIn(min = if (route != null) 48.dp else 32.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(if (route != null) Modifier.clickable(role = Role.Button) { open(route) } else Modifier)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(stringResource(R.string.playing_from), color = colors.ink.copy(alpha = .64f),
            style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Text(source.label, Modifier.weight(1f, fill = false), color = colors.ink,
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (route != null) Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp), colors.ink.copy(alpha = .64f))
    }
}

@Composable
private fun RowScope.PlaybackAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color,
    selection: String? = null, isSelected: Boolean = false, onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val fill by animateColorAsState(if (isSelected) tint.copy(alpha = .14f) else Color.Transparent,
        MotionSystem.tweenSpec(), label = "ação do player")
    Column(
        Modifier.weight(1f).padding(3.dp).heightIn(min = 52.dp)
            .tactilePress(interaction, .93f)
            .clip(RoundedCornerShape(16.dp))
            .background(fill)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .semantics {
                contentDescription = label
                if (selection != null) stateDescription = selection
            }.padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        Icon(icon, null, Modifier.size(21.dp), tint)
        Text(label, Modifier.clearAndSetSemantics {}, color = tint, style = MaterialTheme.typography.labelMedium,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Box(
            Modifier.size(if (isSelected) 4.dp else 0.dp)
                .clip(CircleShape)
                .background(if (isSelected) tint else Color.Transparent)
        )
    }
}

@Composable
internal fun PlaybackArtwork(
    art: ArtKey?,
    modifier: Modifier,
    radius: Dp,
    colors: Tones,
    url: String? = null,
    sharedKey: String? = null
) {
    val transition = LocalArtworkTransition.current
    val shared = if (transition != null && sharedKey != null) with(transition.shared) {
        Modifier.sharedElement(
            sharedContentState = rememberSharedContentState(sharedKey),
            animatedVisibilityScope = transition.visibility,
            boundsTransform = { _, _ -> MotionSystem.spatialSpec() },
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(radius))
        ).then(modifier)
    } else modifier
    val clipped = shared.clip(RoundedCornerShape(radius))
    val unavailable = stringResource(R.string.artwork_unavailable)
    if (art != null) CatalogArtwork(artDrawable(art), clipped, url)
    else Box(clipped.background(colors.container).semantics { contentDescription = unavailable },
        contentAlignment = Alignment.Center) {
        Icon(Icons.Default.MusicNote, null, Modifier.size(24.dp), colors.ink)
    }
}

@Composable
internal fun PlaybackFace(playing: Boolean, colors: Tones, shape: androidx.compose.ui.graphics.Shape,
    iconSize: Dp, modifier: Modifier = Modifier
) {
    val tint = colors.onAccent
    Box(modifier.clip(shape).background(FloatingTokens.primaryControl(colors)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(iconSize)) {
            val u = size.width / 32
            if (playing) {
                for (x in listOf(8f, 18f)) drawRoundRect(tint, Offset(x*u, 6*u),
                    Size(6*u, 20*u), CornerRadius(1.8f*u))
            } else {
                val triangle = Path().apply {
                    moveTo(10*u, 6.5f*u)
                    quadraticTo(8*u, 5.3f*u, 8*u, 8*u)
                    lineTo(8*u, 24*u)
                    quadraticTo(8*u, 26.7f*u, 10*u, 25.5f*u)
                    lineTo(25*u, 17.4f*u)
                    quadraticTo(27.2f*u, 16*u, 25*u, 14.6f*u)
                    close()
                }
                drawPath(triangle, tint)
            }
        }
    }
}

@Composable
private fun PlayerControls(model: MusicModel, playing: Boolean, colors: Tones,
    primaryBounds: ((Rect) -> Unit)? = null, sharedPrimary: Boolean = false, progress: Float = 1f,
    isPodcast: Boolean = false
) {
    val corner by animateDpAsState(if (playing) 19.dp else 34.dp, MotionSystem.spatialSpec(), label = "Sculpted")
    var primaryTo by remember { mutableStateOf<Rect?>(null) }
    var nextTo by remember { mutableStateOf<Rect?>(null) }
    var area by remember { mutableStateOf<Rect?>(null) }
    BoxWithConstraints(Modifier.fillMaxWidth().onGloballyPositioned { area = it.resonanceBounds() },
        contentAlignment = Alignment.Center) {
        val gap = 4.dp
        val gapPx = with(LocalDensity.current) { gap.toPx() }
        val width = ((maxWidth - gap * 2) / 3).coerceAtMost(112.dp)
        val height = (width * .71f).coerceAtLeast(60.dp)
        val side = (width * .57f).coerceAtLeast(48.dp)
        val haptics = LocalHapticFeedback.current
        val centerInteraction = remember { MutableInteractionSource() }
        val toggleLabel = stringResource(if (playing) R.string.pause else R.string.play)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gap)) {
            SidePlaybackButton(
                width, side, true, colors,
                if (isPodcast) ({ model.seekBySeconds(-10) }) else model::previous,
                isPodcast = isPodcast
            )
            Box(Modifier.width(width).height(height)
                .tactilePress(centerInteraction, .93f)
                .clip(RoundedCornerShape(corner))
                .clickable(interactionSource = centerInteraction, indication = ripple(), role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    model.toggle()
                }
                .semantics { contentDescription = toggleLabel },
                contentAlignment = Alignment.Center) {
                PlaybackFace(playing, colors, RoundedCornerShape(corner), 31.dp,
                    Modifier.fillMaxSize().onGloballyPositioned {
                        it.resonanceBounds().let { r -> primaryTo = r; primaryBounds?.invoke(r) }
                    }.graphicsLayer { alpha = if (sharedPrimary) 0f else 1f })
            }
            SidePlaybackButton(
                width, side, false, colors,
                if (isPodcast) ({ model.seekBySeconds(30) }) else model::next,
                Modifier.onGloballyPositioned { nextTo = it.resonanceBounds() }.layout { measurable, constraints ->
                    val from = orbitalFaceBounds
                    val to = primaryTo
                    val natural = nextTo
                    val bounds = area
                    val full = width.roundToPx()
                    // Bordas arredondadas para dentro: a área de interseção continua nula após o snap de pixel.
                    val (dx, w) = if (progress >= 1f || from == null || to == null || natural == null || bounds == null) 0 to full else {
                        val next = orbitalControls(progress, from, to, natural, gapPx, bounds).next
                        val left = ceil(next.left - natural.left).toInt()
                        left to (floor(next.right - natural.left).toInt() - left).coerceIn(0, full)
                    }
                    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                    layout(full, placeable.height) { placeable.place(dx, 0) }
                },
                isPodcast = isPodcast
            )
        }
    }
}

@Composable
private fun SidePlaybackButton(width: Dp, height: Dp, previous: Boolean, colors: Tones, onClick: () -> Unit,
    modifier: Modifier = Modifier, isPodcast: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val shape = CircleShape
    val fill = colors.ink.copy(alpha = if (readableOn(colors.surface) == Color.White) .11f else .08f)
    val icon = when {
        isPodcast && previous -> Icons.Rounded.Replay10
        isPodcast -> Icons.Rounded.Forward30
        previous -> Icons.Rounded.SkipPrevious
        else -> Icons.Rounded.SkipNext
    }
    val label = stringResource(
        when {
            isPodcast && previous -> R.string.skip_back_10
            isPodcast -> R.string.skip_forward_30
            previous -> R.string.previous_track
            else -> R.string.next_track
        }
    )
    Box(modifier.width(width).height(height)
        .tactilePress(interaction, .90f)
        .clip(shape)
        .background(fill)
        .border(0.75.dp, colors.ink.copy(alpha = .10f), shape)
        .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        }, contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(26.dp), tint = colors.ink)
    }
}

internal val PLAYER_COVER_TITLE_MIN = 14.dp
internal val PLAYER_COVER_TITLE_MAX = 48.dp
internal val PLAYER_TOP_PADDING = 8.dp
internal val PLAYER_BOTTOM_GAP = 24.dp

internal data class PlayerGaps(val coverTitle: Dp, val top: Dp)

/**
 * Spreads the spare vertical room of the maximized player. [content] is the content height with the cover-title gap at
 * its minimum; the bottom gap is fixed. The cover-title gap takes 40% of the spare room up to the maximum and the rest
 * goes above the cover; without spare room the minimum gap is returned and nothing is added above.
 */
internal fun playerGaps(viewport: Dp, content: Dp): PlayerGaps {
    val spare = (viewport - content - PLAYER_BOTTOM_GAP).coerceAtLeast(0.dp)
    val extra = minOf(spare * .4f, PLAYER_COVER_TITLE_MAX - PLAYER_COVER_TITLE_MIN)
    return PlayerGaps(PLAYER_COVER_TITLE_MIN + extra, spare - extra)
}

@Composable
internal fun ExpressiveProgress(
    model: MusicModel, playback: Playback, colors: Tones, compact: Boolean = false, motionVisible: Boolean = true,
    queue: Boolean = false, onScrubbing: (Boolean) -> Unit = {}
) {
    val fraction = model.progress.collectAsStateWithLifecycle()
    val realSeconds by model.realDurationSeconds.collectAsStateWithLifecycle()
    val effectiveSeconds = if (realSeconds > 0) realSeconds else playback.track.seconds
    val probeArm = PlaybackProbe.arm
    if (probeArm != null) {
        // The extra observer is sampled only by the Composition control.
        val tick = if (probeArm == PlaybackProbe.Arm.Composition) PlaybackProbe.sliderInvalidation else 0
        val scope = remember(tick, motionVisible) { if (motionVisible) "slider-visible" else "slider-hidden" }
        SideEffect { PlaybackProbe.recordComposition(scope) }
    }
    val wave = MotionSystem.decorative(playback.playing && motionVisible)
    val hiddenProbeWave = probeArm == PlaybackProbe.Arm.Hidden && compact && !motionVisible &&
        playback.playing && ValueAnimator.areAnimatorsEnabled()
    val amplitude by animateFloatAsState(if (wave) 1f else 0f, if (MotionSystem.reducedMotion()) snap() else tween(MotionSystem.state), label = "amplitude")
    val previousPhase = remember { FloatArray(1) }
    val path = remember { Path() }
    val samples = remember { WaveSamples() }
    val density = LocalDensity.current
    val remainingDash = remember(density, compact) {
        with(density) {
            PathEffect.dashPathEffect(floatArrayOf((if (compact) 1.dp else 2.dp).toPx(),
                (if (compact) 3.dp else 4.dp).toPx()))
        }
    }
    val slider = remember { SliderState() }
    var dragging by remember { mutableStateOf(false) }
    val displayFraction = remember(slider, fraction) {
        derivedStateOf { if (dragging) slider.value else fraction.value }
    }
    val progressLabel = stringResource(R.string.track_progress)
    val progressStateFormat = stringResource(R.string.player_progress_state)
    val hapticView = LocalView.current
    val seekHaptics = remember { SeekHapticTracker() }
    val isPodcast = playback.track.isPodcast
    val seekStep = accessibilitySeekStep(isPodcast)
    val seekBackLabel = stringResource(if (isPodcast) R.string.skip_back_30 else R.string.skip_back_10)
    val seekForwardLabel = stringResource(if (isPodcast) R.string.skip_forward_30 else R.string.skip_forward_10)
    LaunchedEffect(slider, fraction) {
        snapshotFlow { fraction.value }.collect { if (!dragging) slider.value = it }
    }
    val phase = if (wave && probeArm != PlaybackProbe.Arm.Wave || hiddenProbeWave) rememberInfiniteTransition(label = "onda").animateFloat(
        0f, 6.2831855f, infiniteRepeatable(tween(1050, easing = LinearEasing)), label = "fase"
    ) else null
    Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 10.dp else 0.dp,
        vertical = if (compact) 0.dp else 6.dp)) {
        Slider(
            state = slider,
            onValueChange = {
                val now = android.os.SystemClock.uptimeMillis()
                if (!dragging) onScrubbing(true)
                if (!dragging) seekHaptics.begin(hapticView, it, effectiveSeconds.toFloat(), now)
                else seekHaptics.move(hapticView, it, effectiveSeconds.toFloat(), now)
                dragging = true
                slider.value = it
            },
            onValueChangeFinished = {
                dragging = false
                onScrubbing(false)
                seekHaptics.end(hapticView)
                model.seek(slider.value)
            },
            // 48dp touch target in both sizes. The M3 Slider sizes itself to max(track, thumb) and ignores the
            // outer height, so the track canvas is 48dp tall; the drawing stays on its vertical center.
            modifier = Modifier.fillMaxWidth().requiredHeight(48.dp)
                .then(if (compact) Modifier.testTag("mini-progress") else Modifier)
                .semantics {
                    contentDescription = progressLabel
                    progressBarRangeInfo = ProgressBarRangeInfo(displayFraction.value.coerceIn(0f, 1f), 0f..1f)
                    progressStateDescription(displayFraction.value, effectiveSeconds) { elapsed, total ->
                        String.format(progressStateFormat, elapsed, total)
                    }?.let { stateDescription = it }
                    customActions = listOf(
                        CustomAccessibilityAction(seekBackLabel) { model.seekBySeconds(-seekStep); true },
                        CustomAccessibilityAction(seekForwardLabel) { model.seekBySeconds(seekStep); true }
                    )
                },
            thumb = { Box(Modifier.size(if (compact) 7.dp else 12.dp).background(colors.accent, CircleShape)) },
            track = { state ->
                Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                    val mid = size.height / 2f
                    val ripplePhase = phase?.value?.also { previousPhase[0] = it } ?: previousPhase[0]
                    val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                    fun x(value: Float) = if (rtl) size.width - value else value
                    val progressX = size.width * state.value
                    val segmentThickness = (if (compact) 1.2.dp else 1.7.dp).toPx()
                    val segmentStart = (progressX + 4.dp.toPx()).coerceAtMost(size.width)
                    if (segmentStart < size.width) drawLine(
                        colors.ink.copy(alpha = .42f), Offset(x(segmentStart), mid), Offset(x(size.width), mid),
                        strokeWidth = segmentThickness, cap = StrokeCap.Round, pathEffect = remainingDash
                    )
                    if (progressX > 0) {
                        val waveLength = (if (compact) 28.dp else 36.dp).toPx()
                        // The wave grows with the played width and is flat until one period is reached, so a few pixels of progress never draw a spike.
                        val waveHeight = (if (compact) 2.15.dp else 4.9.dp).toPx() * amplitude * (progressX / waveLength).coerceAtMost(1f)
                        val taperDistance = minOf(9.dp.toPx(), progressX * .36f)
                        path.rewind()
                        path.moveTo(x(0f), mid)
                        samples.update(progressX, waveLength, taperDistance)
                        val phaseSin = sin(ripplePhase) * waveHeight
                        val phaseCos = cos(ripplePhase) * waveHeight
                        for (step in 0 until samples.count) {
                            val waveY = samples.sine[step] * phaseCos - samples.cosine[step] * phaseSin
                            path.lineTo(x(progressX * (step + 1) / samples.count), mid + waveY)
                        }
                        drawPath(path, colors.accent, style = Stroke((if (compact) 2.dp else 3.4.dp).toPx(), cap = StrokeCap.Round))
                    }
                }
            }
        )
        if (!compact && !queue) {
            val audioInfo by model.currentAudioInfo.collectAsStateWithLifecycle()
            val statusBadge = when {
                playback.phase == PlaybackPhase.Failed -> stringResource(R.string.state_unavailable).uppercase()
                !model.realPlayback -> stringResource(R.string.simulation).uppercase()
                else -> audioInfo?.label
            }
            PlaybackTimeLabels(displayFraction, effectiveSeconds, colors.ink, colors.accent, statusBadge)
        }
    }
}

private class WaveSamples {
    var count = 0
        private set
    var sine = FloatArray(0)
        private set
    var cosine = FloatArray(0)
        private set
    private var width = 0f
    private var period = 0f
    private var taper = 0f

    fun update(newWidth: Float, newPeriod: Float, newTaper: Float) {
        if (width == newWidth && period == newPeriod && taper == newTaper) return
        width = newWidth
        period = newPeriod
        taper = newTaper
        count = (width / 5).toInt().coerceAtLeast(2)
        if (sine.size < count) {
            sine = FloatArray(count + 32)
            cosine = FloatArray(count + 32)
        }
        for (step in 0 until count) {
            val position = width * (step + 1) / count
            val envelope = minOf(1f, position / taper, (width - position) / taper)
            val angle = position * 6.2831855f / period
            sine[step] = sin(angle) * envelope
            cosine[step] = cos(angle) * envelope
        }
    }
}

@Composable
private fun PlaybackTimeLabels(
    fraction: State<Float>,
    seconds: Int,
    tint: Color,
    accent: Color = tint,
    qualityLabel: String? = null
) {
    val position by remember(seconds, fraction) { derivedStateOf { (seconds * fraction.value).toInt() } }
    val monoStyle = MaterialTheme.typography.labelMedium.copy(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
        fontFeatureSettings = "tnum"
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (seconds > 0) formatTime(position) else "—", color = tint.copy(alpha = .82f), style = monoStyle)
        if (!qualityLabel.isNullOrBlank()) {
            val isOffline = qualityLabel.startsWith("OFFLINE")
            val pillFill = if (isOffline) accent.copy(alpha = .16f) else tint.copy(alpha = .09f)
            val pillBorder = if (isOffline) accent.copy(alpha = .32f) else tint.copy(alpha = .14f)
            Box(
                Modifier.clip(RoundedCornerShape(RadiusTokens.pill))
                    .background(pillFill)
                    .border(0.75.dp, pillBorder, RoundedCornerShape(RadiusTokens.pill))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    qualityLabel,
                    color = if (isOffline) accent else tint.copy(alpha = .86f),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(if (seconds > 0) "−${formatTime(seconds - position)}" else "—", color = tint.copy(alpha = .82f), style = monoStyle)
    }
}

@Composable
internal fun QueueScreen(model: MusicModel, playback: Playback, back: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf("Fila atual") }
    val haptics = LocalHapticFeedback.current
    val history by model.listeningHistory.collectAsStateWithLifecycle()
    val paletteRecord = remember(playback.track) {
        playback.track.artwork?.let { art ->
            if (playback.track.record.id == "mostarda" && playback.track.record == model.catalog.records[1]) playback.track.record
            else playback.track.record.copy(art = art)
        }
    }
    val currentColors = tones(paletteRecord, FloatingTokens.missingArtwork)
    // Internal tab keys stay stable; only the visible labels are localized.
    val destinations = listOf("Fila atual", "Histórico", "Recomendações")
    val destinationLabels = listOf(R.string.queue_current, R.string.queue_history, R.string.queue_recommendations)
        .map { stringResource(it) }
    var relatedTracks by remember(playback.track.id) { mutableStateOf<List<Track>>(emptyList()) }
    var relatedLoading by remember(playback.track.id) { mutableStateOf(false) }
    LaunchedEffect(playback.track.id, tab) {
        if (model.realPlayback && tab == "Recomendações" && relatedTracks.isEmpty()) {
            relatedLoading = true
            relatedTracks = model.youtube?.recommendations(playback.track.id).orEmpty()
            relatedLoading = false
        }
    }
    val upcoming = remember(playback.entryIds, playback.index) {
        playback.entryIds.mapIndexed { index, id -> id to index }.drop(playback.index + 1)
    }
    val offlineOnly by model.offlineOnlyMode.collectAsStateWithLifecycle()
    var similarLoading by remember(playback.track.id) { mutableStateOf(false) }
    val similarScope = rememberCoroutineScope()
    val latestPlayback by rememberUpdatedState(playback)
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val ink = currentColors.ink
    val mutedInk = ink.copy(alpha = .65f)
    val pillBg = ink.copy(alpha = .10f)
    val queueBg = Brush.verticalGradient(
        0f to currentColors.container,
        0.72f to currentColors.surface,
        1f to currentColors.surface
    )
    if (confirmClear) ModalBottomSheet(
        onDismissRequest = { confirmClear = false },
        containerColor = currentColors.container,
        contentColor = ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.clear_queue_title), color = ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.clear_queue_message), color = mutedInk, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.cancel), color = mutedInk)
                }
                Button(
                    onClick = {
                        model.clearUpcoming()
                        confirmClear = false
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    },
                    shape = RoundedCornerShape(RadiusTokens.pill),
                    colors = ButtonDefaults.buttonColors(containerColor = ink, contentColor = currentColors.surface)
                ) {
                    Text(stringResource(R.string.clear_queue))
                }
            }
        }
    }
    Column(Modifier.fillMaxSize().background(queueBg)) {
        // Mistura Queue header: "A seguir" (24sp Bold) on left, Clear + Close circular buttons on right.
        Row(
            Modifier.fillMaxWidth()
                .padding(start = 24.dp, end = 20.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                stringResource(R.string.up_next_count, upcoming.size).substringBefore(" ("),
                color = ink,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (upcoming.isNotEmpty()) {
                    MisturaCircleButton(
                        icon = Icons.Default.PlaylistRemove,
                        label = stringResource(R.string.clear_queue),
                        background = pillBg,
                        tint = ink,
                        circleSize = 44.dp,
                        iconSize = 20.dp,
                        onClick = { confirmClear = true }
                    )
                }
                MisturaCircleButton(
                    icon = Icons.Default.Close,
                    label = stringResource(R.string.back),
                    background = ink.copy(alpha = .12f),
                    tint = ink,
                    circleSize = 44.dp,
                    iconSize = 20.dp,
                    onClick = back
                )
            }
        }
        QueueDestinations(destinationLabels, destinationLabels[destinations.indexOf(tab).coerceAtLeast(0)], currentColors) {
            val next = destinations[destinationLabels.indexOf(it)]
            if (next != tab) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            tab = next
        }
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                if (MotionSystem.reducedMotion()) fadeIn(snap()) togetherWith fadeOut(snap())
                else {
                    val forward = destinations.indexOf(targetState) >= destinations.indexOf(initialState)
                    val offset = { w: Int -> if (forward) w / 6 else -w / 6 }
                    val exitOffset = { w: Int -> if (forward) -w / 8 else w / 8 }
                    (slideInHorizontally(tween(MotionSystem.state, easing = MotionSystem.easeOut), offset) + fadeIn(tween(MotionSystem.state, easing = MotionSystem.easeOut)))
                        .togetherWith(slideOutHorizontally(tween(MotionSystem.feedback, easing = MotionSystem.easeOut), exitOffset) + fadeOut(tween(MotionSystem.feedback, easing = MotionSystem.easeOut)))
                }
            },
            label = "queue-tabs-content"
        ) { activeTab ->
        val queueScroll = rememberLazyListState()
        LazyColumn(
            Modifier.fillMaxSize().scrollAwareContinuity(queueScroll, lowerControls = 8.dp),
            state = queueScroll,
            contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp)
        ) {
            if (activeTab == "Fila atual") {
                item {
                    QueueNowPlaying(model, playback, currentColors)
                }
                item {
                    val upcomingSeconds = remember(upcoming, playback.queue) { upcoming.sumOf { playback.queue[it.second].seconds } }
                    val progressState = model.progress.collectAsStateWithLifecycle()
                    val secondsLeft by remember(playback.track, upcomingSeconds, progressState) {
                        derivedStateOf { upcomingSeconds + (playback.track.seconds * (1f - progressState.value)).toInt().coerceAtLeast(0) }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            stringResource(R.string.up_next_count, upcoming.size),
                            color = mutedInk,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (secondsLeft > 0) Text(
                            stringResource(R.string.time_remaining, formatTime(secondsLeft)),
                            color = mutedInk,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
                if (upcoming.isEmpty()) item {
                    Column(Modifier.padding(horizontal = 24.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.autoplay_desc), color = mutedInk, style = MaterialTheme.typography.bodyMedium)
                        if (playback.track.canSeedSimilar(model.realPlayback, offlineOnly)) FilledTonalButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                similarLoading = true
                                similarScope.launch {
                                    val seed = latestPlayback.track.id
                                    val recommendations = withTimeoutOrNull(8_000) { model.youtube?.recommendations(seed) }.orEmpty()
                                    recommendations.uniqueSuggestions(existing = latestPlayback.queue, limit = SIMILAR_BATCH).forEach(model::enqueue)
                                    similarLoading = false
                                }
                            },
                            enabled = !similarLoading,
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = ink.copy(alpha = .14f), contentColor = ink)
                        ) {
                            if (similarLoading) CircularProgressIndicator(Modifier.size(18.dp), color = ink, strokeWidth = 2.dp)
                            else Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.queue_play_similar))
                        }
                    }
                }
                items(upcoming, key = { it.first }) { (entryId, index) ->
                    val track = playback.queue[index]
                    val currentIndex by rememberUpdatedState(index)
                    val firstUpcoming by rememberUpdatedState(playback.index + 1)
                    val lastUpcoming by rememberUpdatedState(playback.queue.lastIndex)
                    var distance by remember { mutableFloatStateOf(0f) }
                    var rowHeight by remember { mutableIntStateOf(0) }
                    var raised by remember { mutableStateOf(false) }
                    val reorderLabel = stringResource(R.string.reorder_item, track.title)
                    val moveUpLabel = stringResource(R.string.move_up)
                    val moveDownLabel = stringResource(R.string.move_down)
                    val settle by animateFloatAsState(distance, MotionSystem.spatial(), label = "fila")
                    Box(
                        Modifier.animateItem(placementSpec = if (raised) null else MotionSystem.spatial())
                            .zIndex(if (raised) 1f else 0f)
                            .offset { IntOffset(0, (if (raised) distance else settle).roundToInt()) }
                            .fillMaxWidth().heightIn(min = 64.dp).onSizeChanged { rowHeight = it.height }
                            .background(if (raised) ink.copy(alpha = .12f) else Color.Transparent)
                    ) {
                        val canUp = index > playback.index + 1
                        val canDown = index < playback.queue.lastIndex
                        fun move(to: Int): Boolean {
                            model.move(index, to)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            return true
                        }
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable(onClickLabel = stringResource(R.string.play), role = Role.Button) {
                                    model.playQueued(entryId)
                                }
                                .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PlaybackArtwork(track.artwork, Modifier.size(48.dp), 10.dp, currentColors, track.record.artworkUrl)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    track.title,
                                    color = ink,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    displayArtist(track),
                                    color = mutedInk,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TrackAction(
                                    Icons.Default.Close,
                                    stringResource(R.string.remove_from_queue, track.title),
                                    mutedInk
                                ) { model.remove(index) }
                                Box(
                                    Modifier.size(48.dp).pointerInput(entryId, model) {
                                        var dragIndex = 0
                                        detectVerticalDragGestures(
                                            onDragStart = { dragIndex = currentIndex; distance = 0f; raised = true },
                                            onDragCancel = { raised = false; distance = 0f },
                                            onDragEnd = { raised = false; distance = 0f }
                                        ) { change, amount ->
                                            change.consume()
                                            if (rowHeight > 0) {
                                                distance += amount
                                                while (distance >= rowHeight && dragIndex < lastUpcoming) {
                                                    model.move(dragIndex, dragIndex + 1)
                                                    dragIndex += 1
                                                    distance -= rowHeight
                                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                }
                                                while (distance <= -rowHeight && dragIndex > firstUpcoming) {
                                                    model.move(dragIndex, dragIndex - 1)
                                                    dragIndex -= 1
                                                    distance += rowHeight
                                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                }
                                                distance = distance.coerceIn(
                                                    if (dragIndex == firstUpcoming) 0f else -rowHeight.toFloat(),
                                                    if (dragIndex == lastUpcoming) 0f else rowHeight.toFloat()
                                                )
                                            }
                                        }
                                    }.semantics {
                                        contentDescription = reorderLabel
                                        customActions = listOfNotNull(
                                            if (canUp) CustomAccessibilityAction(moveUpLabel) { move(index - 1) } else null,
                                            if (canDown) CustomAccessibilityAction(moveDownLabel) { move(index + 1) } else null
                                        )
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.DragHandle, null, Modifier.size(22.dp), tint = ink.copy(alpha = .50f))
                                }
                            }
                        }
                    }
                }
            } else {
                val tracks = if (activeTab == "Histórico") (playback.history + history).distinctBy(Track::id)
                    else if (model.realPlayback) relatedTracks else model.catalog.tracks.filter { it !in playback.queue }
                if (activeTab == "Recomendações" && relatedLoading) {
                    items(5) { TrackSkeleton() }
                } else if (tracks.isEmpty()) {
                    item { Text(stringResource(R.string.no_tracks_here), Modifier.padding(24.dp), color = mutedInk) }
                } else items(tracks, key = { it.id }) { track ->
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clickable(onClickLabel = stringResource(R.string.play), role = Role.Button) {
                                model.play(tracks, track)
                            }
                            .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PlaybackArtwork(track.artwork, Modifier.size(48.dp), 10.dp, currentColors, track.record.artworkUrl)
                        Column(Modifier.weight(1f)) {
                            Text(
                                track.title,
                                color = ink,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                displayArtist(track),
                                color = mutedInk,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (track.available) {
                            TrackAction(Icons.Default.Add, stringResource(R.string.add_to_queue), ink) {
                                model.enqueue(track)
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            }
                        }
                    }
                }
            }
        }
        }
        // Compact shuffle / repeat pill anchored at the bottom in the artwork palette.
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .clip(CircleShape)
                .background(pillBg)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val repeatLabel = stringResource(when (playback.repeat) {
                RepeatMode.Off -> R.string.repeat
                RepeatMode.All -> R.string.repeat_queue_action
                RepeatMode.One -> R.string.repeat_track_action
            })
            QueueToggle(
                Icons.Default.Shuffle,
                stringResource(if (playback.shuffled) R.string.shuffle_on else R.string.shuffle_label),
                playback.shuffled,
                currentColors
            ) {
                model.shuffle()
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
            Box(Modifier.width(1.dp).height(20.dp).background(ink.copy(alpha = .14f)))
            QueueToggle(
                if (playback.repeat == RepeatMode.One) Icons.Default.RepeatOne else Icons.Default.Repeat,
                repeatLabel,
                playback.repeat != RepeatMode.Off,
                currentColors
            ) {
                model.repeat()
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
        }
    }
}

@Composable
private fun QueueDestinations(labels: List<String>, tab: String, colors: Tones, onSelect: (String) -> Unit) {
    BoxWithConstraints(
        Modifier.padding(horizontal = 24.dp).fillMaxWidth()
            .clip(CircleShape)
            .background(colors.ink.copy(alpha = .09f))
            .padding(4.dp)
            .selectableGroup()
    ) {
        val width = maxWidth / labels.size
        val selected = labels.indexOf(tab)
        val offset by animateDpAsState(width * selected, MotionSystem.spatialSpec(), label = "destino da fila")
        val fill = colors.ink.copy(alpha = .16f)
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier.offset { IntOffset(offset.roundToPx(), 0) }
                    .width(width)
                    .fillMaxHeight()
                    .background(fill, CircleShape)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            labels.forEach { label ->
                Box(
                    Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape)
                        .selectable(label == tab, role = Role.Tab, onClick = { onSelect(label) })
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (label == tab) colors.ink else colors.ink.copy(alpha = .62f),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (label == tab) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueNowPlaying(model: MusicModel, playback: Playback, colors: Tones) {
    val track = playback.track
    val haptics = LocalHapticFeedback.current
    val toggleInteraction = remember { MutableInteractionSource() }
    val toggleLabel = stringResource(if (playback.playing) R.string.pause else R.string.play)
    val playColors = Tones(
        surface = colors.surface,
        container = colors.container,
        ink = colors.ink,
        accent = colors.ink,
        onAccent = colors.surface
    )
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.ink.copy(alpha = .09f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlaybackArtwork(track.artwork, Modifier.size(48.dp), 10.dp, colors, track.record.artworkUrl)
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                color = colors.ink,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                displayArtist(track),
                color = colors.ink.copy(alpha = .65f),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            Modifier.size(48.dp)
                .tactilePress(toggleInteraction, .92f)
                .clip(CircleShape)
                .clickable(interactionSource = toggleInteraction, indication = ripple(), role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    model.toggle()
                }
                .semantics { contentDescription = toggleLabel },
            contentAlignment = Alignment.Center
        ) {
            PlaybackFace(
                playing = playback.playing,
                colors = playColors,
                shape = CircleShape,
                iconSize = 20.dp,
                modifier = Modifier.size(42.dp)
            )
        }
    }
}

@Composable
private fun RowScope.QueueToggle(icon: ImageVector, label: String, active: Boolean, colors: Tones, onClick: () -> Unit) {
    val fillSpec: androidx.compose.animation.core.AnimationSpec<Color> =
        if (MotionSystem.reducedMotion()) snap() else tween(MotionSystem.state)
    val fill by animateColorAsState(if (active) colors.ink.copy(alpha = .18f) else Color.Transparent,
        fillSpec, label = "estado da fila")
    val tint = if (active) colors.ink else colors.ink.copy(alpha = .70f)
    Row(
        Modifier.weight(1f).heightIn(min = 48.dp).padding(horizontal = 2.dp)
            .clip(CircleShape).background(fill)
            .toggleable(active, role = Role.Switch, onValueChange = { onClick() })
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint)
        Text(
            label,
            Modifier.padding(start = 7.dp),
            color = tint,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Show id of a podcast episode (its record id), or null when unknown (placeholder ids from feeds without a show link). */
internal fun Track.podcastShowId(): String? =
    record.id.takeIf { isPodcast && it.isNotBlank() && !it.startsWith("ytm-podcast:") && !it.startsWith("ytm-album:") }

/** Seeds the show record like the Podcasts tab does, so the show screen has title and artwork immediately. */
internal fun openPodcastShow(track: Track, showId: String, model: MusicModel, open: (String) -> Unit) {
    if (showId !in model.remoteRecords) model.remoteRecords[showId] = track.record
    open("ytm-podcast/$showId")
}

@Composable
internal fun TrackActionsSheet(
    track: Track,
    model: MusicModel,
    saved: Set<String>,
    colors: Tones,
    open: ((String) -> Unit)?,
    downloaded: Boolean? = null,
    albumLabelRes: Int = R.string.open_collection,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var choosePlaylist by remember { mutableStateOf(false) }
    var showSleepOptions by remember { mutableStateOf(false) }
    var showEpisodeSummary by remember { mutableStateOf(false) }
    val sleepRemaining by model.sleepTimerSeconds.collectAsStateWithLifecycle()
    if (showEpisodeSummary) {
        EpisodeAiSummarySheet(
            track = track,
            model = model,
            colors = colors,
            openSettings = { open?.invoke("settings") },
            onDismiss = {
                showEpisodeSummary = false
                onDismiss()
            }
        )
        return
    }
    if (choosePlaylist) AddToPlaylistDialog(track, model) {
        choosePlaylist = false
        onDismiss()
    }
    val sheetColor = lerp(colors.surface, colors.container, .42f)
    val favoriteKey = libraryKey(LibraryKind.Track, track.id)
    val isFavorite = favoriteKey in saved
    val artistName = displayArtist(track)

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = RadiusTokens.sheet, topEnd = RadiusTokens.sheet),
        containerColor = sheetColor,
        contentColor = colors.ink,
        dragHandle = {
            Box(
                Modifier.padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.ink.copy(alpha = .28f))
            )
        }
    ) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TrackArtwork(track, colors, size = 52.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        track.title,
                        color = colors.ink,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOf(artistName, track.record.name).filter(String::isNotBlank).joinToString(" · "),
                        color = colors.ink.copy(alpha = .74f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalIconToggleButton(
                    checked = isFavorite,
                    onCheckedChange = {
                        haptics.performHapticFeedback(
                            if (isFavorite) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
                        )
                        model.save(favoriteKey, track)
                    },
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                        containerColor = colors.container,
                        contentColor = colors.ink,
                        checkedContainerColor = colors.selected,
                        checkedContentColor = colors.accent
                    )
                ) {
                    Icon(
                        if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        stringResource(if (isFavorite) R.string.remove_favorite else R.string.add_favorite)
                    )
                }
            }

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.container)
            ) {
                if (track.isPodcast) {
                    SheetActionRow(
                        icon = Icons.Default.AutoAwesome,
                        label = stringResource(R.string.ai_podcast_summary),
                        subtitle = track.title,
                        colors = colors
                    ) {
                        showEpisodeSummary = true
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = Dp.Hairline, color = colors.ink.copy(alpha = .10f))
                }
                val showId = track.podcastShowId()
                if (open != null && track.isPodcast) {
                    // An episode has no album or artist page: its equivalent destination is the show.
                    if (showId != null) {
                        SheetActionRow(
                            icon = Icons.Default.Album,
                            label = stringResource(R.string.view_show),
                            subtitle = track.record.name.takeIf(String::isNotBlank),
                            colors = colors
                        ) {
                            onDismiss()
                            openPodcastShow(track, showId, model, open)
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = Dp.Hairline, color = colors.ink.copy(alpha = .10f))
                    }
                } else if (open != null) {
                    SheetActionRow(
                        icon = Icons.Default.Album,
                        label = stringResource(albumLabelRes),
                        subtitle = track.record.name.takeIf(String::isNotBlank),
                        colors = colors
                    ) {
                        onDismiss()
                        if (track.id.startsWith(YTM_PREFIX)) {
                            model.detailTracks[track.id] = track
                            open("track-detail/album/${track.id}")
                        } else open("record/${track.record.id}")
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = Dp.Hairline, color = colors.ink.copy(alpha = .10f))
                    SheetActionRow(
                        icon = Icons.Default.Person,
                        label = stringResource(R.string.view_artist),
                        subtitle = artistName,
                        colors = colors
                    ) {
                        onDismiss()
                        if (track.id.startsWith(YTM_PREFIX)) {
                            model.detailTracks[track.id] = track
                            open("track-detail/artist/${track.id}")
                        } else open("artist/${track.record.id}")
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = Dp.Hairline, color = colors.ink.copy(alpha = .10f))
                }
                if (track.available) {
                    SheetActionRow(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        label = stringResource(R.string.add_to_queue),
                        colors = colors
                    ) {
                        model.enqueue(track)
                        onDismiss()
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = Dp.Hairline, color = colors.ink.copy(alpha = .10f))
                    SheetActionRow(
                        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                        label = stringResource(R.string.add_to_playlist),
                        colors = colors
                    ) {
                        choosePlaylist = true
                    }
                    if (onRemoveFromPlaylist != null) {
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = Dp.Hairline, color = colors.ink.copy(alpha = .10f))
                        SheetActionRow(
                            icon = Icons.Default.Close,
                            label = stringResource(R.string.remove_from_playlist),
                            colors = colors
                        ) {
                            onDismiss()
                            onRemoveFromPlaylist()
                        }
                    }
                    val downloadedSet by model.downloaded.collectAsStateWithLifecycle()
                    val effectiveDownloaded = downloaded ?: (track.id in downloadedSet)
                    val downloadingNow = track.id in model.downloadingProgress.collectAsStateWithLifecycle().value
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = Dp.Hairline, color = colors.ink.copy(alpha = .10f))
                    SheetActionRow(
                        icon = if (effectiveDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        label = stringResource(when {
                            downloadingNow -> R.string.offline_cancel_download
                            effectiveDownloaded -> R.string.remove_simulated_download
                            else -> R.string.simulate_download
                        }),
                        colors = colors
                    ) {
                        model.toggleDownload(track)
                        onDismiss()
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = Dp.Hairline, color = colors.ink.copy(alpha = .10f))
                }
                SheetActionRow(
                    icon = Icons.Default.Bedtime,
                    label = stringResource(R.string.settings_sleep_timer),
                    subtitle = sleepRemaining?.let { formatTime(it) },
                    colors = colors
                ) {
                    showSleepOptions = !showSleepOptions
                }
                if (showSleepOptions) {
                    Row(
                        Modifier.fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 30, 45, 60).forEach { mins ->
                            val selectedTimer = sleepRemaining != null && (sleepRemaining!! + 59) / 60 == mins
                            FilterChip(
                                selected = selectedTimer,
                                onClick = {
                                    model.setSleepTimer(if (selectedTimer) null else mins)
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onDismiss()
                                },
                                label = { Text(stringResource(R.string.minutes, mins), style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = colors.surface,
                                    labelColor = colors.ink,
                                    selectedContainerColor = colors.selected,
                                    selectedLabelColor = colors.accent
                                )
                            )
                        }
                        if (sleepRemaining != null) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    model.setSleepTimer(null)
                                    onDismiss()
                                },
                                label = { Text(stringResource(R.string.settings_off), style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = colors.surface,
                                    labelColor = colors.ink
                                )
                            )
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = Dp.Hairline, color = colors.ink.copy(alpha = .10f))
                SheetActionRow(
                    icon = Icons.Default.Share,
                    label = stringResource(R.string.share),
                    colors = colors
                ) {
                    onDismiss()
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "${track.title} · $artistName")
                    context.startActivity(Intent.createChooser(send, null))
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    subtitle: String? = null,
    colors: Tones,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .tactilePress(interaction, .975f)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(colors.highlight),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, Modifier.size(20.dp), colors.accent)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                label,
                color = colors.ink,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    color = colors.ink.copy(alpha = .78f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun LyricsScreen(model: MusicModel, playback: Playback, back: () -> Unit, colors: Tones,
    presentation: LyricsPresentation? = null
) {
    val fraction = model.progress.collectAsStateWithLifecycle()
    val realSec by model.realDurationSeconds.collectAsStateWithLifecycle()
    val track = playback.track
    val durationMs = (realSec.takeIf { it > 0 } ?: track.seconds.takeIf { it > 0 } ?: 180) * 1000L
    var remoteLyrics by remember(track.id) { mutableStateOf<Lyrics?>(null) }
    var lyricsLoading by remember(track.id) {
        mutableStateOf(presentation == null && model.realPlayback && track.id.startsWith(YTM_PREFIX))
    }
    LaunchedEffect(track.id, presentation, model.realPlayback) {
        if (presentation == null && model.realPlayback && track.id.startsWith(YTM_PREFIX)) {
            lyricsLoading = true
            remoteLyrics = null
            val fromLrclib = LrclibClient.fetch(track)
            remoteLyrics = if (fromLrclib !is Lyrics.Unavailable) {
                fromLrclib
            } else {
                val ytmText = model.youtube?.ytmLyrics(track.id)
                val lines = ytmText?.lines()?.map(String::trim)?.filter(String::isNotEmpty).orEmpty()
                if (lines.isNotEmpty()) Lyrics.Plain(lines) else fromLrclib
            }
            lyricsLoading = false
        } else {
            lyricsLoading = false
        }
    }
    val lyrics = remember(track, presentation, model.realPlayback, remoteLyrics) {
        val fixture = { originalLyrics.forTrack(track) as Lyrics.Synced }
        when (presentation) {
            LyricsPresentation.Synced -> fixture()
            LyricsPresentation.Plain -> Lyrics.Plain(fixture().lines.map(LyricLine::text))
            LyricsPresentation.Unavailable -> Lyrics.Unavailable
            null -> if (model.realPlayback) remoteLyrics ?: Lyrics.Unavailable else fixture()
        }
    }
    val lines = (lyrics as? Lyrics.Synced)?.lines.orEmpty()
    val active by remember(lines, durationMs) {
        derivedStateOf { activeLyricLine(lines, (fraction.value * durationMs).toLong()) }
    }
    var sync by rememberSaveable(playback.track.id) { mutableStateOf(true) }
    val geminiConfigured by model.geminiConfigured.collectAsStateWithLifecycle()
    val aiScope = rememberCoroutineScope()
    val langTag = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].toLanguageTag()
    var showTranslation by remember(playback.track.id) { mutableStateOf(false) }
    var translatedLines by remember(playback.track.id) { mutableStateOf<List<String>?>(null) }
    var translating by remember(playback.track.id) { mutableStateOf(false) }
    var translateError by remember(playback.track.id) { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()
    LaunchedEffect(list) {
        list.interactionSource.interactions.collect { if (it is DragInteraction.Start) sync = false }
    }
    val reducedMotion = MotionSystem.reducedMotion()
    val haptics = LocalHapticFeedback.current
    val lyricsBg = Brush.verticalGradient(
        0f to colors.container,
        0.72f to colors.surface,
        1f to colors.surface
    )
    Column(
        Modifier.fillMaxSize()
            .background(lyricsBg)
    ) {
        // B-Letra header: 44dp artwork (r=10), title 15sp SemiBold + artist 13sp, circular close button on right.
        Row(
            Modifier.fillMaxWidth()
                .padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Crossfade(
                playback.track.artwork to playback.track.record.artworkUrl,
                animationSpec = if (reducedMotion) snap() else tween(MotionSystem.color),
                label = "lyrics-art"
            ) { (art, url) ->
                PlaybackArtwork(art, Modifier.size(44.dp), 10.dp, colors, url)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    playback.track.title,
                    color = colors.ink,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    displayArtist(playback.track),
                    color = colors.ink.copy(alpha = .70f),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            MisturaCircleButton(
                icon = Icons.Default.Close,
                label = stringResource(R.string.back),
                background = colors.ink.copy(alpha = .12f),
                tint = colors.ink,
                circleSize = 44.dp,
                iconSize = 20.dp,
                onClick = back
            )
        }
        if (geminiConfigured && !lyricsLoading) {
            val rawLines = when (val l = lyrics) {
                is Lyrics.Synced -> l.lines.map { it.text }
                is Lyrics.Plain -> l.lines
                else -> emptyList()
            }
            if (rawLines.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = showTranslation,
                        onClick = {
                            if (showTranslation) {
                                showTranslation = false
                            } else if (translatedLines != null) {
                                showTranslation = true
                            } else if (!translating) {
                                val apiKey = model.geminiApiKey() ?: return@FilterChip
                                translating = true
                                translateError = null
                                aiScope.launch {
                                    try {
                                        val result = GeminiClient.translateLines(apiKey, rawLines, langTag)
                                        translatedLines = result
                                        showTranslation = result != null
                                        if (result == null) translateError = GeminiClient.lastError ?: "Error"
                                    } finally {
                                        translating = false
                                    }
                                }
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp)) },
                        label = {
                            Text(
                                stringResource(
                                    when {
                                        translating -> R.string.ai_lyrics_loading
                                        showTranslation -> R.string.ai_lyrics_original
                                        else -> R.string.ai_lyrics_translate
                                    }
                                ),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        shape = RoundedCornerShape(RadiusTokens.pill),
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.ink.copy(alpha = .10f),
                            labelColor = colors.ink,
                            iconColor = colors.ink,
                            selectedContainerColor = colors.ink.copy(alpha = .22f),
                            selectedLabelColor = colors.ink,
                            selectedLeadingIconColor = colors.ink
                        )
                    )
                }
                translateError?.let {
                    Text(
                        stringResource(R.string.ai_error_generic),
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 2.dp),
                        color = colors.ink.copy(alpha = .72f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        if (lyricsLoading) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp, vertical = 36.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                listOf(.74f, .90f, .62f, .84f, .52f).forEach { w ->
                    ShimmerBox(Modifier.fillMaxWidth(w).height(30.dp), colors, RoundedCornerShape(10.dp))
                }
            }
        } else if (lyrics == Lyrics.Unavailable) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Lyrics, null, Modifier.size(40.dp), colors.ink.copy(alpha = .45f))
                    ContentNotice(
                        stringResource(R.string.lyrics_unavailable),
                        stringResource(R.string.lyrics_unavailable_hint),
                        colors = colors
                    )
                }
            }
        } else if (lyrics is Lyrics.Plain) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Text(
                            stringResource(R.string.lyrics_unsynced),
                            color = colors.ink.copy(alpha = .60f),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    itemsIndexed(lyrics.lines, key = { index, _ -> "${track.id}-plain-$index" }) { index, line ->
                        val translated = if (showTranslation) translatedLines?.getOrNull(index)?.takeIf(String::isNotBlank) else null
                        Column(Modifier.fillMaxWidth()) {
                            Text(
                                line,
                                color = colors.ink,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 26.sp,
                                    lineHeight = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp
                                )
                            )
                            androidx.compose.animation.AnimatedVisibility(
                                visible = translated != null,
                                enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(MotionSystem.state)),
                                exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(MotionSystem.feedback))
                            ) {
                                Text(
                                    translated.orEmpty(),
                                    Modifier.padding(top = 4.dp),
                                    color = colors.ink.copy(alpha = .68f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
                Box(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().height(20.dp)
                        .background(Brush.verticalGradient(listOf(colors.container, Color.Transparent)))
                )
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(24.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, colors.surface)))
                )
            }
        } else BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val readingSpace = (maxHeight * .22f).coerceIn(28.dp, 136.dp)
            val offset = with(LocalDensity.current) { readingSpace.roundToPx() }
            LaunchedEffect(active, sync, offset) {
                if (sync) {
                    if (ValueAnimator.areAnimatorsEnabled()) list.animateScrollToItem(active, -offset)
                    else list.scrollToItem(active, -offset)
                }
            }
            LazyColumn(
                Modifier.fillMaxSize().scrollAwareContinuity(list, lowerControls = 8.dp),
                state = list,
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = readingSpace, bottom = readingSpace * 1.6f),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                itemsIndexed(lines, key = { index, line -> "${track.id}-$index-${line.atMs}" }) { index, line ->
                    val delta = index - active
                    val current = delta == 0
                    val targetAlpha = when {
                        current -> 1f
                        delta == 1 -> .45f
                        delta == -1 -> .30f
                        abs(delta) == 2 -> .25f
                        else -> .18f
                    }
                    val verseAlpha by animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = if (reducedMotion) snap() else tween(MotionSystem.state, easing = MotionSystem.easeOut),
                        label = "verso-opacidade"
                    )
                    val translated = if (showTranslation) translatedLines?.getOrNull(index)?.takeIf(String::isNotBlank) else null
                    Column(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .graphicsLayer { alpha = verseAlpha }
                            .clickable(onClickLabel = stringResource(R.string.seek_to_verse), role = Role.Button) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                model.seek(line.atMs / durationMs.toFloat())
                                sync = true
                            }
                            .semantics { selected = current }
                            .padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            line.text,
                            color = colors.ink,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 32.sp,
                                lineHeight = 37.sp,
                                letterSpacing = (-0.6).sp
                            )
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = translated != null,
                            enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(MotionSystem.state)),
                            exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(MotionSystem.feedback))
                        ) {
                            Text(
                                translated.orEmpty(),
                                Modifier.padding(top = 4.dp),
                                color = colors.ink.copy(alpha = .74f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(24.dp)
                    .background(Brush.verticalGradient(listOf(colors.container, Color.Transparent)))
            )
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(28.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, colors.surface)))
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = !sync && lyrics is Lyrics.Synced,
                enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(MotionSystem.state, easing = MotionSystem.easeOut)),
                exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(MotionSystem.feedback, easing = MotionSystem.easeOut)),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
            ) {
                FilledTonalButton(
                    onClick = { sync = true },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colors.ink.copy(alpha = .16f),
                        contentColor = colors.ink
                    )
                ) { Text(stringResource(R.string.resume_sync)) }
            }
        }
        // B-Letra footer: slim 5dp straight progress bar + centered minimal transport (prev 48dp, play 64dp, next 48dp).
        Column(
            Modifier.fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!model.realPlayback && lyrics != Lyrics.Unavailable) {
                Text(
                    stringResource(R.string.lyrics_simulation),
                    Modifier.padding(bottom = 4.dp),
                    color = colors.ink.copy(alpha = .58f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            MisturaCompactProgress(model, playback, colors)
            Spacer(Modifier.height(6.dp))
            MisturaCompactControls(model, playback.playing, colors, isPodcast = track.isPodcast)
        }
    }
}

@Composable
private fun MisturaCompactProgress(
    model: MusicModel,
    playback: Playback,
    colors: Tones
) {
    val fraction = model.progress.collectAsStateWithLifecycle()
    val realSeconds by model.realDurationSeconds.collectAsStateWithLifecycle()
    val effectiveSeconds = if (realSeconds > 0) realSeconds else playback.track.seconds
    val slider = remember { SliderState() }
    var dragging by remember { mutableStateOf(false) }
    val displayFraction = remember(slider, fraction) {
        derivedStateOf { if (dragging) slider.value else fraction.value }
    }
    val progressLabel = stringResource(R.string.track_progress)
    val progressStateFormat = stringResource(R.string.player_progress_state)
    val hapticView = LocalView.current
    val seekHaptics = remember { SeekHapticTracker() }
    val reducedMotion = MotionSystem.reducedMotion()
    val thumbAlpha by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(140, easing = MotionSystem.easeOut),
        label = "lyrics-thumb-alpha"
    )
    LaunchedEffect(slider, fraction) {
        snapshotFlow { fraction.value }.collect { if (!dragging) slider.value = it }
    }
    Slider(
        state = slider,
        onValueChange = {
            val now = android.os.SystemClock.uptimeMillis()
            if (!dragging) seekHaptics.begin(hapticView, it, effectiveSeconds.toFloat(), now)
            else seekHaptics.move(hapticView, it, effectiveSeconds.toFloat(), now)
            dragging = true
            slider.value = it
        },
        onValueChangeFinished = {
            dragging = false
            seekHaptics.end(hapticView)
            model.seek(slider.value)
        },
        modifier = Modifier.fillMaxWidth().requiredHeight(48.dp)
            .semantics {
                contentDescription = progressLabel
                progressBarRangeInfo = ProgressBarRangeInfo(displayFraction.value.coerceIn(0f, 1f), 0f..1f)
                progressStateDescription(displayFraction.value, effectiveSeconds) { elapsed, total ->
                    String.format(progressStateFormat, elapsed, total)
                }?.let { stateDescription = it }
            },
        thumb = {
            Box(
                Modifier.size(12.dp)
                    .graphicsLayer { alpha = thumbAlpha }
                    .background(colors.ink, CircleShape)
            )
        },
        track = { state ->
            Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                val trackHeight = 5.dp.toPx()
                val top = (size.height - trackHeight) / 2f
                val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                val playedWidth = (size.width * state.value.coerceIn(0f, 1f)).coerceAtMost(size.width)
                drawRoundRect(
                    color = colors.ink.copy(alpha = .20f),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, trackHeight),
                    cornerRadius = radius
                )
                if (playedWidth > 0f) {
                    val playedLeft = if (rtl) size.width - playedWidth else 0f
                    drawRoundRect(
                        color = colors.ink,
                        topLeft = Offset(playedLeft, top),
                        size = Size(playedWidth, trackHeight),
                        cornerRadius = radius
                    )
                }
            }
        }
    )
}

@Composable
private fun MisturaCompactControls(
    model: MusicModel,
    playing: Boolean,
    colors: Tones,
    isPodcast: Boolean
) {
    val haptics = LocalHapticFeedback.current
    val prevInteraction = remember { MutableInteractionSource() }
    val centerInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val prevIcon = if (isPodcast) Icons.Rounded.Replay10 else Icons.Rounded.SkipPrevious
    val nextIcon = if (isPodcast) Icons.Rounded.Forward30 else Icons.Rounded.SkipNext
    val prevLabel = stringResource(if (isPodcast) R.string.skip_back_10 else R.string.previous_track)
    val nextLabel = stringResource(if (isPodcast) R.string.skip_forward_30 else R.string.next_track)
    val toggleLabel = stringResource(if (playing) R.string.pause else R.string.play)
    val playColors = Tones(
        surface = colors.surface,
        container = colors.container,
        ink = colors.ink,
        accent = colors.ink,
        onAccent = colors.surface
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp)
                .tactilePress(prevInteraction, .90f)
                .clip(CircleShape)
                .clickable(interactionSource = prevInteraction, indication = ripple(bounded = false, radius = 24.dp), role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    if (isPodcast) model.seekBySeconds(-10) else model.previous()
                }
                .semantics { contentDescription = prevLabel },
            contentAlignment = Alignment.Center
        ) {
            Icon(prevIcon, null, Modifier.size(28.dp), tint = colors.ink)
        }
        Box(
            Modifier.size(64.dp)
                .tactilePress(centerInteraction, .93f)
                .clip(CircleShape)
                .clickable(interactionSource = centerInteraction, indication = ripple(), role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    model.toggle()
                }
                .semantics { contentDescription = toggleLabel },
            contentAlignment = Alignment.Center
        ) {
            PlaybackFace(
                playing = playing,
                colors = playColors,
                shape = CircleShape,
                iconSize = 26.dp,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            Modifier.size(48.dp)
                .tactilePress(nextInteraction, .90f)
                .clip(CircleShape)
                .clickable(interactionSource = nextInteraction, indication = ripple(bounded = false, radius = 24.dp), role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    if (isPodcast) model.seekBySeconds(30) else model.next()
                }
                .semantics { contentDescription = nextLabel },
            contentAlignment = Alignment.Center
        ) {
            Icon(nextIcon, null, Modifier.size(28.dp), tint = colors.ink)
        }
    }
}

@Composable
private fun ExoVideoSurface(
    player: androidx.media3.exoplayer.ExoPlayer?,
    modifier: Modifier = Modifier
) {
    if (player == null) return
    var aspectRatio by remember(player) { mutableFloatStateOf(16f / 9f) }

    DisposableEffect(player) {
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspectRatio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                }
            }
        }
        val currentSize = player.videoSize
        if (currentSize.width > 0 && currentSize.height > 0) {
            aspectRatio = (currentSize.width.toFloat() * currentSize.pixelWidthHeightRatio) / currentSize.height.toFloat()
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
        }
    }

    BoxWithConstraints(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        val ratio = aspectRatio.coerceIn(0.5f, 2.6f)
        val availW = maxWidth
        val availH = maxHeight
        val fitW = minOf(availW, availH * ratio)
        val fitH = fitW / ratio
        key(player) {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    android.view.TextureView(ctx).apply {
                        layoutParams = android.view.ViewGroup.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { tv ->
                    player.setVideoTextureView(tv)
                },
                onRelease = { tv ->
                    player.clearVideoTextureView(tv)
                },
                modifier = Modifier.align(Alignment.Center).width(fitW).height(fitH)
            )
        }
    }
}

@Composable
private fun FullscreenVideoDialog(
    model: MusicModel,
    playback: Playback,
    colors: Tones,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    var showControls by remember { mutableStateOf(true) }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(showControls, playback.playing) {
        if (showControls && playback.playing) {
            kotlinx.coroutines.delay(3_500L)
            showControls = false
        }
    }

    DisposableEffect(activity) {
        val prevOrientation = activity?.requestedOrientation ?: android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val window = activity?.window
        val controller = if (window != null) androidx.core.view.WindowInsetsControllerCompat(window, window.decorView) else null
        controller?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        onDispose {
            activity?.requestedOrientation = prevOrientation
            controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = androidx.compose.ui.platform.LocalView.current
        val reducedMotion = MotionSystem.reducedMotion()
        DisposableEffect(dialogView) {
            val dialogWindow = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            val dialogController = if (dialogWindow != null) {
                androidx.core.view.WindowInsetsControllerCompat(dialogWindow, dialogWindow.decorView)
            } else null
            dialogController?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            dialogController?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            onDispose {
                dialogController?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
        val cinemaAccent = if (contrast(colors.accent, Color.Black) >= 4.5f) colors.accent else NeutralDark.accent
        val cinemaTones = Tones(
            surface = Color.Black,
            container = Color(0xFF14181E),
            ink = Color.White,
            accent = cinemaAccent,
            onAccent = readableOn(cinemaAccent)
        )
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showControls = !showControls }
        ) {
            ExoVideoSurface(
                player = model.videoPlayer(),
                modifier = Modifier.fillMaxSize()
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = showControls,
                enter = if (reducedMotion) androidx.compose.animation.EnterTransition.None else fadeIn(tween(180)),
                exit = if (reducedMotion) androidx.compose.animation.ExitTransition.None else fadeOut(tween(220)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = .45f))
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    // Top bar
                    Row(
                        Modifier.align(Alignment.TopStart).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                playback.track.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                displayArtist(playback.track),
                                color = Color.White.copy(alpha = .75f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            Modifier.heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = .16f))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Default.FullscreenExit, null, Modifier.size(18.dp), Color.White)
                                Text(
                                    stringResource(R.string.video_exit_fullscreen),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Center transport
                    Row(
                        Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { model.seekBySeconds(-10) }, modifier = Modifier.size(52.dp)) {
                            Icon(Icons.Default.Replay10, stringResource(R.string.skip_back_10), Modifier.size(32.dp), Color.White)
                        }
                        Box(
                            Modifier.size(64.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    model.toggle()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (playback.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                stringResource(if (playback.playing) R.string.pause else R.string.play),
                                Modifier.size(34.dp),
                                colors.onAccent
                            )
                        }
                        val forwardDelta = if (playback.track.isPodcast) 30 else 10
                        IconButton(onClick = { model.seekBySeconds(forwardDelta) }, modifier = Modifier.size(52.dp)) {
                            Icon(
                                if (playback.track.isPodcast) Icons.Default.Forward30 else Icons.Default.Forward10,
                                stringResource(if (playback.track.isPodcast) R.string.skip_forward_30 else R.string.skip_forward_10),
                                Modifier.size(32.dp),
                                Color.White
                            )
                        }
                    }

                    // Bottom progress bar
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                        ExpressiveProgress(model, playback, cinemaTones)
                    }
                }
            }
        }
    }
}
