@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.resonance.music

import android.animation.ValueAnimator
import android.content.res.Resources
import android.os.Trace
import androidx.annotation.DrawableRes
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.BitmapPainter
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sin

internal object MotionSystem {
    const val feedback = 130
    const val state = 260
    const val immersive = 420
    const val color = 380
    fun <T> spatial(): SpringSpec<T> = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)

    @Composable
    fun decorative(active: Boolean): Boolean {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val state by lifecycle.currentStateFlow.collectAsState()
        return active && state == Lifecycle.State.RESUMED && ValueAnimator.areAnimatorsEnabled()
    }
}

internal data class Tones(val surface: Color, val container: Color, val ink: Color, val accent: Color, val onAccent: Color) {
    val selected get() = lerp(container, accent, .17f)
    val elevated get() = lerp(container, ink, .055f)
    val highlight get() = lerp(container, accent, .075f)
    val scrim get() = surface.copy(alpha = .92f)
    val depth get() = Brush.verticalGradient(0f to container, .46f to highlight, 1f to surface)
}

internal val Neutral = Tones(Color(0xFF111318), Color(0xFF252932), Color(0xFFE2E2E9), Color(0xFFA8C7FA), Color(0xFF083063))
internal val NeutralSelection = Color(0xFF343E4F)
internal val NeutralMuted = Color(0xFFBDC3CE)

internal object DetailTokens {
    val editorialLabelGap = 12.dp
}

/** Returns the gap between the hero cover and the editorial label; titles without a label keep the approved rhythm. */
internal fun heroLabelGap(hasLabel: Boolean): Dp = if (hasLabel) DetailTokens.editorialLabelGap else 0.dp

/** Returns the gap above the hero title: the album title clears its cover; the playlist label already holds that gap. */
internal fun heroTitleGap(hasLabel: Boolean): Dp = if (hasLabel) 0.dp else DetailTokens.editorialLabelGap

/** Returns the row tones for an active track: a quiet fill over the surface tinted by the track palette, keeping 4.5:1 for its accent. */
internal fun activeTrackTones(base: Tones, music: Tones): Tones {
    val quiet = base.copy(container = base.surface)
    val tinted = quiet.copy(accent = music.accent)
    return if (contrast(tinted.accent, tinted.selected) >= 4.5f) tinted else quiet
}
internal object FloatingTokens {
    val miniRadius = 22.dp
    val miniArtworkRadius = 12.dp
    val miniArtworkSize = 48.dp
    val miniInset = 10.dp
    val orbitalTarget = 48.dp
    val orbitalFace = 40.dp
    val graphite = Color(0xFF25272B)
    val graphiteSelected = Color(0xFF3E4147)
    val graphiteInk = Color(0xFFE3E5E9)
    val missingArtwork = Tones(Color(0xFF121416), graphite, graphiteInk, graphiteInk, Color(0xFF25272B))
    val navigationHeight = 48.dp
    val navigationMaxWidth = 288.dp
    val navigationPadding = 4.dp
    val navigationTabPadding = 4.dp

    /** Returns the capsule width: labels wrap inside their slot instead of widening the capsule. */
    fun navigationWidth(available: Dp) = available.coerceAtMost(navigationMaxWidth)

    /** Returns the lines each label needs in its tab slot; [labels] are single-line widths at the current font scale. */
    fun navigationLabelLines(width: Dp, labels: List<Dp>): List<Int> {
        val slot = (width - navigationPadding * 2) / labels.size - navigationTabPadding * 2
        return labels.map { kotlin.math.ceil(it / slot).toInt() }
    }
    val surface = Color(0xFF252628)
    val outline = Color(0xFF363739)

    fun navigationSurface(context: Tones) =
        if (readableOn(context.surface) == Color.White) graphite else Color(0xFFF3F0EB)

    fun navigationSurface(context: Tones, music: Tones?, presence: Float): Color {
        val base = navigationSurface(context)
        val accent = music?.accent ?: return base
        val spread = maxOf(accent.red, accent.green, accent.blue) - minOf(accent.red, accent.green, accent.blue)
        val target = lerp(music.container, accent, if (base.luminance() < .2f) .42f else .22f)
        val amount = (.10f - spread * .04f - kotlin.math.abs(base.luminance() - target.luminance()) * .055f)
            .coerceIn(.04f, .10f)
        return lerp(base, target, amount * presence)
    }

    class NavigationColors(val surface: Color, val ink: Color, val selection: Color, val selectedInk: Color)

