package com.resonance.music

import android.animation.ValueAnimator
import android.content.Intent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.compose.ui.semantics.hideFromAccessibility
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
    val continuity = LocalSurfaceContinuity.current
    val glass = continuity.floatingGlass && miniLabelsLegible(colors, continuity.miniOpacity)
    val opacity = (1f - progress * 4f).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(FloatingTokens.miniRadius)
    Column(
        Modifier.fillMaxWidth().onGloballyPositioned { panelBounds(it.resonanceBounds()) }
            .then(modifier).clip(shape).graphicsLayer { alpha = opacity }
            .tonalTranslucency(FloatingTokens.miniTop(colors), miniPlayerBase(colors),
                if (glass) continuity.miniOpacity else if (continuity.enabled) MiniTranslucency else 1f, tonalVeil = !glass)
            .border(1.dp, colors.ink.copy(alpha = .075f), shape)
            .then(if (progress >= .25f) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier)
    ) {
        Row(Modifier.fillMaxWidth().padding(start = FloatingTokens.miniInset, end = FloatingTokens.miniInset,
            top = FloatingTokens.miniInset), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = 48.dp)
                .clickable(onClickLabel = stringResource(R.string.open_player), onClick = expand),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(FloatingTokens.miniArtworkSize)
                    .onGloballyPositioned { coverBounds(it.resonanceBounds()) }.testTag("orbital-artwork")) {
                    if (!sharedArtwork) PlaybackArtwork(track.artwork, Modifier.fillMaxSize(),
                        FloatingTokens.miniArtworkRadius, colors, track.record.artworkUrl)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp)
                    .onGloballyPositioned { titleBounds(it.resonanceBounds()) }) {
                    Text(track.title, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            playback.phase == PlaybackPhase.Failed -> stringResource(R.string.state_unavailable)
                            model.realPlayback -> displayArtist(track)
                            else -> stringResource(R.string.simulation_suffix, displayArtist(track))
                        }, color = lerp(colors.ink, colors.container, .12f),
                        style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(Modifier.clip(CircleShape).background(FloatingTokens.orbitalSurface(colors))
                .border(1.dp, colors.ink.copy(alpha = .055f), CircleShape).testTag("orbital-capsule"),
                verticalAlignment = Alignment.CenterVertically) {
                val toggleLabel = stringResource(if (playback.playing) R.string.pause else R.string.play)
                IconButton(onClick = model::toggle, modifier = Modifier.size(FloatingTokens.orbitalTarget)
                    .semantics { contentDescription = toggleLabel }) {
                    PlaybackFace(playback.playing, colors, CircleShape, 22.dp,
                        Modifier.size(FloatingTokens.orbitalFace).testTag("orbital-face")
                            .onGloballyPositioned { it.resonanceBounds().let { r -> orbitalFaceBounds = r; primaryBounds(r) } }
                            .graphicsLayer { alpha = if (sharedPrimary) 0f else 1f })
                }
                TrackAction(Icons.Default.SkipNext, stringResource(R.string.next_track), colors.ink, model::next)
            }
        }
        ExpressiveProgress(model, playback, colors, compact = true, motionVisible = progress == 0f)
    }
}

