package com.resonance.music

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PodcastProgress(
    val trackId: String,
    val title: String,
    val showId: String,
    val showName: String,
    val creator: String,
    val artworkUrl: String? = null,
    val durationSeconds: Int,
    val fraction: Float,
    val updatedAtMs: Long
) {
    fun toTrack(): Track {
        val record = Record(showId, showName, creator, "Podcast", ArtKey.Focus, artworkUrl)
        return Track(
            id = trackId,
            title = title,
            record = record,
            seconds = durationSeconds,
            artists = listOfNotNull(creator.takeIf(String::isNotBlank) ?: showName.takeIf(String::isNotBlank)),
            artwork = ArtKey.Focus,
            available = true,
            isPodcast = true
        )
    }
}

@Serializable
private data class SavedShowDto(
    val id: String,
    val name: String,
    val artist: String,
    val artworkUrl: String? = null
) {
    fun toRecord() = Record(id, name, artist, "Podcast", ArtKey.Focus, artworkUrl)
}

internal class PodcastStore(private val prefs: SharedPreferences) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _inProgress = MutableStateFlow(loadProgress())
    val inProgress: StateFlow<List<PodcastProgress>> = _inProgress.asStateFlow()

    private val _followedShows = MutableStateFlow(loadShows())
    val followedShows: StateFlow<List<Record>> = _followedShows.asStateFlow()

    fun savedFraction(trackId: String): Float? =
        _inProgress.value.firstOrNull { it.trackId == trackId }?.fraction

    fun saveProgress(track: Track, fraction: Float) {
        if (!track.isPodcast) return
        val clamped = fraction.coerceIn(0f, 1f)
        val current = _inProgress.value.toMutableList()
        current.removeAll { it.trackId == track.id }
        val elapsedSec = if (track.seconds > 0) (clamped * track.seconds).toInt() else 0
        if (clamped < 0.95f && (elapsedSec >= 5 || clamped >= 0.02f)) {
            current.add(
                0,
                PodcastProgress(
                    trackId = track.id,
                    title = track.title,
                    showId = track.record.id,
                    showName = track.record.name.ifBlank { track.artistLabel },
                    creator = track.artistLabel.ifBlank { track.record.artist },
                    artworkUrl = track.record.artworkUrl,
                    durationSeconds = track.seconds,
                    fraction = clamped,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
        val trimmed = current.take(24)
        _inProgress.value = trimmed
        runCatching { prefs.edit().putString(KEY_PROGRESS, json.encodeToString(trimmed)).apply() }
    }

    fun toggleFollow(show: Record) {
        val current = _followedShows.value.toMutableList()
        if (current.any { it.id == show.id }) {
            current.removeAll { it.id == show.id }
        } else {
            current.add(0, show)
        }
        _followedShows.value = current
        val dtos = current.map { SavedShowDto(it.id, it.name, it.artist, it.artworkUrl) }
        runCatching { prefs.edit().putString(KEY_SHOWS, json.encodeToString(dtos)).apply() }
    }

    private fun loadProgress(): List<PodcastProgress> = runCatching {
        val raw = prefs.getString(KEY_PROGRESS, null) ?: return emptyList()
        json.decodeFromString<List<PodcastProgress>>(raw).sortedByDescending { it.updatedAtMs }
    }.getOrDefault(emptyList())

    private fun loadShows(): List<Record> = runCatching {
        val raw = prefs.getString(KEY_SHOWS, null) ?: return emptyList()
        json.decodeFromString<List<SavedShowDto>>(raw).map { it.toRecord() }
    }.getOrDefault(emptyList())

    private companion object {
        const val KEY_PROGRESS = "podcast_progress_v1"
        const val KEY_SHOWS = "podcast_shows_v1"
    }
}

private data class PodcastCategory(val key: String, val labelRes: Int, val query: String)

private val podcastCategories = listOf(
    PodcastCategory("trending", R.string.podcast_cat_trending, ""),
    PodcastCategory("tech", R.string.podcast_cat_tech, "technology"),
    PodcastCategory("comedy", R.string.podcast_cat_comedy, "comedy"),
    PodcastCategory("news", R.string.podcast_cat_news, "news"),
    PodcastCategory("business", R.string.podcast_cat_business, "business"),
    PodcastCategory("science", R.string.podcast_cat_science, "science"),
    PodcastCategory("culture", R.string.podcast_cat_culture, "culture")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PodcastsScreen(model: MusicModel, playback: Playback, open: (String) -> Unit) {
    val edge = LocalSurfaceContinuity.current
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val accent = LocalScreenAccent.current
    val inProgress by model.podcastStore.inProgress.collectAsStateWithLifecycle()
    val followedShows by model.podcastStore.followedShows.collectAsStateWithLifecycle()
    val signedIn = model.ytmSession?.signedIn?.collectAsStateWithLifecycle()?.value == true

    var query by rememberSaveable { mutableStateOf("") }
    val feed by model.podcastsFeed.collectAsStateWithLifecycle()
    val accountShows by model.accountPodcasts.collectAsStateWithLifecycle()
    var searchResults by remember { mutableStateOf<List<Record>>(emptyList()) }
    var loading by remember { mutableStateOf(feed.shelves.isEmpty()) }
    var searchLoading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }

    LaunchedEffect(model.realPlayback, signedIn) {
        if (model.youtube == null) {
            loading = false
            return@LaunchedEffect
        }
        if (feed.shelves.isEmpty()) loading = true
        model.loadPodcasts(signedIn)
        loading = false
    }

    LaunchedEffect(query) {
        val clean = query.trim()
        if (clean.length < 2) {
            searchResults = emptyList()
            searchLoading = false
            return@LaunchedEffect
        }
        val yt = model.youtube ?: return@LaunchedEffect
        searchLoading = true
        delay(280)
        searchResults = yt.searchPodcasts(clean)
        searchLoading = false
    }

    val myShows = remember(followedShows, accountShows) {
        (followedShows + accountShows).distinctBy(Record::id)
    }
    val myShowIds = remember(myShows) { myShows.mapTo(mutableSetOf(), Record::id) }
    val activeTrackId = if (playback.hasStarted) playback.track.id else null

    val feedItems = remember(feed) { feed.shelves.flatMap { it.items } }
    val discoveredShows = remember(feedItems, feed.mixes, myShowIds) {
        val fromShelves = feedItems.mapNotNull {
            when (it) {
                is RemoteHomeItem.Playlist -> it.record
                is RemoteHomeItem.Album -> it.record
                else -> null
            }
        }
        (fromShelves + feed.mixes)
            .distinctBy(Record::id)
            .filterNot { it.id in myShowIds }
    }
    val featuredShows = remember(discoveredShows, myShows) {
        discoveredShows.ifEmpty { myShows }.take(6)
    }
    val featuredShowIds = remember(featuredShows) { featuredShows.mapTo(mutableSetOf(), Record::id) }
    val inProgressIds = remember(inProgress) { inProgress.mapTo(mutableSetOf(), PodcastProgress::trackId) }
    val newEpisodes = remember(feedItems, feed.quickPicks, inProgressIds) {
        val fromShelves = feedItems.filterIsInstance<RemoteHomeItem.Song>().map { it.track.copy(isPodcast = true) }
        val fromQuickPicks = feed.quickPicks.map { it.copy(isPodcast = true) }
        (fromShelves + fromQuickPicks)
            .distinctBy(Track::id)
            .filterNot { it.id in inProgressIds }
            .take(NEW_EPISODES_LIMIT)
    }
    val extraShowShelves = remember(feed.shelves, myShowIds, featuredShowIds) {
        feed.shelves.mapNotNull { shelf ->
            if (shelf.title.isBlank()) return@mapNotNull null
            val shows = shelf.items.mapNotNull {
                when (it) {
                    is RemoteHomeItem.Playlist -> it.record
                    is RemoteHomeItem.Album -> it.record
                    else -> null
                }
            }.distinctBy(Record::id).filterNot { it.id in myShowIds || it.id in featuredShowIds }
            if (shows.size >= 3) shelf.title to shows.take(9) else null
        }.take(2)
    }
    val pagerState = rememberPagerState { inProgress.size }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            if (refreshing) return@PullToRefreshBox
            if (model.youtube == null) return@PullToRefreshBox
            refreshing = true
            scope.launch {
                model.loadPodcasts(signedIn, forceRefresh = true)
                refreshing = false
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            Modifier.fillMaxSize().scrollAwareContinuity(list),
            state = list,
            contentPadding = edge.padding(bottom = edge.bottom + 28.dp)
        ) {
            var podSectionIdx = 0
            fun nextPodIndex(): String {
                podSectionIdx += 1
                return podSectionIdx.toString().padStart(2, '0')
            }

            // Line A Header: 34sp SemiBold title + 52dp pill search bar.
            item("podcasts-header") {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.nav_podcasts),
                        color = Neutral.ink,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.6).sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.padding(horizontal = 8.dp)) {
                        StudioSearchField(
                            value = query,
                            onValueChange = { query = it },
                            hint = stringResource(R.string.podcasts_search_hint),
                            onSearch = { focusManager.clearFocus() }
                        )
                    }
                }
            }

            if (query.trim().length >= 2) {
                item("podcasts-search-title") {
                    MisturaSectionTitle(nextPodIndex(), stringResource(R.string.podcasts_results), accent)
                }
                if (searchLoading && searchResults.isEmpty()) {
                    item("podcasts-search-shimmer") { MisturaPodcastGridShimmer() }
                } else if (searchResults.isEmpty()) {
                    item("podcasts-search-empty") {
                        ContentNotice(
                            stringResource(R.string.no_results),
                            stringResource(R.string.podcasts_empty_search)
                        )
                    }
                } else {
                    items(searchResults.chunked(3), key = { row -> "pod-search-row-${row.joinToString { it.id }}" }) { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { show ->
                                Box(Modifier.weight(1f)) {
                                    MisturaPodcastShowTile(show) {
                                        model.remoteRecords[show.id] = show
                                        open("ytm-podcast/${show.id}")
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            } else {
                // 01 · Continuar ouvindo (featured tonal resume block derived from episode artwork; AI summary lives in episode/player).
                if (inProgress.isNotEmpty()) {
                    val idx = nextPodIndex()
                    item("podcasts-continue-title") {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    idx,
                                    color = accent,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                                Text(
                                    stringResource(R.string.podcasts_continue),
                                    color = Neutral.ink,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 22.sp,
                                        lineHeight = 26.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (inProgress.size > 1) {
                                Text(
                                    "${pagerState.currentPage.coerceIn(0, inProgress.lastIndex) + 1} / ${inProgress.size}",
                                    color = NeutralMuted,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                        }
                    }
                    item("podcasts-continue-row") {
                        if (inProgress.size == 1) {
                            val resumeItem = inProgress.first()
                            val track = remember(resumeItem) { resumeItem.toTrack() }
                            val isActive = activeTrackId == resumeItem.trackId
                            Box(Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
                                MisturaContinuePodcastRow(
                                    item = resumeItem,
                                    isPlaying = isActive && playback.playing,
                                    fallbackAccent = accent,
                                    onToggle = {
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        if (isActive) model.toggle()
                                        else model.playPodcastEpisode(listOf(track), track)
                                    }
                                )
                            }
                        } else {
                            HorizontalPager(
                                state = pagerState,
                                contentPadding = PaddingValues(horizontal = 24.dp),
                                pageSpacing = 12.dp,
                                key = { inProgress.getOrNull(it)?.trackId ?: it }
                            ) { page ->
                                val resumeItem = inProgress.getOrNull(page) ?: return@HorizontalPager
                                val track = remember(resumeItem) { resumeItem.toTrack() }
                                val isActive = activeTrackId == resumeItem.trackId
                                MisturaContinuePodcastRow(
                                    item = resumeItem,
                                    isPlaying = isActive && playback.playing,
                                    fallbackAccent = accent,
                                    onToggle = {
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        if (isActive) model.toggle()
                                        else model.playPodcastEpisode(listOf(track), track)
                                    }
                                )
                            }
                        }
                    }
                }

                // 02 · Seus programas (followed + account shows, clearly separated from discovery).
                if (myShows.isNotEmpty()) {
                    val myShowsIdx = nextPodIndex()
                    item("podcasts-my-shows-title") {
                        MisturaSectionTitle(myShowsIdx, stringResource(R.string.podcasts_my_shows), accent)
                    }
                    item("podcasts-my-shows-row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(myShows, key = { "pod-my-${it.id}" }) { show ->
                                Box(Modifier.width(116.dp)) {
                                    MisturaPodcastShowTile(show) {
                                        model.remoteRecords[show.id] = show
                                        open("ytm-podcast/${show.id}")
                                    }
                                }
                            }
                        }
                    }
                }

                // Programas em destaque (3-column square cover grid, deduplicated from Seus programas).
                val showFeaturedPlaceholder = loading && feed.shelves.isEmpty()
                if (showFeaturedPlaceholder || featuredShows.isNotEmpty()) {
                    val featuredIdx = nextPodIndex()
                    item("podcasts-featured-title") {
                        MisturaSectionTitle(featuredIdx, stringResource(R.string.podcasts_featured_shows), accent)
                    }
                    if (showFeaturedPlaceholder) {
                        item("podcasts-featured-shimmer") { MisturaPodcastGridShimmer() }
                    } else {
                        items(featuredShows.chunked(3), key = { row -> "pod-featured-row-${row.joinToString { it.id }}" }) { row ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                row.forEach { show ->
                                    Box(Modifier.weight(1f)) {
                                        MisturaPodcastShowTile(show) {
                                            model.remoteRecords[show.id] = show
                                            open("ytm-podcast/${show.id}")
                                        }
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }

                if (!showFeaturedPlaceholder && feed.shelves.isEmpty() && myShows.isEmpty()) {
                    item("podcasts-feed-empty") {
                        ContentNotice(
                            stringResource(R.string.nav_podcasts),
                            stringResource(R.string.podcasts_empty_feed),
                            retry = {
                                scope.launch {
                                    model.loadPodcasts(signedIn, forceRefresh = true)
                                }
                            }
                        )
                    }
                } else if (!showFeaturedPlaceholder) {
                    // Novos episódios (deduplicated from in-progress, combining shelf + quickPicks episodes).
                    if (newEpisodes.isNotEmpty()) {
                        val idx = nextPodIndex()
                        item("podcasts-new-title") {
                            MisturaSectionTitle(idx, stringResource(R.string.podcasts_new_episodes), accent)
                        }
                        items(newEpisodes, key = { "pod-new-${it.id}" }) { ep ->
                            val isActive = activeTrackId == ep.id
                            MisturaPodcastEpisodeRow(
                                episode = ep,
                                active = isActive,
                                playing = isActive && playback.playing,
                                accent = accent
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                if (isActive) model.toggle()
                                else model.playPodcastEpisode(listOf(ep), ep)
                            }
                        }
                    }
                    // Curated regional podcast shelves directly from YouTube Music (deduplicated).
                    extraShowShelves.forEach { (shelfTitle, shelfShows) ->
                        val shelfIdx = nextPodIndex()
                        item("podcasts-extra-title-$shelfIdx") {
                            MisturaSectionTitle(shelfIdx, shelfTitle, accent)
                        }
                        item("podcasts-extra-row-$shelfIdx") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(shelfShows, key = { "pod-extra-$shelfIdx-${it.id}" }) { show ->
                                    Box(Modifier.width(116.dp)) {
                                        MisturaPodcastShowTile(show) {
                                            model.remoteRecords[show.id] = show
                                            open("ytm-podcast/${show.id}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MisturaSectionTitle(index: String, title: String, accent: Color = LocalScreenAccent.current) {
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            index,
            color = accent,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            modifier = Modifier.padding(bottom = 2.dp)
        )
        Text(
            title,
            color = Neutral.ink,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MisturaContinuePodcastRow(
    item: PodcastProgress,
    isPlaying: Boolean,
    fallbackAccent: Color,
    onToggle: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val track = remember(item) { item.toTrack() }
    val epTones = tones(track.record.takeIf { it.artworkUrl != null }, Neutral)
    val epAccent = if (epTones == Neutral) fallbackAccent else epTones.accent
    val surfaceBg = lerp(Neutral.container, epAccent, .11f)
    val remainingSec = ((1f - item.fraction) * item.durationSeconds).toInt().coerceAtLeast(0)
    val remainingLabel = if (remainingSec >= 60) "${remainingSec / 60} min" else if (remainingSec > 0) "${remainingSec}s" else ""
    val subtitle = listOf(item.showName.ifBlank { item.creator }, remainingLabel).filter(String::isNotBlank).joinToString(" · ")
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(surfaceBg)
            .tactilePress(interaction, .98f)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onToggle)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PlaybackArtwork(ArtKey.Focus, Modifier.size(72.dp), 14.dp, FloatingTokens.missingArtwork, item.artworkUrl)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                item.title,
                color = Neutral.ink,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    color = NeutralMuted,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                Modifier.padding(top = 4.dp)
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Neutral.ink.copy(alpha = .14f))
            ) {
                Box(
                    Modifier.fillMaxHeight()
                        .fillMaxWidth(item.fraction.coerceIn(0.03f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(epAccent)
                )
            }
        }
        val playInteraction = remember { MutableInteractionSource() }
        Box(
            Modifier.size(52.dp)
                .tactilePress(playInteraction, .92f)
                .clip(CircleShape)
                .background(epAccent)
                .clickable(interactionSource = playInteraction, indication = ripple(), role = Role.Button, onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                stringResource(if (isPlaying) R.string.pause else R.string.play),
                Modifier.size(24.dp),
                tint = readableOn(epAccent)
            )
        }
    }
}

@Composable
private fun MisturaPodcastShowTile(show: Record, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier.fillMaxWidth()
            .tactilePress(interaction, .96f)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onClick)
    ) {
        PlaybackArtwork(
            ArtKey.Focus,
            Modifier.fillMaxWidth().aspectRatio(1f),
            16.dp,
            FloatingTokens.missingArtwork,
            show.artworkUrl
        )
        Text(
            show.name,
            color = Neutral.ink,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun MisturaPodcastEpisodeRow(
    episode: Track,
    active: Boolean,
    playing: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val showLabel = episode.record.name.ifBlank { episode.artistLabel }
    val duration = episode.durationLabel.takeIf { episode.seconds > 0 }
    val subtitle = listOfNotNull(showLabel.takeIf(String::isNotBlank), duration).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth()
            .tactilePress(interaction, .98f)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PlaybackArtwork(episode.artwork, Modifier.size(56.dp), 12.dp, FloatingTokens.missingArtwork, episode.record.artworkUrl)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                episode.title,
                color = if (active) accent else Neutral.ink,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    color = NeutralMuted,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (active) {
            Icon(
                if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                null,
                Modifier.size(20.dp),
                tint = accent
            )
        }
    }
}

@Composable
private fun MisturaPodcastGridShimmer() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(3) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerBox(Modifier.fillMaxWidth().aspectRatio(1f), shape = RoundedCornerShape(16.dp))
                ShimmerBox(Modifier.fillMaxWidth(.75f).height(12.dp), shape = RoundedCornerShape(6.dp))
            }
        }
    }
}

private const val NEW_EPISODES_LIMIT = 10
private val FeaturedShowWidth = 124.dp

private val episodeNumberPattern = Regex("""(?i)(?:\bep(?:isode|isodio|isódio|\.)?\s*|#\s*)(\d{1,4})\b""")

/** Best-effort episode number parsed from titles such as "Ep. 142", "Episode 142" or "#142". */
private fun episodeNumber(title: String): Int? =
    episodeNumberPattern.find(title)?.groupValues?.get(1)?.toIntOrNull()

@Composable
private fun PodcastsHeader(query: String, onQuery: (String) -> Unit, onSearch: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        StudioScreenHeader(
            eyebrow = stringResource(R.string.podcasts_todays_edition),
            title = stringResource(R.string.nav_podcasts)
        )
        StudioSearchField(
            value = query,
            onValueChange = onQuery,
            hint = stringResource(R.string.podcasts_search_hint),
            onSearch = onSearch
        )
    }
}

@Composable
private fun PodcastCategoryChips(selected: String, onSelect: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(podcastCategories, key = { it.key }) { cat ->
            PulseChip(
                label = stringResource(cat.labelRes),
                selected = selected == cat.key,
                onClick = { onSelect(cat.key) }
            )
        }
    }
}

@Composable
private fun PodcastArtTag(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier.clip(RoundedCornerShape(6.dp))
            .background(Neutral.surface.copy(alpha = .82f))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        color = Neutral.ink,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        maxLines = 1
    )
}

@Composable
internal fun PodcastShowScreen(
    showId: String,
    model: MusicModel,
    playback: Playback,
    saved: Set<String>,
    back: () -> Unit,
    open: (String) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val followedShows by model.podcastStore.followedShows.collectAsStateWithLifecycle()
    val inProgress by model.podcastStore.inProgress.collectAsStateWithLifecycle()
    val progressByTrack = remember(inProgress) { inProgress.associateBy(PodcastProgress::trackId) }

    var show by remember(showId) { mutableStateOf(model.remoteRecords[showId]) }
    var episodes by remember(showId) { mutableStateOf<List<Track>>(emptyList()) }
    var cursor by remember(showId) { mutableStateOf<CatalogCursor?>(null) }
    var loading by remember(showId) { mutableStateOf(true) }
    var pageTrigger by remember(showId) { mutableStateOf(0) }

    LaunchedEffect(showId, pageTrigger) {
        if (!loading) return@LaunchedEffect
        val yt = model.youtube
        if (yt == null) {
            loading = false
            return@LaunchedEffect
        }
        val res = yt.playlist(showId, cursor)
        if (res is CatalogResult.Success) {
            val remote = res.items.firstOrNull()
            if (remote != null) {
                val mergedShow = remote.record.copy(
                    name = remote.record.name.ifBlank { show?.name.orEmpty() },
                    artist = remote.record.artist.ifBlank { show?.artist.orEmpty() },
                    artworkUrl = remote.record.artworkUrl ?: show?.artworkUrl
                )
                show = mergedShow
                model.remoteRecords[showId] = mergedShow
                val incoming = remote.entries.map { entry ->
                    entry.track.copy(
                        isPodcast = true,
                        record = entry.track.record.copy(
                            id = showId,
                            name = mergedShow.name.ifBlank { entry.track.record.name },
                            artworkUrl = entry.track.record.artworkUrl ?: mergedShow.artworkUrl
                        )
                    )
                }
                episodes = (episodes + incoming).distinctBy(Track::id)
                cursor = res.next
            }
        } else if (res == CatalogResult.Empty) {
            cursor = null
        }
        loading = false
    }

    val displayShow = show ?: Record(showId, stringResource(R.string.nav_podcasts), "", "Podcast", ArtKey.Focus, null)
    val followed = followedShows.any { it.id == showId }
    val colors = tones(displayShow.takeIf { it.artworkUrl != null }, FloatingTokens.missingArtwork)
    val activeTrackId = if (playback.hasStarted) playback.track.id else null
    val rawTitle = displayShow.name.ifBlank { stringResource(R.string.nav_podcasts) }
    val title = rawTitle.displayCase()
    val metadata = if (episodes.isNotEmpty()) {
        pluralStringResource(R.plurals.episode_count, episodes.size, episodes.size)
    } else ""

    var menuEpisode by remember { mutableStateOf<Track?>(null) }
    val resumeItem = remember(inProgress, episodes, rawTitle) {
        val epIds = episodes.mapTo(HashSet()) { it.id }
        inProgress.firstOrNull { it.trackId in epIds || (rawTitle.isNotBlank() && it.showName.equals(rawTitle, ignoreCase = true)) }
    }

    menuEpisode?.let { ep ->
        TrackActionsSheet(
            track = ep,
            model = model,
            saved = saved,
            colors = colors,
            open = open,
            onDismiss = { menuEpisode = null }
        )
    }

    EditorialDetail(
        title = title,
        kind = DetailKind.Playlist,
        colors = colors,
        back = back,
        // Same style in the hero slot and the flying title, so the shared title never grows over the eyebrow.
        heroTitleStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        heroTitleAlign = TextAlign.Start,
        compactHero = true,
        hero = { anchor ->
            val topInset = LocalSurfaceContinuity.current.top
            val artShape = RoundedCornerShape(20.dp)
            Row(
                Modifier.fillMaxWidth()
                    .padding(top = topInset + 68.dp, start = 20.dp, end = 20.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    Modifier.size(112.dp)
                        .clip(artShape)
                        .border(0.75.dp, colors.ink.copy(alpha = .12f), artShape)
                ) {
                    PlaybackArtwork(
                        ArtKey.Focus.takeIf { displayShow.artworkUrl != null },
                        Modifier.fillMaxSize(),
                        20.dp,
                        colors,
                        displayShow.artworkUrl
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        stringResource(R.string.podcast_singular).uppercase(),
                        color = colors.accent,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.1.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        title,
                        anchor.fillMaxWidth(),
                        color = colors.ink,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val authorMeta = listOf(displayShow.artist, metadata).filter(String::isNotBlank).joinToString(" · ")
                    if (authorMeta.isNotBlank()) {
                        Text(
                            authorMeta,
                            color = colors.ink.copy(alpha = .74f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    ) {
        // Shared action dock (no shuffle or like at show level) plus the Continue Listening card for returning users.
        item("podcast-show-cta") {
            val showActive = playback.hasStarted && episodes.any { it.id == activeTrackId }
            val showPlaying = showActive && playback.playing
            val followInteraction = remember { MutableInteractionSource() }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MusicActionGroup(
                    colors = colors,
                    saved = false,
                    play = {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        when {
                            showActive -> model.toggle()
                            resumeItem != null -> {
                                val track = episodes.firstOrNull { it.id == resumeItem.trackId } ?: resumeItem.toTrack()
                                model.playPodcastEpisode(episodes.ifEmpty { listOf(track) }, track)
                            }
                            else -> episodes.firstOrNull()?.let { model.playPodcastEpisode(episodes, it) }
                        }
                    },
                    save = null,
                    shuffle = null,
                    primaryLabel = stringResource(
                        when {
                            showPlaying -> R.string.pause
                            showActive || resumeItem != null -> R.string.podcasts_resume
                            else -> R.string.podcasts_latest_episode
                        }
                    ),
                    primaryIcon = if (showPlaying) StrokeIcons.Pause else StrokeIcons.Play,
                    leading = {
                        Row(
                            Modifier.height(52.dp)
                                .tactilePress(followInteraction, .95f)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = followInteraction,
                                    indication = ripple(),
                                    role = Role.Button
                                ) {
                                    haptics.performHapticFeedback(
                                        if (followed) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
                                    )
                                    model.podcastStore.toggleFollow(displayShow)
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val tint = if (followed) colors.accent else colors.strokeInk
                            Icon(if (followed) StrokeIcons.Check else StrokeIcons.PersonAdd, null, Modifier.size(24.dp), tint)
                            Text(
                                stringResource(if (followed) R.string.following else R.string.follow),
                                color = tint,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )

                if (resumeItem != null) {
                    val resumeTrack = remember(resumeItem, episodes) {
                        episodes.firstOrNull { it.id == resumeItem.trackId } ?: resumeItem.toTrack()
                    }
                    val isResumeActive = activeTrackId == resumeItem.trackId
                    val isResumePlaying = isResumeActive && playback.playing
                    val remainingSec = (resumeItem.durationSeconds - (resumeItem.durationSeconds * resumeItem.fraction).toInt()).coerceAtLeast(0)
                    val remainingLabel = if (remainingSec >= 60) {
                        stringResource(R.string.minutes, (remainingSec + 59) / 60)
                    } else if (remainingSec > 0) {
                        stringResource(R.string.minutes, 1)
                    } else ""
                    val cardShape = RoundedCornerShape(18.dp)
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                            .clip(cardShape)
                            .background(colors.accent.copy(alpha = .13f))
                            .border(0.75.dp, colors.accent.copy(alpha = .28f), cardShape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                if (isResumeActive) model.toggle()
                                else model.playPodcastEpisode(episodes.ifEmpty { listOf(resumeTrack) }, resumeTrack)
                            }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    stringResource(R.string.podcasts_continue).uppercase(),
                                    color = accentText(colors.accent, lerp(colors.container, colors.accent, .2f), colors.ink),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 0.9.sp
                                    ),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    resumeItem.title,
                                    color = colors.ink,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                Modifier.size(40.dp).clip(CircleShape).background(colors.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (isResumePlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    stringResource(if (isResumePlaying) R.string.pause else R.string.play),
                                    Modifier.size(20.dp),
                                    colors.onAccent
                                )
                            }
                        }
                        Box(
                            Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                                .background(colors.ink.copy(alpha = .14f))
                        ) {
                            Box(
                                Modifier.fillMaxHeight()
                                    .fillMaxWidth(resumeItem.fraction.coerceIn(0.04f, 1f))
                                    .clip(CircleShape)
                                    .background(colors.accent)
                            )
                        }
                        if (remainingLabel.isNotBlank()) {
                            Text(
                                remainingLabel,
                                color = colors.ink.copy(alpha = .72f),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }
            }
        }
        item("episodes-title") { SectionTitle(stringResource(R.string.podcasts_episodes), colors) }
        if (loading && episodes.isEmpty()) {
            item("episodes-shimmer") { PodcastListShimmer(colors) }
        } else if (episodes.isEmpty()) {
            item("episodes-empty") {
                ContentNotice(
                    stringResource(R.string.nav_podcasts),
                    stringResource(R.string.podcasts_no_episodes),
                    colors = colors
                )
            }
        } else {
            items(episodes, key = { "show-ep-${it.id}" }) { ep ->
                val isActive = activeTrackId == ep.id
                ShowEpisodeRow(
                    episode = ep,
                    showName = rawTitle,
                    showArtworkUrl = displayShow.artworkUrl,
                    colors = colors,
                    isActive = isActive,
                    isPlaying = isActive && playback.playing,
                    progress = progressByTrack[ep.id]?.fraction,
                    onPlay = {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        if (isActive) model.toggle() else model.playPodcastEpisode(episodes, ep)
                    },
                    onMenu = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuEpisode = ep
                    }
                )
            }
            if (cursor != null) {
                item("episodes-more") {
                    LaunchedEffect(cursor, loading) {
                        if (!loading) {
                            loading = true
                            pageTrigger++
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = colors.accent,
                            strokeWidth = 2.2.dp
                        )
                    }
                }
            }
        }
    }
}

private val episodeTitleSeparator = Regex("""\s+[-–—|]\s+|\s*\|\s*""")

/**
 * Removes the trailing show-name and number suffix that podcast feeds append to episode titles,
 * such as " - Podpah #1117", "| Podpah #1117" or "– Podpah Podcast #12". Returns the title unchanged
 * when no such suffix exists or when stripping would leave it empty.
 */
internal fun cleanEpisodeTitle(title: String, showName: String): String {
    val last = episodeTitleSeparator.findAll(title).lastOrNull() ?: return title
    val head = title.substring(0, last.range.first).trimEnd()
    val tail = title.substring(last.range.last + 1).trim().lowercase()
    if (head.isBlank() || tail.isBlank()) return title
    val names = listOf(showName.trim(), showName.trim().substringBefore(' '))
        .filter { it.length >= 3 }.distinct().joinToString("|") { Regex.escape(it.lowercase()) }
    val number = """(?:(?:#|ep\.?|epis[oó]dio)\s*)?\d{1,5}"""
    val suffix = if (names.isEmpty()) Regex("^$number$")
    else Regex("^(?:(?:$names)(?:\\s+(?:podcast|tv|show))?(?:\\s*$number)?|$number)$")
    return if (suffix.matches(tail)) head else title
}

@Composable
private fun ShowEpisodeRow(
    episode: Track,
    showName: String,
    showArtworkUrl: String?,
    colors: Tones,
    isActive: Boolean,
    isPlaying: Boolean,
    progress: Float?,
    onPlay: () -> Unit,
    onMenu: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    val number = remember(episode.title) { episodeNumber(episode.title) }
    val cleanTitle = remember(episode.title, showName) { cleanEpisodeTitle(episode.title, showName).displayCase() }
    val ownArtwork = episode.record.artworkUrl?.takeIf { it != showArtworkUrl }
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 8.dp)
            .tactilePress(interaction, .985f)
            .clip(shape)
            .background(if (isActive) colors.highlight else Color.Transparent)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClickLabel = stringResource(if (isActive && isPlaying) R.string.pause else R.string.play),
                onLongClickLabel = stringResource(R.string.options_for, cleanTitle),
                onLongClick = onMenu,
                onClick = onPlay
            )
            .padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Fixed slot keeps titles aligned whether the row has a number, its own artwork or neither.
        Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
            if (number != null) {
                Text(
                    "#$number",
                    Modifier.clip(RoundedCornerShape(8.dp))
                        .background(colors.ink.copy(alpha = .08f))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    color = if (isActive) colors.accent else colors.ink.copy(alpha = .78f),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            } else if (ownArtwork != null) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(RadiusTokens.thumb))) {
                    PlaybackArtwork(
                        ArtKey.Focus,
                        Modifier.fillMaxSize().clearAndSetSemantics {},
                        RadiusTokens.thumb,
                        colors,
                        ownArtwork
                    )
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                cleanTitle,
                color = if (isActive) colors.accent else colors.ink,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (episode.seconds > 0) {
                Text(
                    episode.durationLabel,
                    color = colors.ink.copy(alpha = .68f),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
            }
            if (progress != null && progress > 0.01f) {
                Box(
                    Modifier.fillMaxWidth().height(3.dp).clip(CircleShape)
                        .background(colors.ink.copy(alpha = .14f))
                ) {
                    Box(
                        Modifier.fillMaxHeight()
                            .fillMaxWidth(progress.coerceIn(0.03f, 1f))
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                }
            }
        }
        Glyph(StrokeIcons.MoreVertical, stringResource(R.string.options_for, cleanTitle), colors.strokeInk, onMenu)
        IconButton(onClick = onPlay, modifier = Modifier.size(48.dp)) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(colors.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isActive && isPlaying) StrokeIcons.Pause else StrokeIcons.Play,
                    stringResource(if (isActive && isPlaying) R.string.pause else R.string.play),
                    Modifier.size(22.dp),
                    colors.onAccent
                )
            }
        }
    }
}

@Composable
private fun PodcastSpotlightCard(
    item: PodcastProgress,
    isPlaying: Boolean,
    onToggle: () -> Unit,
    onSummary: () -> Unit
) {
    val cardTones = tones(Record(item.showId, item.showName, item.creator, "Podcast", ArtKey.Focus, item.artworkUrl))
    val shape = RoundedCornerShape(RadiusTokens.compactCard)
    val remainingSec = ((1f - item.fraction) * item.durationSeconds).toInt().coerceAtLeast(0)
    val percent = (item.fraction * 100).toInt()
    val remainingLabel = when {
        item.durationSeconds <= 0 -> stringResource(R.string.podcasts_percent_listened, percent)
        else -> stringResource(
            R.string.podcasts_remaining_listened,
            when {
                remainingSec >= 3600 -> stringResource(R.string.duration_hours_minutes, remainingSec / 3600, (remainingSec % 3600) / 60)
                remainingSec >= 60 -> stringResource(R.string.minutes, remainingSec / 60)
                else -> stringResource(R.string.duration_seconds, remainingSec)
            },
            percent
        )
    }
    val episodeNo = remember(item.title) { episodeNumber(item.title) }
    val showLine = if (episodeNo != null) stringResource(R.string.podcasts_show_episode, item.showName, episodeNo) else item.showName
    val artShape = RoundedCornerShape(RadiusTokens.card)
    val cardBase = lerp(cardTones.container, cardTones.accent, .22f)
    // Real backgrounds under the accent text: the card with its corner glow, and the chip tint over the card.
    val eyebrowColor = accentText(cardTones.accent, lerp(cardTones.container, cardTones.accent, .4f), cardTones.ink)
    val chipColor = accentText(cardTones.accent, lerp(cardBase, cardTones.accent, .18f), cardTones.ink)
    Column(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(cardBase, cardTones.surface)))
            .drawBehind {
                val glow = 60.dp.toPx()
                val corner = Offset(size.width, 0f)
                drawCircle(
                    Brush.radialGradient(listOf(cardTones.accent.copy(alpha = .36f), Color.Transparent), corner, glow),
                    glow,
                    corner
                )
            }
            .border(0.75.dp, cardTones.ink.copy(alpha = .1f), shape)
            .padding(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(72.dp).clip(artShape).border(0.75.dp, cardTones.ink.copy(alpha = .14f), artShape)) {
                PlaybackArtwork(
                    ArtKey.Focus,
                    Modifier.fillMaxSize().clearAndSetSemantics {},
                    RadiusTokens.card,
                    FloatingTokens.missingArtwork,
                    item.artworkUrl
                )
                PodcastArtTag(stringResource(R.string.podcasts_spotlight_tag), Modifier.align(Alignment.TopStart).padding(4.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    showLine,
                    color = eyebrowColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.title,
                    color = cardTones.ink,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    remainingLabel,
                    color = cardTones.ink.copy(alpha = .72f),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            Modifier.padding(top = 14.dp).fillMaxWidth().height(3.dp).clip(CircleShape)
                .background(cardTones.ink.copy(alpha = .16f))
        ) {
            Box(
                Modifier.fillMaxHeight()
                    .fillMaxWidth(item.fraction.coerceIn(0.04f, 1f))
                    .clip(CircleShape)
                    .background(cardTones.accent)
            )
        }
        Row(
            Modifier.padding(top = 12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val playLabel = stringResource(if (isPlaying) R.string.pause else R.string.podcasts_resume)
            Row(
                Modifier.clip(CircleShape)
                    .background(cardTones.ink)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    null,
                    Modifier.size(16.dp),
                    readableOn(cardTones.ink)
                )
                Text(
                    playLabel,
                    color = readableOn(cardTones.ink),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Row(
                Modifier.clip(CircleShape)
                    .background(cardTones.accent.copy(alpha = .18f))
                    .border(0.75.dp, cardTones.accent.copy(alpha = .35f), CircleShape)
                    .clickable(role = Role.Button, onClick = onSummary)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, null, Modifier.size(13.dp), chipColor)
                Text(
                    stringResource(R.string.podcasts_gemini_summary),
                    color = chipColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PodcastEpisodeRow(
    episode: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(RadiusTokens.card)
    val artShape = RoundedCornerShape(RadiusTokens.thumb)
    val number = remember(episode.title) { episodeNumber(episode.title) }
    val accent = LocalScreenAccent.current
    Row(
        Modifier.fillMaxWidth()
            .tactilePress(interaction, .98f)
            .clip(shape)
            .background(if (isActive) Neutral.highlight else Neutral.container)
            .border(0.75.dp, Neutral.ink.copy(alpha = .08f), shape)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(56.dp).clip(artShape).border(0.75.dp, Neutral.ink.copy(alpha = .08f), artShape)) {
            PlaybackArtwork(
                ArtKey.Focus,
                Modifier.fillMaxSize().clearAndSetSemantics {},
                RadiusTokens.thumb,
                FloatingTokens.missingArtwork,
                episode.record.artworkUrl
            )
            if (number != null) {
                PodcastArtTag(number.toString(), Modifier.align(Alignment.TopStart).padding(3.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                episode.title,
                color = if (isActive) accent else Neutral.ink,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOf(episode.artistLabel, episode.durationLabel).filter { it.isNotBlank() && it != "—" }.joinToString(" · "),
                color = NeutralMuted,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val playing = isActive && isPlaying
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(if (isActive) accent else Neutral.ink.copy(alpha = .08f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (playing) StrokeIcons.Pause else StrokeIcons.Play,
                stringResource(if (playing) R.string.pause else R.string.play),
                Modifier.size(18.dp),
                if (isActive) readableOn(accent) else Neutral.ink
            )
        }
    }
}

@Composable
private fun PodcastShowCard(show: Record, width: Dp = 148.dp, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier.width(width)
            .tactilePress(interaction, .96f)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .clip(RoundedCornerShape(RadiusTokens.card))
                .border(0.75.dp, Neutral.ink.copy(alpha = .08f), RoundedCornerShape(RadiusTokens.card))
        ) {
            PlaybackArtwork(
                ArtKey.Focus,
                Modifier.fillMaxSize().clearAndSetSemantics {},
                RadiusTokens.card,
                FloatingTokens.missingArtwork,
                show.artworkUrl
            )
        }
        Text(
            show.name.ifBlank { show.artist }.displayCase(),
            color = Neutral.ink,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // Always one line (blank when the author is missing) so every card has the same height.
        Text(
            show.artist.takeIf { it.isNotBlank() && it != show.name }?.displayCase().orEmpty().ifEmpty { " " },
            color = NeutralMuted,
            style = MaterialTheme.typography.bodySmall,
            minLines = 1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PodcastShowGridCard(show: Record, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier.fillMaxWidth()
            .tactilePress(interaction, .96f)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PlaybackArtwork(
            ArtKey.Focus,
            Modifier.fillMaxWidth().aspectRatio(1f).clearAndSetSemantics {},
            RadiusTokens.card,
            FloatingTokens.missingArtwork,
            show.artworkUrl
        )
        Text(
            show.name.ifBlank { show.artist }.displayCase(),
            color = Neutral.ink,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (show.artist.isNotBlank() && show.artist != show.name) {
            Text(
                show.artist.displayCase(),
                color = NeutralMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PodcastShowCardPlaceholder() {
    Column(Modifier.width(FeaturedShowWidth), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ShimmerBox(Modifier.fillMaxWidth().aspectRatio(1f), shape = RoundedCornerShape(RadiusTokens.card))
        Box(contentAlignment = Alignment.CenterStart) {
            Text(" ", style = MaterialTheme.typography.titleSmall, minLines = 2, maxLines = 2)
            ShimmerBox(Modifier.fillMaxWidth(.8f).height(14.dp), shape = RoundedCornerShape(7.dp))
        }
        Box(contentAlignment = Alignment.CenterStart) {
            Text(" ", style = MaterialTheme.typography.bodySmall, maxLines = 1)
            ShimmerBox(Modifier.fillMaxWidth(.5f).height(12.dp), shape = RoundedCornerShape(6.dp))
        }
    }
}

@Composable
private fun PodcastGridShimmer() {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShimmerBox(Modifier.fillMaxWidth().aspectRatio(1f), shape = RoundedCornerShape(RadiusTokens.card))
                        ShimmerBox(Modifier.fillMaxWidth(.8f).height(14.dp), shape = RoundedCornerShape(7.dp))
                        ShimmerBox(Modifier.fillMaxWidth(.5f).height(12.dp), shape = RoundedCornerShape(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PodcastListShimmer(colors: Tones = Neutral) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(4) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShimmerBox(Modifier.size(52.dp), colors, RoundedCornerShape(RadiusTokens.thumb))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShimmerBox(Modifier.fillMaxWidth(.65f).height(14.dp), colors, RoundedCornerShape(7.dp))
                    ShimmerBox(Modifier.fillMaxWidth(.40f).height(12.dp), colors, RoundedCornerShape(6.dp))
                }
            }
        }
    }
}