    /** Returns the capsule colors; the active label falls back toward [NavigationColors.ink] until it keeps 4.5:1 on its pill. */
    fun navigationColors(context: Tones, music: Tones?, presence: Float): NavigationColors {
        val surface = navigationSurface(context, music, presence)
        val dark = surface.luminance() < .25f
        val ink = if (dark) graphiteInk else readableOn(surface)
        val rawAccent = music?.accent ?: ink
        val contextualAccent = if (contrast(rawAccent, surface) >= 4.5f) rawAccent
            else lerp(music?.container ?: surface, ink, .70f)
        val musicalAccent = lerp(ink, contextualAccent, presence)
        val idleSelection = if (dark) graphiteSelected else lerp(surface, ink, .14f)
        val selection = lerp(idleSelection, lerp(surface, musicalAccent, .15f), presence)
        val selectedInk = listOf(musicalAccent, lerp(musicalAccent, ink, .46f))
            .firstOrNull { contrast(it, selection) >= 4.5f } ?: ink
        return NavigationColors(surface, ink, selection, selectedInk)
    }

    fun orbitalSurface(music: Tones) = lerp(music.surface, music.container, .32f)
    fun sideControl(music: Tones) = lerp(music.surface, Color.Black, .40f)
    fun primaryControl(music: Tones) = music.accent

    fun navigationSelection(context: Tones): Color {
        val tint = if (context == Neutral) context.ink else context.accent
        return lerp(navigationSurface(context), tint, .27f)
    }

    fun miniTop(music: Tones) = lerp(music.container, music.accent, .13f)

    fun queue(music: Tones): Tones {
        val accent = if (contrast(music.accent, surface) >= 4.5f) music.accent
            else lerp(music.container, Color.White, .48f)
        return Tones(Neutral.surface, surface, Neutral.ink, accent, readableOn(accent))
    }
}

private val NeutralOutline = Color(0xFF838B99)
private val paletteCache = ConcurrentHashMap<Int, Tones>()
private val remotePaletteCache = LinkedHashMap<String, Tones>()
private val artworkCache = ConcurrentHashMap<Int, ImageBitmap>()

internal fun contrast(a: Color, b: Color): Float {
    val first = a.luminance()
    val second = b.luminance()
    return (maxOf(first, second) + .05f) / (minOf(first, second) + .05f)
}

internal fun contextual(seed: Color, light: Boolean): Tones {
    val channelMin = minOf(seed.red, seed.green, seed.blue)
    val channelMax = maxOf(seed.red, seed.green, seed.blue)
    val range = (channelMax - channelMin).coerceAtLeast(.01f)
    val chroma = if (range < .06f) seed else Color(
        (seed.red - channelMin) / range,
        (seed.green - channelMin) / range,
        (seed.blue - channelMin) / range
    )
    val tinted = lerp(seed, chroma, .24f)
    val anchor = if (light) Color(0xFFEABA59) else Color(0xFF080C10)
    val start = if (light) .64f else .65f
    val highlight = lerp(tinted, Color.White, .48f)
    // V9-04-F01 tonal protection: pull the surface toward its anchor until the mini player labels keep 4.5:1.
    val candidates = (0..9).map { step ->
        val surface = lerp(tinted, anchor, start + (1f - start) * step / 9f)
        val ink = if (contrast(surface, Color(0xFF14100A)) >= 4.5f) Color(0xFF14100A) else Color.White
        val container = lerp(surface, ink, .10f)
        val accent = if (light) Color(0xFF291A04)
            else if (contrast(highlight, container) >= 4.5f) highlight else Color.White
        Tones(surface, container, ink, accent, readableOn(accent))
    }
    return candidates.firstOrNull { miniLabelsLegible(it) } ?: candidates.last()
}

/**
 * Translucency of the floating surfaces in the Hybrid and Tonal continuity modes (Adaptive Hybrid Option F).
 * High enough that content text behind them stays below a 1.08:1 ghost contrast (V16-02), with the mini player
 * still more opaque than the navigation.
 */
internal const val MiniTranslucency = .99f
internal const val NavigationTranslucency = .985f

/** Contrast between content text of any color seen through a surface at [opacity]: lower means less legible. */
internal fun ghostContrast(surface: Color, opacity: Float): Float =
    contrast(surface.copy(alpha = opacity).over(Color.White), surface.copy(alpha = opacity).over(Color.Black))

/** Returns the palette as [tones] renders it: the ink is recomputed against the container. */
internal fun rendered(palette: Tones) =
    Tones(palette.surface, palette.container, readableOn(palette.container), palette.accent, readableOn(palette.accent))