@Composable
internal fun Player(
    model: MusicModel, playback: Playback, saved: Set<String>,
    back: () -> Unit, open: (String) -> Unit, colors: Tones,
    modifier: Modifier, panelClip: Modifier, progress: Float, sharedArtwork: Boolean, drawBehindTop: Boolean,
    coverBounds: (Rect) -> Unit, titleBounds: (Rect) -> Unit,
    compactTitle: Rect?, expandedTitle: Rect?, movingCover: Rect?,
    primaryBounds: (Rect) -> Unit, sharedPrimary: Boolean
) {
    val track = playback.track
    var menu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val chrome = FastOutSlowInEasing.transform(((progress - .35f) / .65f).coerceIn(0f, 1f))
    val chromeLayer = Modifier.graphicsLayer { alpha = chrome }
    Column(Modifier.fillMaxSize().then(panelClip).then(
        if (drawBehindTop) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)) else Modifier
    ).then(
        if (progress < .90f) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier
    )) {
        Row(Modifier.fillMaxWidth().height(58.dp).then(modifier).then(chromeLayer).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.background(colors.elevated, CircleShape)) {
                Glyph(Icons.Default.KeyboardArrowDown, stringResource(R.string.collapse_player), colors.ink, back)
            }
            Row(Modifier.clip(CircleShape).background(colors.container), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = { open("queue") },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.highlight, contentColor = colors.ink)
                ) {
                    Icon(Icons.AutoMirrored.Filled.QueueMusic, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.up_next), Modifier.padding(start = 6.dp), maxLines = 1)
                }
                IconButton(onClick = {}, enabled = false, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Cast, stringResource(R.string.cast_unavailable), tint = colors.ink.copy(alpha = .5f))
                }
            }
            Box(Modifier.background(colors.elevated, CircleShape)) {
                Glyph(Icons.Default.MoreVert, stringResource(R.string.more_options), colors.ink) { menu = true }
                DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = colors.elevated) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.open_album), color = colors.ink) }, onClick = {
                        menu = false
                        if (track.id.startsWith(YTM_PREFIX)) open("track-detail/album/${track.id}")
                        else open("record/${track.record.id}")
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.view_artist), color = colors.ink) }, onClick = {
                        menu = false
                        if (track.id.startsWith(YTM_PREFIX)) open("track-detail/artist/${track.id}")
                        else open("artist/${track.record.id}")
                    })
                }
            }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val viewport = maxHeight
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = viewport)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.weight(.45f))
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val artworkSize = minOf(maxWidth * .96f, 382.dp, (viewport - 250.dp).coerceAtLeast(128.dp))
                    Box(Modifier.size(artworkSize)
                        .then(chromeLayer)
                        .clip(RoundedCornerShape(31.dp))
                        .background(Brush.verticalGradient(listOf(lerp(colors.surface, colors.container, .28f), colors.highlight)))
                        .padding(artworkSize * .105f)
                        .then(modifier)
                        .onGloballyPositioned { coverBounds(it.resonanceBounds()) }
                    ) {
                        if (!sharedArtwork) PlaybackArtwork(track.artwork, Modifier.fillMaxSize(), 21.dp, colors, track.record.artworkUrl)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)
                        .onGloballyPositioned { titleBounds(it.resonanceBounds()) }
                        .graphicsLayer {
                            val to = expandedTitle
                            val from = compactTitle
                            if (from != null && to != null) {
                                val origin = titleOrigin(progress, interpolateBounds(from, to, progress), movingCover, 8.dp.toPx())
                                translationX = origin.x - to.left
                                translationY = origin.y - to.top
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = .62f + progress * .38f
                                scaleY = scaleX
                            }
                            alpha = FastOutSlowInEasing.transform(((progress - .03f) * 3.4f).coerceIn(0f, 1f))
                        }
                    ) {
                        Text(track.title, color = colors.ink, style = MaterialTheme.typography.headlineMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${displayArtist(track)} · ${track.record.name}", color = colors.ink.copy(alpha = .81f),
                            style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = if (model.realPlayback) Modifier.heightIn(min = 48.dp)
                                .wrapContentHeight(Alignment.CenterVertically)
                            else Modifier.clickable { open("artist/${track.record.id}") }
                                .heightIn(min = 48.dp).wrapContentHeight(Alignment.CenterVertically))
                    }
                    if (!model.realPlayback) FilledTonalIconToggleButton(
                        checked = libraryKey(LibraryKind.Track, track.id) in saved,
                        onCheckedChange = { model.save(libraryKey(LibraryKind.Track, track.id), track) },
                        modifier = Modifier.size(48.dp).then(chromeLayer),
                        colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                            containerColor = colors.container, contentColor = colors.ink,
                            checkedContainerColor = colors.selected, checkedContentColor = colors.accent
                        )
                    ) {
                        val favorite = libraryKey(LibraryKind.Track, track.id) in saved
                        Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite))
                    }
                }
                if (!model.realPlayback || playback.phase == PlaybackPhase.Failed) Text(
                    if (playback.phase == PlaybackPhase.Failed) stringResource(R.string.state_unavailable)
                    else stringResource(R.string.simulation),
                    Modifier.align(Alignment.Start).graphicsLayer {
                        alpha = ((progress - .82f) / .18f).coerceIn(0f, 1f)
                    }, color = colors.ink.copy(alpha = .79f), style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.heightIn(min = 5.dp).weight(.28f))
                Row(Modifier.fillMaxWidth().then(chromeLayer).clip(RoundedCornerShape(18.dp)).background(colors.container)) {
                    if (model.realPlayback) {
                        val favoriteId = libraryKey(LibraryKind.Track, track.id)
                        val favorite = favoriteId in saved
                        PlaybackAction(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite),
                            if (favorite) colors.accent else colors.ink, isSelected = favorite) { model.save(favoriteId, track) }
                    }
                    PlaybackAction(Icons.Default.Lyrics, stringResource(R.string.lyrics), colors.ink) { open("lyrics") }
                    PlaybackAction(Icons.Default.Shuffle, stringResource(R.string.order), if (playback.shuffled) colors.accent else colors.ink,
                        stringResource(if (playback.shuffled) R.string.order_shuffled else R.string.order_original),
                        playback.shuffled, model::shuffle)
                    PlaybackAction(if (playback.repeat == RepeatMode.One) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        stringResource(R.string.repeat), if (playback.repeat == RepeatMode.Off) colors.ink else colors.accent,
                        stringResource(when (playback.repeat) {
                            RepeatMode.Off -> R.string.repeat_off
                            RepeatMode.All -> R.string.repeat_queue
                            RepeatMode.One -> R.string.repeat_one
                        }), playback.repeat != RepeatMode.Off, model::repeat)
                    val shareArtist = displayArtist(track)
                    PlaybackAction(Icons.Default.Share, stringResource(R.string.share), colors.ink) {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "${track.title} · $shareArtist")
                        context.startActivity(Intent.createChooser(send, null))
                    }
                }
                Column(Modifier.fillMaxWidth().then(chromeLayer)) {
                    ExpressiveProgress(model, playback, colors, motionVisible = progress > .28f)
                    PlayerControls(model, playback.playing, colors, primaryBounds, sharedPrimary, progress)
                }
            }
        }
    }
}

