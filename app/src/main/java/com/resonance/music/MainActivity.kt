@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.resonance.music

import android.os.Bundle
import android.os.SystemClock
import android.os.Build
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.core.view.WindowCompat
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.navigation
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

class MainActivity : ComponentActivity() {
    private val fixture by lazy {
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0)
            intent.getStringExtra("resonance.fixture") else null
    }
    private val music by lazy {
        val factory = if (fixture == "adversarial") {
            viewModelFactory { initializer { MusicModel(application, AdversarialCatalog) } }
        } else defaultViewModelProviderFactory
        ViewModelProvider(this, factory)[MusicModel::class.java]
    }

    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(AppLanguages.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        RecomposeCounter.enabled = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        val continuityMode = if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0)
            when (intent.getStringExtra("resonance.continuity")) {
                "off" -> ContinuityMode.Off
                "tonal" -> ContinuityMode.Tonal
                else -> ContinuityMode.Hybrid
            } else ContinuityMode.Hybrid
        val fixtures = DemoFixtures(music.catalog)
        if (savedInstanceState == null) when (fixture) {
            "adversarial" -> music.play(music.catalog.tracks)
            "long" -> music.play(listOf(fixtures.longTitle))
            "missing" -> music.play(listOf(fixtures.missingArtwork))
            "blue" -> music.play(listOf(fixtures.blue))
            "ended" -> music.play(listOf(fixtures.short))
            "lyrics-plain", "lyrics-missing" -> music.play(listOf(music.catalog.tracks.last()))
        }
        setContent {
            ResonanceTheme {
                Surface(color = Neutral.surface, contentColor = Neutral.ink) {
                    MusicApp(music, window, fixture, continuityMode)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        music.foreground(true)
    }

    override fun onPause() {
        music.foreground(false)
        super.onPause()
    }
}

private val tabs = listOf(R.string.nav_home, R.string.nav_search, R.string.nav_library)
private val tabIcons = listOf(Icons.Default.Home, Icons.Default.Search, Icons.Default.LibraryMusic)

@Composable
private fun MusicApp(model: MusicModel, window: Window, fixture: String?, continuityMode: ContinuityMode) {
    if (PlaybackProbe.enabled) SideEffect { PlaybackProbe.recordComposition("root") }
    if (RecomposeCounter.enabled) {
        SideEffect { RecomposeCounter.root++ }
        LaunchedEffect(Unit) { RecomposeCounter.report() }
    }
    WarmCatalogArtwork(model.catalog.records)
    val nav = rememberNavController()
    val playback by model.playback.collectAsStateWithLifecycle()
    val saved by model.saved.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val selected = entry?.destination?.hierarchy?.firstNotNullOfOrNull { destination ->
        destination.route?.takeIf { it.startsWith("catalog/") && it.count { c -> c == '/' } == 1 }
            ?.substringAfter('/')?.toIntOrNull()
    }
    val rawRoute = entry?.destination?.route
    val route = if (selected != null) rawRoute?.removePrefix("catalog/${selected}/") else rawRoute
    fun selectTab(tab: Int) {
        val route = "catalog/$tab"
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val open: (String) -> Unit = { destination ->
        val family = destination.substringBefore('/')
        if (family == "tab") selectTab(destination.substringAfter('/').toInt())
        else {
            val target = if (family in listOf("record", "artist", "popular", "mb-record", "mb-artist", "local-playlist", "ytm-playlist"))
                "catalog/${selected ?: 0}/$destination" else destination
            nav.navigate(target) { launchSingleTop = true }
        }
    }
    val back: () -> Unit = { nav.popBackStack() }

    val activity = requireNotNull(LocalActivity.current)
    val detailRecord = entry?.arguments?.getString("id")?.let { id -> model.catalog.records.find { it.id == id } }
    val browseVisible = selected != null
    val artistHero = route == "artist/{id}" && detailRecord != null
    val track = playback.queue.getOrNull(playback.index)
    val paletteRecord = remember(track) {
        track?.artwork?.let { art ->
            if (track.record.id == "mostarda" && track.record == model.catalog.records[1]) track.record
            else track.record.copy(art = art)
        }
    }
    val playerTones = tones(paletteRecord, FloatingTokens.missingArtwork)
    val mediaLoaded = playback.hasStarted || (PlaybackProbe.enabled && track != null)
    val frame = if (route == "lyrics") playerTones else tones(detailRecord)
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val scope = rememberCoroutineScope()
    var owner by rememberSaveable { mutableStateOf<String?>(null) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var settle by remember { mutableStateOf<Job?>(null) }
    val entryId = entry?.id
    val belongsHere = owner != null && owner == entryId
    LaunchedEffect(entryId) {
        settle?.cancel()
        settle = null
        if (PlaybackProbe.enabled && entryId != null) {
            owner = entryId
            expanded = true
            progress = 1f
        } else progress = if (belongsHere && expanded) 1f else 0f
    }
    fun moveTo(openPlayer: Boolean, velocity: Float = 0f) {
        settle?.cancel()
        owner = entryId
        expanded = openPlayer
        settle = scope.launch {
            animate(progress, if (openPlayer) 1f else 0f, initialVelocity = velocity,
                animationSpec = MotionSystem.spatial()) { value, _ ->
                progress = value.coerceIn(0f, 1f)
            }
            settle = null
        }
    }
    LaunchedEffect(mediaLoaded) {
        if (!mediaLoaded) {
            settle?.cancel()
            expanded = false
            progress = 0f
            if (route == "queue" || route == "lyrics") back()
        }
    }
    val p = if (mediaLoaded && belongsHere && browseVisible && !imeVisible) progress else 0f
    BackHandler(enabled = p > 0f) { moveTo(false) }
    val artistBarsMix = ((p - .94f) / .06f).coerceIn(0f, 1f)
    val topColor = when {
        artistHero -> lerp(Color(0xFF474747), playerTones.container, artistBarsMix)
        route == "lyrics" -> frame.container
        else -> lerp(frame.surface, playerTones.container, p)
    }
    val lifted = browseVisible
    val systemInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val (statusInset, navigationInset) = continuityInsets(systemInsets, lifted)
    var footerHeight by remember { mutableIntStateOf(0) }
    val lowerTint = contextualEdge(frame.surface, playerTones.container, mediaLoaded && detailRecord == null)
    val request = FloatingVisibilityRequest(selected, mediaLoaded, imeVisible, p)
    AppScaffold(window, topColor, lerp(lowerTint, playerTones.surface, p), liftVertical = lifted, request = request) { floating ->
        val footerExpected = floating.hasFooter
        val footerPadding = if (footerExpected) with(density) { footerHeight.toDp() } else 0.dp
        val continuity = SurfaceContinuity(
            if (p >= .96f) ContinuityMode.Off else continuityMode, statusInset, navigationInset,
            footerPadding, frame.surface, lowerTint, hero = artistHero, keyboard = imeVisible,
            floatingProtection = floating.navigationOpacity, glassSupported = supportsFloatingGlass()
        )
        CompositionLocalProvider(LocalSurfaceContinuity provides continuity) {
        BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
            val viewport = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
            val travel = (viewport.height * .78f).coerceAtLeast(1f)
            var rootOffset by remember { mutableStateOf(Offset.Zero) }
            var miniPrimary by remember { mutableStateOf<Rect?>(null) }
            var expandedPrimary by remember { mutableStateOf<Rect?>(null) }
            var miniBounds by remember { mutableStateOf<Rect?>(null) }
            var miniCover by remember { mutableStateOf<Rect?>(null) }
            var miniTitle by remember { mutableStateOf<Rect?>(null) }
            var fullCover by remember { mutableStateOf<Rect?>(null) }
            var fullTitle by remember { mutableStateOf<Rect?>(null) }
            var dragOrigin by remember { mutableStateOf(false) }
            val isSettling by rememberUpdatedState(settle != null)
            val beginDrag by rememberUpdatedState {
                settle?.cancel()
                settle = null
                dragOrigin = expanded && owner == entryId
                owner = entryId
            }
            val dragBy by rememberUpdatedState<(Float) -> Unit>({ delta ->
                progress = (progress - delta / travel).coerceIn(0f, 1f)
            })
            val releaseDrag by rememberUpdatedState<(Float, Boolean) -> Unit>({ velocity, cancelled ->
                val fractionVelocity = -velocity / travel
                val target = when {
                    cancelled -> dragOrigin
                    fractionVelocity > .7f -> true
                    fractionVelocity < -.7f -> false
                    dragOrigin -> progress > .76f
                    else -> progress > .24f
                }
                moveTo(target, if (cancelled) 0f else fractionVelocity)
            })
            val gesture = Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val velocity = VelocityTracker()
                    var distance = 0f
                    var lastMove = down.uptimeMillis
                    var initialDelta = 0f
                    val interrupted = isSettling
                    val start = if (interrupted) down else awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                        initialDelta = over
                        change.consume()
                    } ?: return@awaitEachGesture

                    beginDrag()
                    if (interrupted) down.consume()
                    velocity.addPosition(start.uptimeMillis, Offset.Zero)
                    fun update(change: PointerInputChange, delta: Float) {
                        distance += delta
                        lastMove = change.uptimeMillis
                        velocity.addPosition(lastMove, Offset(0f, distance))
                        dragBy(delta)
                    }
                    if (initialDelta != 0f) update(start, initialDelta)
                    val completed = verticalDrag(start.id) { change ->
                        val delta = change.positionChange().y
                        change.consume()
                        update(change, delta)
                    }
                    val speed = if (SystemClock.uptimeMillis() - lastMove < 100L) velocity.calculateVelocity().y else 0f
                    releaseDrag(speed, !completed || (interrupted && distance == 0f))
                }
            }
            val artworkShared = p > 0f && miniCover != null && fullCover != null
            val fromControl = miniPrimary
            val toControl = expandedPrimary
            val sharedControl = p > 0f && p < 1f && fromControl != null && toControl != null
            val sculptedCorner by animateDpAsState(if (playback.playing) 19.dp else 34.dp,
                MotionSystem.spatial(), label = " botão compartilhado")
            Box(Modifier.fillMaxSize().onGloballyPositioned { rootOffset = it.positionInRoot() }) {
                Box(Modifier.fillMaxSize().then(
                    if (p >= .90f) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier
                )) {
                    SharedTransitionLayout(Modifier.fillMaxSize()) {
                        val transition = this
                        NavHost(
                            nav, startDestination = when (fixture) {
                                "loading", "skeleton", "empty", "error", "partial", "unavailable", "album", "playlist", "playlist-paged" -> "fixture"
                                "lyrics-plain", "lyrics-missing" -> "lyrics"
                                else -> "catalog/0"
                            },
                            enterTransition = { fadeIn(tween(MotionSystem.state)) },
                            exitTransition = { fadeOut(tween(MotionSystem.feedback)) }
                        ) {
                            for (tab in tabs.indices) navigation(startDestination = "tab/$tab", route = "catalog/$tab") {
                            composable("tab/$tab") {
                                CompositionLocalProvider(LocalArtworkTransition provides ArtworkTransition(transition, this)) {
                                    when (tab) {
                                        0 -> if (fixture == "home" || fixture == "home-empty") Home(open, { model.play(model.catalog.tracksFor(it)) }, catalog = model.catalog,
                                            sections = listOf(HomeSection.Tracks, HomeSection.Genres, HomeSection.Releases, HomeSection.Artists),
                                            records = model.catalog.records.take(3),
                                            recommendations = if (fixture == "home-empty") emptyList() else DemoFixtures(model.catalog).run { listOf(longTitle, missingArtwork, blue) },
                                            playTrack = { model.play(listOf(it)) })
                                        else {
                                            val history by model.listeningHistory.collectAsStateWithLifecycle()
                                            val favorites by model.savedTracks.collectAsStateWithLifecycle()
                                            val market by model.market.collectAsStateWithLifecycle()
                                            val rhythms by model.rhythms.collectAsStateWithLifecycle()
                                            val artists = (favorites + history).flatMap(Track::artists)
                                                .filter(String::isNotBlank).distinct().take(4)
                                            var forYou by remember(artists) { mutableStateOf<List<Record>?>(null) }
                                            var rhythmPicks by remember(rhythms, artists) { mutableStateOf<List<Track>?>(null) }
                                            val lifecycle = LocalLifecycleOwner.current.lifecycle
                                            LaunchedEffect(artists, rhythms, lifecycle) {
                                                if (!model.realPlayback) return@LaunchedEffect
                                                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                                    if (forYou == null) forYou = model.artistNews(artists)
                                                    if (rhythmPicks == null && (artists.size < 3 || forYou.isNullOrEmpty())) {
                                                        rhythmPicks = model.rhythmTracks(rhythms)
                                                    }
                                                }
                                            }
                                            val locale = LocalConfiguration.current.locales[0]
                                            val marketLabel = market.takeIf(String::isNotEmpty)
                                                ?.let { java.util.Locale.Builder().setRegion(it).build().getDisplayCountry(locale) }
                                            Home(open, { model.play(model.catalog.tracksFor(it)) },
                                                sections = if (model.realPlayback) listOf(HomeSection.ForYou, HomeSection.Tracks, HomeSection.Releases)
                                                    else listOf(HomeSection.Recent, HomeSection.Releases, HomeSection.Mixes, HomeSection.Artists),
                                                catalog = model.catalog, recommendations = history.take(6),
                                                playTrack = { model.play(listOf(it)) }, realPlayback = model.realPlayback,
                                                signedIn = model.ytmSession?.signedIn?.collectAsStateWithLifecycle()?.value,
                                                pilot = model.remote != null, trending = model.trending.collectAsStateWithLifecycle().value,
                                                retryTrending = model::refreshTrending, marketLabel = marketLabel,
                                                artistNews = forYou.orEmpty(), rhythmTracks = rhythmPicks.orEmpty())
                                        }
                                        1 -> Search(model, playback, saved, open)
                                        2 -> Library(model, playback, saved, open)
                                    }
                                }
                            }
                            for (kind in listOf("record", "artist")) composable("catalog/$tab/$kind/{id}") { screen ->
                                val record = model.catalog.records.firstOrNull { it.id == screen.arguments?.getString("id") }
                                if (record != null) {
                                    CompositionLocalProvider(LocalArtworkTransition provides ArtworkTransition(transition, this)) {
                                        Detail(record, kind == "artist", model, playback, saved, back, open, frame)
                                    }
                                } else UnavailableTrackDetail(back)
                            }
                            for (kind in listOf("mb-record", "mb-artist")) composable("catalog/$tab/$kind/{id}") { screen ->
                                RemoteDetail(screen.arguments?.getString("id").orEmpty(), kind == "mb-artist", model, back, open, frame)
                            }
                            composable("catalog/$tab/ytm-playlist/{id}") { screen ->
                                screen.arguments?.getString("id")?.let { id ->
                                    RemotePlaylistScreen(id, model, playback, saved, back)
                                }
                            }
                            composable("catalog/$tab/local-playlist/{id}") { screen ->
                                screen.arguments?.getString("id")?.toLongOrNull()?.let { id ->
                                    LocalPlaylistScreen(id, model, playback, saved, back)
                                }
                            }
                            composable("catalog/$tab/popular/{id}") { screen ->
                                val record = model.catalog.records.find { it.id == screen.arguments?.getString("id") }
                                if (record != null) ArtistTracks(record, model, playback, saved, frame, back, open)
                            }
                            }
                            composable("settings") {
                                val session = model.ytmSession
                                val market by model.market.collectAsStateWithLifecycle()
                                val rhythms by model.rhythms.collectAsStateWithLifecycle()
                                AppLanguages.Settings(activity, back, session?.signedIn?.collectAsStateWithLifecycle()?.value,
                                    { open("ytm-login") }, { session?.signOut() }, market, model::setMarket, rhythms, model::toggleRhythm)
                            }
                            composable("ytm-login") { model.ytmSession?.let { YouTubeMusicLogin(it, back) } }
                            composable("track-detail/{kind}/{id}") { screen ->
                                val id = screen.arguments?.getString("id")
                                val track = model.detailTracks[id] ?: playback.queue.firstOrNull { it.id == id }
                                if (track == null) UnavailableTrackDetail(back)
                                else TrackDetails(track, screen.arguments?.getString("kind") == "artist",
                                    model, playback, saved, back, open)
                            }
                            composable("queue") { if (mediaLoaded) QueueScreen(model, playback, back) }
                            composable("lyrics") {
                                if (mediaLoaded) LyricsScreen(model, playback, { if (!nav.popBackStack()) open("tab/0") }, frame,
                                    when (fixture) {
                                        "lyrics-plain" -> LyricsPresentation.Plain
                                        "lyrics-missing" -> LyricsPresentation.Unavailable
                                        else -> null
                                    })
                            }
                            composable("fixture") {
                                DataReadinessScreen(fixture.orEmpty(), model, playback, { open("tab/0") })
                            }
                        }
                    }
                    if (footerExpected) Column(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = navigationInset)
                            .onSizeChanged { footerHeight = it.height }
                    ) {
                    if (floating.miniPlayer) {
                        Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                            contentAlignment = Alignment.Center) {
                            Box(Modifier.widthIn(max = 440.dp)) {
                                MiniPlayer(model, playback, playerTones,
                                    { moveTo(true) }, gesture, p, artworkShared,
                                    { miniBounds = it }, { miniCover = it }, { miniTitle = it },
                                    { miniPrimary = it }, sharedControl)
                            }
                        }
                    }
                    val visibleTab = floating.tab
                    if (visibleTab != null) {
                        val semantics = if (floating.controlsInteractive) Modifier else
                            Modifier.clearAndSetSemantics { hideFromAccessibility() }
                        Box(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                                .graphicsLayer { alpha = floating.navigationOpacity; scaleX = 1f - p * .04f }
                                .then(semantics),
                            contentAlignment = Alignment.Center
                        ) {
                            FloatingNavigation(visibleTab, frame, if (detailRecord == null) playerTones else frame, playback.hasStarted || detailRecord != null) { tab ->
                                if (tab != visibleTab && floating.controlsInteractive) selectTab(tab)
                            }
                        }
                    }
                    }
                }
                if (p > 0f) {
                    if (PlaybackProbe.enabled) SideEffect { PlaybackProbe.recordComposition("player") }
                    val panel = miniBounds?.let { compact ->
                        interpolateBounds(compact, Rect(rootOffset, viewport), p).translate(-rootOffset)
                    }
                    val radius = FloatingTokens.miniRadius * (1f - p)
                    if (panel != null) {
                        Box(
                            Modifier.placeAt(panel)
                                .clip(RoundedCornerShape(radius))
                                .background(Brush.verticalGradient(listOf(
                                    lerp(FloatingTokens.miniTop(playerTones), playerTones.container, p),
                                    lerp(miniPlayerBase(playerTones), playerTones.surface, p)
                                )))
                        )
                    }
                    val from = miniCover
                    val to = fullCover
                    val artwork = if (from != null && to != null) interpolateBounds(from, to, p) else null
                    Player(
                        model, playback, saved, { moveTo(false) }, open, playerTones,
                        modifier = gesture,
                        panelClip = if (panel != null && p < 1f) {
                            val corner = CornerRadius(with(density) { radius.toPx() })
                            Modifier.clip(GenericShape { _, _ -> addRoundRect(RoundRect(panel, corner)) })
                        } else Modifier,
                        progress = p, sharedArtwork = artworkShared, drawBehindTop = lifted,
                        coverBounds = { fullCover = it }, titleBounds = { fullTitle = it },
                        compactTitle = miniTitle, expandedTitle = fullTitle, movingCover = artwork,
                        primaryBounds = { expandedPrimary = it }, sharedPrimary = sharedControl
                    )
                    if (artworkShared && artwork != null) {
                        Crossfade(playback.track.artwork to playback.track.record.artworkUrl, Modifier.placeAt(artwork.translate(-rootOffset)).clip(
                            RoundedCornerShape(FloatingTokens.miniArtworkRadius + 9.dp * p)
                        ).then(gesture).testTag("player-shared-cover"),
                            animationSpec = tween(MotionSystem.color), label = "arte compartilhada") { (art, url) ->
                            PlaybackArtwork(art,Modifier.fillMaxSize(), 0.dp, playerTones, url)
                        }
                    }
                }
                if (sharedControl) {
                    val bounds = interpolateBounds(fromControl, toControl, p).translate(-rootOffset)
                    val radius = FloatingTokens.orbitalFace / 2 + (sculptedCorner - FloatingTokens.orbitalFace / 2) * p
                    PlaybackFace(playback.playing, playerTones, RoundedCornerShape(radius), 22.dp + 9.dp * p,
                        Modifier.placeAt(bounds).testTag("player-shared-primary"))
                }
                if (artistHero && continuityMode == ContinuityMode.Off) {
                    val safeDrawing = WindowInsets.safeDrawing
                    val inset = with(density) { safeDrawing.getTop(density).toDp() }
                    if (inset > 0.dp) {
                        val scrimHeight = inset + 22.dp
                        val alpha = 1f - artistBarsMix
                        Box(Modifier.fillMaxWidth().height(scrimHeight).background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = .73f * alpha),
                                (inset.value / scrimHeight.value) to Color.Black.copy(alpha = .56f * alpha),
                                1f to Color.Transparent
                            )
                        ))
                    }
                }
            }
        }
    }
}
}