/** True when both mini player labels keep 4.5:1 on both gradient stops over the lightest and darkest content. */
internal fun miniLabelsLegible(palette: Tones, opacity: Float = MiniTranslucency): Boolean {
    val colors = rendered(palette)
    val labels = listOf(colors.ink, lerp(colors.ink, colors.container, .12f))
    return listOf(FloatingTokens.miniTop(colors), miniPlayerBase(colors)).all { stop ->
        labels.all { label ->
            listOf(Color.White, Color.Black).all { translucentContrast(label, stop, opacity, it) >= 4.5f }
        }
    }
}

// UI-layer mapping from the domain's neutral artwork key to the bundled drawable.
@DrawableRes
internal fun artDrawable(key: ArtKey): Int = when (key) {
    ArtKey.Jade -> R.drawable.jade
    ArtKey.Mustard -> R.drawable.mustard
    ArtKey.Amber -> R.drawable.amber
    ArtKey.Neon -> R.drawable.neon
    ArtKey.Night -> R.drawable.destaque_noite
    ArtKey.Focus -> R.drawable.destaque_foco
}

private fun loadTones(resources: Resources, record: Record): Tones =
    paletteCache.computeIfAbsent(artDrawable(record.art)) { drawable ->
        Trace.beginSection("Resonance.palette")
        try {
            val bitmap = BitmapFactory.decodeResource(resources, drawable, BitmapFactory.Options().apply { inSampleSize = 16 })
            if (bitmap == null) Neutral else sampleTones(bitmap, record.art == ArtKey.Mustard).also { bitmap.recycle() }
        } finally {
            Trace.endSection()
        }
    }

private fun sampleTones(bitmap: Bitmap, light: Boolean): Tones {
    var red = 0f
    var green = 0f
    var blue = 0f
    var total = 0f
    for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
        val pixel = Color(bitmap.getPixel(x, y))
        val spread = maxOf(pixel.red, pixel.green, pixel.blue) - minOf(pixel.red, pixel.green, pixel.blue)
        val weight = (spread * spread + .02f) * pixel.alpha
        red += pixel.red * weight
        green += pixel.green * weight
        blue += pixel.blue * weight
        total += weight
    }
    return if (total == 0f) Neutral else contextual(Color(red / total, green / total, blue / total), light)
}

@Composable
internal fun WarmCatalogArtwork(records: List<Record>) {
    val resources = LocalResources.current
    LaunchedEffect(resources, records) {
        withContext(Dispatchers.Default) {
            for (record in records) {
                loadTones(resources, record)
                val drawable = artDrawable(record.art)
                if (artworkCache[drawable] == null) {
                    Trace.beginSection("Resonance.coverDecode")
                    try {
                        BitmapFactory.decodeResource(resources, drawable)?.asImageBitmap()?.let {
                            artworkCache.putIfAbsent(drawable, it)
                        }
                    } finally {
                        Trace.endSection()
                    }
                }
            }
        }
    }
}

private val googleArtworkSize = Regex("""^w(\d+)-h(\d+)(?=-|$)|^s(\d+)(?=-|$)""")
private val videoArtwork = Regex("""^/(vi|vi_webp)/([A-Za-z0-9_-]{11})/(?:default|mqdefault|hqdefault|sddefault)\.(jpg|webp)$""")

private fun preferredArtworkUrl(url: String, pixels: Int): String {
    val uri = runCatching { URI(url) }.getOrNull() ?: return url
    if (uri.scheme != "https" || uri.rawQuery != null || uri.rawFragment != null) return url
    if (uri.host == "i.ytimg.com" && pixels > 640) {
        val match = videoArtwork.matchEntire(uri.rawPath) ?: return url
        return "https://i.ytimg.com/${match.groupValues[1]}/${match.groupValues[2]}/maxresdefault.${match.groupValues[3]}"
    }
    val host = uri.host ?: return url
    if (!host.endsWith(".googleusercontent.com") && host != "yt3.ggpht.com") return url
    val separator = url.lastIndexOf('=')
    if (separator <= url.lastIndexOf('/')) return url
    val transform = url.substring(separator + 1)
    val size = googleArtworkSize.find(transform) ?: return url
    val width = size.groupValues[1].toIntOrNull() ?: size.groupValues[3].toIntOrNull() ?: return url
    if (width <= 0 || width >= pixels) return url
    val height = size.groupValues[2].toIntOrNull()
    val replacement = if (height == null) "s$pixels" else
        "w$pixels-h${(height.toDouble() / width * pixels).toInt().coerceIn(1, 1440)}"
    return url.substring(0, separator + 1) + replacement + transform.substring(size.value.length)
}