@Composable
private fun RowScope.PlaybackAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color,
    selection: String? = null, isSelected: Boolean = false, onClick: () -> Unit
) {
    val fill by animateColorAsState(if (isSelected) tint.copy(alpha = .14f) else Color.Transparent,
        tween(MotionSystem.state), label = "ação do player")
    Column(
        Modifier.weight(1f).padding(3.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
            .background(fill).clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                if (selection != null) stateDescription = selection
            }.padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint)
        Text(label, Modifier.clearAndSetSemantics {}, color = tint, style = MaterialTheme.typography.labelLarge,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
internal fun PlaybackArtwork(art: ArtKey?, modifier: Modifier, radius: Dp, colors: Tones, url: String? = null) {
    val clipped = modifier.clip(RoundedCornerShape(radius))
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
    primaryBounds: ((Rect) -> Unit)? = null, sharedPrimary: Boolean = false, progress: Float = 1f
) {
    val corner by animateDpAsState(if (playing) 19.dp else 34.dp, MotionSystem.spatial(), label = "Sculpted")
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
        val toggleLabel = stringResource(if (playing) R.string.pause else R.string.play)
        val capsule = if (model.realPlayback) Modifier.background(colors.container, CircleShape) else Modifier
        Row(capsule, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gap)) {
            SidePlaybackButton(width, side, true, colors, model::previous)
            Box(Modifier.width(width).height(height).clip(RoundedCornerShape(corner))
                .clickable(role = Role.Button, onClick = model::toggle)
                .semantics { contentDescription = toggleLabel },
                contentAlignment = Alignment.Center) {
                PlaybackFace(playing, colors, RoundedCornerShape(corner), 31.dp,
                    Modifier.fillMaxSize().onGloballyPositioned {
                        it.resonanceBounds().let { r -> primaryTo = r; primaryBounds?.invoke(r) }
                    }.graphicsLayer { alpha = if (sharedPrimary) 0f else 1f })
            }
            SidePlaybackButton(width, side, false, colors, model::next,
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
                })
        }
    }
}