internal fun LayoutCoordinates.resonanceBounds(): Rect =
    Rect(positionInRoot(), Size(size.width.toFloat(), size.height.toFloat()))

internal fun interpolateBounds(start: Rect, end: Rect, p: Float): Rect = Rect(
    start.left + (end.left - start.left) * p,
    start.top + (end.top - start.top) * p,
    start.right + (end.right - start.right) * p,
    start.bottom + (end.bottom - start.bottom) * p
)

@Composable
private fun Modifier.placeAt(rect: Rect): Modifier {
    val density = LocalDensity.current
    return offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
        .size(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() })
}

@Composable
private fun AppScaffold(
    window: Window, top: Color, bottom: Color, liftVertical: Boolean,
    request: FloatingVisibilityRequest,
    content: @Composable ColumnScope.(FloatingVisibility) -> Unit
) {
    val controller = remember(window) { WindowCompat.getInsetsController(window, window.decorView) }
    val darkStatus = contrast(Color.Black, top) >= contrast(Color.White, top)
    val darkNavigation = contrast(Color.Black, bottom) >= contrast(Color.White, bottom)
    LaunchedEffect(controller, darkStatus, darkNavigation) {
        controller.isAppearanceLightStatusBars = darkStatus
        controller.isAppearanceLightNavigationBars = darkNavigation
    }
    val systemInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val contentInsets = if (liftVertical) systemInsets.only(WindowInsetsSides.Horizontal)
        else systemInsets
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .windowInsetsPadding(contentInsets)
            .imePadding()
    ) {
        content(request.resolve())
    }
}