@Composable
internal fun CatalogArtwork(drawable: Int, modifier: Modifier = Modifier, url: String? = null) {
    val bitmap = artworkCache[drawable]
    if (url != null) {
        BoxWithConstraints(modifier) {
            val pixels = with(LocalDensity.current) { maxWidth.toPx() }
            val requestedSize = when {
                pixels <= 160 -> 160
                pixels <= 320 -> 320
                pixels <= 640 -> 640
                pixels <= 960 -> 960
                else -> 1080
            }
            val preferred = remember(url, requestedSize) { preferredArtworkUrl(url, requestedSize) }
            var preferredFailed by remember(url, preferred) { mutableStateOf(false) }
            val placeholder = ColorPainter(FloatingTokens.missingArtwork.container)
            AsyncImage(if (preferredFailed) url else preferred, null, Modifier.matchParentSize(),
                placeholder = placeholder, error = placeholder, contentScale = ContentScale.Crop,
                onError = { if (preferred != url) preferredFailed = true })
        }
    } else if (bitmap == null) {
        Image(painterResource(drawable), null, modifier, contentScale = ContentScale.Crop)
    } else {
        Image(bitmap, null, modifier, contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun tones(record: Record?, fallback: Tones = Neutral): Tones {
    val resources = LocalResources.current
    val context = LocalContext.current
    val url = record?.artworkUrl
    val cached = if (url == null) record?.let { paletteCache[artDrawable(it.art)] }
        else synchronized(remotePaletteCache) { remotePaletteCache[url] }
    val raw by key(record, fallback) {
        produceState(cached ?: fallback, record, fallback) {
            value = when {
                cached != null -> cached
                url != null -> {
                    val request = ImageRequest.Builder(context).data(url).size(48).allowHardware(false).build()
                    val result = context.imageLoader.execute(request) as? SuccessResult
                    if (result == null) fallback else withContext(Dispatchers.Default) {
                        sampleTones(result.image.toBitmap(), light = false).also {
                            synchronized(remotePaletteCache) {
                                if (remotePaletteCache.size >= 64) remotePaletteCache.remove(remotePaletteCache.keys.first())
                                remotePaletteCache[url] = it
                            }
                        }
                    }
                }
                record != null -> withContext(Dispatchers.Default) { loadTones(resources, record) }
                else -> fallback
            }
        }
    }
    if (PlaybackProbe.arm == PlaybackProbe.Arm.Color) return raw
    val surface by animateColorAsState(raw.surface, tween(MotionSystem.color), label = "surface")
    val container by animateColorAsState(raw.container, tween(MotionSystem.color), label = "container")
    val accent by animateColorAsState(raw.accent, tween(MotionSystem.color), label = "accent")
    return Tones(surface, container, readableOn(container), accent, readableOn(accent))
}

internal fun readableOn(background: Color): Color =
    if (contrast(Color(0xFF101010), background) >= 4.5f) Color(0xFF101010) else Color.White

@Composable
internal fun ResonanceTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        motionScheme = MotionScheme.expressive(),
        colorScheme = darkColorScheme(
            surface = Neutral.surface, background = Neutral.surface, onSurface = Neutral.ink,
            onBackground = Neutral.ink, primary = Neutral.accent, onPrimary = Neutral.onAccent,
            primaryContainer = NeutralSelection, onPrimaryContainer = Neutral.ink,
            secondary = NeutralMuted, onSecondary = Neutral.surface,
            secondaryContainer = NeutralSelection, onSecondaryContainer = Neutral.ink,
            tertiary = Neutral.accent, onTertiary = Neutral.onAccent,
            tertiaryContainer = NeutralSelection, onTertiaryContainer = Neutral.ink,
            surfaceVariant = Neutral.container, onSurfaceVariant = NeutralMuted,
            surfaceContainerLow = Color(0xFF1A1E26), surfaceContainer = Neutral.container,
            surfaceContainerHigh = Color(0xFF2B303B), surfaceContainerHighest = NeutralSelection,
            outline = NeutralOutline, outlineVariant = NeutralSelection
        ),
        typography = ResonanceTypography, content = content
    )
}

internal data class ArtworkTransition(val shared: SharedTransitionScope, val visibility: AnimatedVisibilityScope)
internal val LocalArtworkTransition = compositionLocalOf<ArtworkTransition?> { null }

@Composable
internal fun Cover(record: Record, modifier: Modifier = Modifier, radius: Int = 14, sharedKey: String? = null) {
    val transition = LocalArtworkTransition.current
    val artwork = if (transition != null && sharedKey != null) with(transition.shared) {
        Modifier.sharedElement(
            sharedContentState = rememberSharedContentState(sharedKey),
            animatedVisibilityScope = transition.visibility,
            boundsTransform = { _, _ -> MotionSystem.spatial() }
        ).then(modifier)
    } else modifier
    CatalogArtwork(artDrawable(record.art), artwork.clip(RoundedCornerShape(radius.dp)), record.artworkUrl)
}

@Composable
internal fun Glyph(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(icon, label, tint = tint)
    }
}