@Composable
private fun SidePlaybackButton(width: Dp, height: Dp, previous: Boolean, colors: Tones, onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = if (previous) RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 15.dp, bottomEnd = 15.dp)
        else RoundedCornerShape(topStart = 15.dp, bottomStart = 15.dp, topEnd = 28.dp, bottomEnd = 28.dp)
    val fill = FloatingTokens.sideControl(colors)
    Box(modifier.width(width).height(height).clip(shape).background(fill)
        .clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(if (previous) Icons.Default.SkipPrevious else Icons.Default.SkipNext,
            stringResource(if (previous) R.string.previous_track else R.string.next_track), Modifier.size(23.dp), tint = readableOn(fill))
    }
}

@Composable
internal fun ExpressiveProgress(
    model: MusicModel, playback: Playback, colors: Tones, compact: Boolean = false, motionVisible: Boolean = true,
    queue: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val fraction = model.progress.collectAsStateWithLifecycle()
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
    val amplitude by animateFloatAsState(if (wave) 1f else if (queue) .70f else 0f, tween(MotionSystem.state), label = "amplitude")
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
    val progressLabel = stringResource(R.string.track_progress)
    LaunchedEffect(slider, fraction) {
        snapshotFlow { fraction.value }.collect { slider.value = it }
    }
    val phase = if (wave && probeArm != PlaybackProbe.Arm.Wave || hiddenProbeWave) rememberInfiniteTransition(label = "onda").animateFloat(
        0f, 6.2831855f, infiniteRepeatable(tween(1050, easing = LinearEasing)), label = "fase"
    ) else null
    Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 10.dp else 0.dp,
        vertical = if (compact) 0.dp else 6.dp)) {
        Slider(
            state = slider,
            onValueChange = { slider.value = it; model.seek(it) },
            onValueChangeFinished = { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) },
            // 48dp touch target in both sizes. The M3 Slider sizes itself to max(track, thumb) and ignores the
            // outer height, so the track canvas is 48dp tall; the drawing stays on its vertical center.
            modifier = Modifier.fillMaxWidth().height(48.dp)
                .then(if (compact) Modifier.testTag("mini-progress") else Modifier)
                .semantics { contentDescription = progressLabel },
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
                        val waveHeight = (if (compact) 2.15.dp else 4.9.dp).toPx() * amplitude
                        val waveLength = minOf((if (compact) 28.dp else 36.dp).toPx(), progressX * 1.5f)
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
            PlaybackTimeLabels(fraction, playback.track.seconds, colors.ink)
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
private fun PlaybackTimeLabels(fraction: State<Float>, seconds: Int, tint: Color) {
    val position by remember(seconds, fraction) { derivedStateOf { (seconds * fraction.value).toInt() } }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(if (seconds > 0) formatTime(position) else "—", color = tint, style = MaterialTheme.typography.labelMedium)
        Text(if (seconds > 0) "−${formatTime(seconds - position)}" else "—", color = tint, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun QueueScreen(model: MusicModel, playback: Playback, back: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf("Fila atual") }
    val haptics = LocalHapticFeedback.current
    val history by model.listeningHistory.collectAsStateWithLifecycle()
    val currentColors = tones(playback.track.record)
    // Internal tab keys stay stable; only the visible labels are localized.
    val destinations = listOf("Fila atual", "Histórico", "Recomendações")
    val destinationLabels = listOf(R.string.queue_current, R.string.queue_history, R.string.queue_recommendations)
        .map { stringResource(it) }
    val upcoming = remember(playback.entryIds, playback.index) {
        playback.entryIds.mapIndexed { index, id -> id to index }.drop(playback.index + 1)
    }
    val queueColors = FloatingTokens.queue(currentColors)
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text(stringResource(R.string.clear_queue_title)) },
        text = { Text(stringResource(R.string.clear_queue_message)) },
        confirmButton = { TextButton(onClick = {
            model.clearUpcoming()
            confirmClear = false
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }) { Text(stringResource(R.string.clear_queue)) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } }
    )
    Column(Modifier.fillMaxSize().background(Neutral.surface)) {
        ContentTopBar(stringResource(R.string.queue), Neutral, back, titleStyle = MaterialTheme.typography.headlineSmall) {
            if (upcoming.isNotEmpty()) Glyph(Icons.Default.PlaylistRemove, stringResource(R.string.clear_queue), Neutral.ink) {
                confirmClear = true
            }
        }
        QueueDestinations(destinationLabels, destinationLabels[destinations.indexOf(tab)], queueColors) {
            val next = destinations[destinationLabels.indexOf(it)]
            if (next != tab) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            tab = next
        }
        val queueScroll = rememberLazyListState()
        LazyColumn(Modifier.weight(1f).scrollAwareContinuity(queueScroll, lowerControls = 8.dp),
            state = queueScroll, contentPadding = PaddingValues(bottom = 12.dp)) {
            if (tab == "Fila atual") {
                item {
                    QueueNowPlaying(model, playback, queueColors)
                }
                item {
                    val upcomingSeconds = remember(upcoming, playback.queue) { upcoming.sumOf { playback.queue[it.second].seconds } }
                    val progress by model.progress.collectAsStateWithLifecycle()
                    val secondsLeft by remember(playback.track, upcomingSeconds) {
                        derivedStateOf { upcomingSeconds + (playback.track.seconds * (1f - progress)).toInt().coerceAtLeast(0) }
                    }
                    Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SectionTitle(stringResource(R.string.up_next_count, upcoming.size)) }
                        Text(stringResource(R.string.time_remaining, formatTime(secondsLeft)), color = NeutralMuted, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (upcoming.isEmpty()) item {
                    Text(stringResource(R.string.queue_ends), Modifier.padding(16.dp), color = NeutralMuted)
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
                    Box(Modifier.animateItem(placementSpec = if (raised) null else MotionSystem.spatial())
                        .zIndex(if (raised) 1f else 0f)
                        .offset { IntOffset(0, (if (raised) distance else settle).roundToInt()) }
                        .fillMaxWidth().heightIn(min = 64.dp).onSizeChanged { rowHeight = it.height }
                        .background(if (raised) queueColors.selected else Color.Transparent)) {
                        val canUp = index > playback.index + 1
                        val canDown = index < playback.queue.lastIndex
                        fun move(to: Int): Boolean {
                            model.move(index, to)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            return true
                        }
                        QueueTrackItem(track, Neutral, onClick = { model.playQueued(entryId) }, leading = {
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
                                }, contentAlignment = Alignment.Center
                            ) { Icon(Icons.Default.DragIndicator, null) }
                        }) {
                            TrackAction(Icons.Default.Close, stringResource(R.string.remove_from_queue, track.title), Neutral.ink) { model.remove(index) }
                        }
                    }
                }
            } else {
                val tracks = if (tab == "Histórico") (playback.history + history).distinctBy(Track::id)
                    else if (model.realPlayback) emptyList() else model.catalog.tracks.filter { it !in playback.queue }
                if (tracks.isEmpty()) item { Text(stringResource(R.string.no_tracks_here), Modifier.padding(16.dp)) }
                items(tracks) { track ->
                    QueueTrackItem(track, Neutral, onClick = { model.play(model.catalog.tracksFor(track.record), track) }) {
                        if (track.available) TrackAction(Icons.Default.Add, stringResource(R.string.add_to_queue), Neutral.ink) { model.enqueue(track) }
                    }
                }
            }
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().clip(CircleShape)
                .background(FloatingTokens.surface).border(1.dp, FloatingTokens.outline, CircleShape)
                .padding(4.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            val repeatLabel = stringResource(when (playback.repeat) {
                RepeatMode.Off -> R.string.repeat
                RepeatMode.All -> R.string.repeat_queue_action
                RepeatMode.One -> R.string.repeat_track_action
            })
            QueueToggle(Icons.Default.Shuffle, stringResource(if (playback.shuffled) R.string.shuffle_on else R.string.shuffle_label),
                playback.shuffled, queueColors) {
                model.shuffle()
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
            VerticalDivider(Modifier.height(20.dp), color = FloatingTokens.outline)
            QueueToggle(if (playback.repeat == RepeatMode.One) Icons.Default.RepeatOne else Icons.Default.Repeat,
                repeatLabel, playback.repeat != RepeatMode.Off, queueColors) {
                model.repeat()
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
        }
    }
}

@Composable
private fun QueueDestinations(labels: List<String>, tab: String, colors: Tones, onSelect: (String) -> Unit) {
    BoxWithConstraints(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(CircleShape)
        .background(FloatingTokens.surface).border(1.dp, FloatingTokens.outline, CircleShape)
        .padding(4.dp).selectableGroup()) {
        val width = maxWidth / labels.size
        val selected = labels.indexOf(tab)
        val offset by animateDpAsState(width * selected, MotionSystem.spatial(), label = "destino da fila")
        val radius by animateDpAsState(if (selected == 1) 16.dp else 24.dp, MotionSystem.spatial(), label = "cápsula da fila")
        val fill by animateColorAsState(lerp(colors.container, colors.accent, .30f),
            tween(MotionSystem.color), label = "tom do seletor")
        Box(Modifier.matchParentSize()) {
            Box(Modifier.offset { IntOffset(offset.roundToPx(), 0) }.width(width).fillMaxHeight()
                .background(fill, RoundedCornerShape(radius)))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            labels.forEach { label ->
                Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                    .selectable(label == tab, role = Role.Tab, onClick = { onSelect(label) })
                    .padding(horizontal = 2.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                    Text(label, color = if (label == tab) readableOn(fill) else NeutralMuted,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (label == tab) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 2, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun QueueNowPlaying(model: MusicModel, playback: Playback, colors: Tones) {
    val track = playback.track
    val glow by animateColorAsState(lerp(colors.container, colors.accent, .22f),
        tween(MotionSystem.color), label = "tom da faixa na fila")
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).clip(shape)
        .background(Brush.verticalGradient(0f to glow, .58f to colors.container,
            1f to lerp(colors.container, colors.surface, .25f)))
        .border(1.dp, FloatingTokens.outline, shape).padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(colors.accent, CircleShape))
            Text(stringResource(R.string.now_playing).uppercase(), Modifier.weight(1f).padding(start = 7.dp),
                color = colors.accent, style = MaterialTheme.typography.labelMedium, letterSpacing = 1.sp)
            Text(track.durationLabel, color = NeutralMuted, style = MaterialTheme.typography.labelMedium)
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            TrackArtwork(track, colors, 64.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(track.title, color = colors.ink, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${displayArtist(track)} · ${track.record.name}", color = NeutralMuted,
                    style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            FilledIconButton(onClick = model::toggle, modifier = Modifier.size(48.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = colors.accent, contentColor = colors.onAccent
                )) {
                Icon(if (playback.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    stringResource(if (playback.playing) R.string.pause else R.string.play), Modifier.size(22.dp))
            }
        }
        ExpressiveProgress(model, playback, colors, queue = true)
    }
}

@Composable
private fun RowScope.QueueToggle(icon: ImageVector, label: String, active: Boolean, colors: Tones, onClick: () -> Unit) {
    val fill by animateColorAsState(if (active) lerp(colors.container, colors.accent, .26f) else Color.Transparent,
        tween(MotionSystem.state), label = "estado da fila")
    val radius by animateDpAsState(if (active) 24.dp else 13.dp, MotionSystem.spatial(), label = "ação da fila")
    val tint = if (active) readableOn(fill) else Neutral.ink
    Row(Modifier.weight(1f).heightIn(min = 48.dp).padding(horizontal = 2.dp)
        .clip(RoundedCornerShape(radius)).background(fill)
        .toggleable(active, role = Role.Switch, onValueChange = { onClick() })
        .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(19.dp), tint)
        Text(label, Modifier.padding(start = 7.dp), color = tint, style = MaterialTheme.typography.labelMedium,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
    }
}

@Composable
internal fun LyricsScreen(model: MusicModel, playback: Playback, back: () -> Unit, colors: Tones,
    presentation: LyricsPresentation? = null
) {
    val fraction = model.progress.collectAsStateWithLifecycle()
    val track = playback.track
    val durationMs = (track.seconds.takeIf { it > 0 } ?: 180) * 1000L
    val lyrics = remember(track, presentation, model.realPlayback) {
        val fixture = { originalLyrics.forTrack(track) as Lyrics.Synced }
        when (presentation) {
            LyricsPresentation.Synced -> fixture()
            LyricsPresentation.Plain -> Lyrics.Plain(fixture().lines.map(LyricLine::text))
            LyricsPresentation.Unavailable -> Lyrics.Unavailable
            null -> if (model.realPlayback) Lyrics.Unavailable else fixture()
        }
    }
    val lines = (lyrics as? Lyrics.Synced)?.lines.orEmpty()
    val active by remember(lines, durationMs) {
        derivedStateOf { activeLyricLine(lines, (fraction.value * durationMs).toLong()) }
    }
    var sync by rememberSaveable(playback.track.id) { mutableStateOf(true) }
    val list = rememberLazyListState()
    LaunchedEffect(list) {
        list.interactionSource.interactions.collect { if (it is DragInteraction.Start) sync = false }
    }
    Column(Modifier.fillMaxSize().background(colors.depth)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.background(colors.elevated, CircleShape)) {
                Glyph(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), colors.ink, back)
            }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.clip(CircleShape).background(colors.elevated).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Cover(playback.track.record, Modifier.size(21.dp), 10)
                Text("${playback.track.title} · ${displayArtist(playback.track)}", Modifier.widthIn(max = 226.dp),
                    color = colors.ink, style = MaterialTheme.typography.labelMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(48.dp))
        }
        if (lyrics == Lyrics.Unavailable) {
            ContentNotice(stringResource(R.string.lyrics_unavailable), stringResource(R.string.lyrics_unavailable_hint), modifier = Modifier.weight(1f))
        } else if (lyrics is Lyrics.Plain) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text(stringResource(R.string.lyrics_unsynced), color = colors.accent, style = MaterialTheme.typography.labelLarge) }
                items(lyrics.lines) { Text(it, color = colors.ink, style = MaterialTheme.typography.titleLarge) }
            }
        } else BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val readingSpace = (maxHeight * .27f).coerceIn(24.dp, 152.dp)
            val offset = with(LocalDensity.current) { readingSpace.roundToPx() }
            LaunchedEffect(active, sync, offset) {
                if (sync) {
                    if (ValueAnimator.areAnimatorsEnabled()) list.animateScrollToItem(active, -offset)
                    else list.scrollToItem(active, -offset)
                }
            }
            LazyColumn(
                Modifier.fillMaxSize().scrollAwareContinuity(list, lowerControls = 8.dp), state = list,
                contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = readingSpace, bottom = readingSpace * 1.7f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(lines) { index, line ->
                    val distance = abs(index - active)
                    val current = distance == 0
                    val size = when (distance) { 0 -> 36; 1 -> 23; 2 -> 20; else -> 18 }
                    val lowestContrast = minOf(.48f, distance * .14f)
                    val muted = lerp(colors.ink, colors.container, lowestContrast)
                    val tint by animateColorAsState(
                        if (current) colors.accent
                        else if (contrast(muted, colors.container) >= 4.5f) muted else colors.ink,
                        tween(MotionSystem.state), label = "verso ativo"
                    )
                    Text(line.text, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(onClickLabel = stringResource(R.string.seek_to_verse), role = Role.Button) {
                            model.seek(line.atMs / durationMs.toFloat()); sync = true
                        }
                        .semantics { selected = current }
                        .wrapContentHeight(Alignment.CenterVertically),
                        color = tint,
                        style = (if (current) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineSmall)
                            .copy(fontSize = size.sp, lineHeight = (size * 1.2f).sp))
                }
            }
            if (!LocalSurfaceContinuity.current.enabled) {
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(18.dp).background(
                    Brush.verticalGradient(listOf(colors.container.copy(alpha = .50f), Color.Transparent))
                ))
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(20.dp).background(
                    Brush.verticalGradient(listOf(Color.Transparent, colors.surface.copy(alpha = .65f)))
                ))
            }
        }
        if (!sync && lyrics is Lyrics.Synced) FilledTonalButton(
            onClick = { sync = true }, modifier = Modifier.align(Alignment.CenterHorizontally),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.selected, contentColor = colors.ink)
        ) { Text(stringResource(R.string.resume_sync)) }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(
                listOf(colors.container.copy(alpha = .66f), colors.elevated)
            )).padding(horizontal = 10.dp, vertical = 7.dp)) {
            if (lyrics != Lyrics.Unavailable) Text(stringResource(R.string.lyrics_simulation),Modifier.padding(start = 8.dp),
                color = colors.ink.copy(alpha = .80f), style = MaterialTheme.typography.labelSmall)
            ExpressiveProgress(model, playback, colors)
            PlayerControls(model, playback.playing, colors)
        }
    }
}