@Composable
internal fun FloatingNavigation(selected: Int, context: Tones, music: Tones? = null, loaded: Boolean = music != null, onSelect: (Int) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val presence by animateFloatAsState(if (loaded) 1f else 0f, tween(MotionSystem.color), label = "pigmento")
    val colors = FloatingTokens.navigationColors(context, music, presence)
    val surface = colors.surface
    val ink = colors.ink
    val selection = colors.selection
    val selectedInk = colors.selectedInk
    val continuity = LocalSurfaceContinuity.current
    BoxWithConstraints(
        Modifier.layout { measurable, constraints ->
            val width = FloatingTokens.navigationWidth(constraints.maxWidth.toDp()).roundToPx()
            val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }.testTag("floating-navigation")
            .clip(CircleShape)
            .tonalTranslucency(lerp(surface, ink, .045f), surface, continuity.navigationOpacity, tonalVeil = !continuity.floatingGlass)
            .border(1.dp, ink.copy(alpha = .055f), CircleShape)
            .padding(4.dp).selectableGroup()
    ) {
        val width = maxWidth / tabs.size
        val offset by animateDpAsState(width * selected, MotionSystem.spatial(), label = "aba")
        val inset by animateDpAsState(
            if (selected == 2) 2.dp else 4.dp, MotionSystem.spatial(), label = "largura do indicador"
        )
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier.offset { IntOffset((offset + inset).roundToPx(), 0) }
                    .width(width - inset * 2).fillMaxHeight().padding(vertical = 2.dp)
                    .background(selection, CircleShape)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { index, title ->
                val tint = if (index == selected) selectedInk else ink.copy(alpha = .74f)
                val target = Modifier.weight(1f).heightIn(min = FloatingTokens.navigationHeight).clip(CircleShape)
                    .selectable(index == selected, role = Role.Tab, onClick = {
                        if (index != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(index)
                    })
                Column(target.padding(horizontal = 4.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                    Icon(tabIcons[index], null, Modifier.size(19.dp), tint)
                    Text(stringResource(title), color = tint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (index == selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