@Composable
internal fun TonalPlayButton(
    colors: Tones, onClick: () -> Unit, label: String, modifier: Modifier = Modifier,
    playing: Boolean = false, shape: androidx.compose.ui.graphics.Shape = CircleShape
) {
    val fill = lerp(colors.container, colors.accent, .78f)
    IconButton(onClick, modifier.size(48.dp)) {
        Box(Modifier.size(38.dp).background(fill, shape), contentAlignment = Alignment.Center) {
            Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, label,
                Modifier.size(22.dp), readableOn(fill))
        }
    }
}

@Composable
internal fun ContentTopBar(
    title: String, colors: Tones, back: () -> Unit, titleOpacity: Float = 1f,
    titleStyle: androidx.compose.ui.text.TextStyle? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(44.dp).background(colors.container, CircleShape))
            Glyph(Icons.AutoMirrored.Filled.ArrowBack, androidx.compose.ui.res.stringResource(R.string.back), colors.ink, back)
        }
        if (titleOpacity > 0f) {
            Text(title, Modifier.weight(1f).padding(start = 8.dp).graphicsLayer { alpha = titleOpacity },
                color = colors.ink, style = titleStyle ?: MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else Spacer(Modifier.weight(1f))
        actions()
    }
}

@Composable
internal fun MusicActionGroup(
    colors: Tones, saved: Boolean, play: () -> Unit, save: () -> Unit, shuffle: () -> Unit,
    more: @Composable (secondaryInMenu: Boolean) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val compact = maxWidth < (164 * fontScale + 144).dp
        val primaryWidth = (maxWidth * .54f).coerceAtMost(maxWidth - 152.dp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .background(colors.container, RoundedCornerShape(28.dp)).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = play,
                modifier = (if (compact) Modifier.weight(1f) else Modifier.width(primaryWidth)).heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Icon(Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(4.dp))
                Text(androidx.compose.ui.res.stringResource(R.string.play))
            }
            if (!compact) {
                Spacer(Modifier.weight(1f))
                Glyph(Icons.Default.Shuffle, androidx.compose.ui.res.stringResource(R.string.play_shuffled), colors.ink, shuffle)
                Glyph(if (saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    androidx.compose.ui.res.stringResource(if (saved) R.string.remove_from_library else R.string.save_to_library),
                    colors.ink, save)
            }
            more(compact)
        }
    }
}

internal fun formatTime(seconds: Int) =
    "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

@Composable
internal fun Equalizer(playing: Boolean, color: Color) {
    val phase = if (MotionSystem.decorative(playing)) {
        rememberInfiniteTransition(label = "equalizador").animateFloat(
            0f, 6.2831855f, infiniteRepeatable(tween(750, easing = LinearEasing)), label = "barras"
        )
    } else rememberUpdatedState(0f)
    Canvas(Modifier.size(28.dp)) {
        for (bar in 0..2) {
            val x = size.width * (.25f + bar * .25f)
            val height = size.height * (.48f + .16f * sin(phase.value + bar * 2f))
            drawLine(color, Offset(x, size.height * .76f), Offset(x, size.height * .76f - height), 3.dp.toPx())
        }
    }
}

@Preview(widthDp = 360, showBackground = true, backgroundColor = 0xFF111318)
@Preview(widthDp = 412, fontScale = 1.5f, showBackground = true, backgroundColor = 0xFF111318)
@Composable
private fun ActionGroupPreview() {
    ResonanceTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Neutral, contextual(Color(0xFF32E3A0), false), contextual(Color(0xFFF5BA31), true),
                contextual(Color(0xFFFFB77C), false), contextual(Color(0xFF9060C6), false)
            ).forEach { colors ->
                MusicActionGroup(colors, false, {}, {}, {}) {
                    Glyph(Icons.Default.MoreVert, androidx.compose.ui.res.stringResource(R.string.more_options), colors.ink) {}
                }
            }
        }
    }
}
