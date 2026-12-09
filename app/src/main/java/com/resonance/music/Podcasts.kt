package com.resonance.music

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
    val inProgress by model.podcastStore.inProgress.collectAsStateWithLifecycle()
    val followedShows by model.podcastStore.followedShows.collectAsStateWithLifecycle()
    val signedIn = model.ytmSession?.signedIn?.collectAsStateWithLifecycle()?.value == true

    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("trending") }
    val feed by model.podcastsFeed.collectAsStateWithLifecycle()
    val accountShows by model.accountPodcasts.collectAsStateWithLifecycle()
    var categoryShows by remember { mutableStateOf<List<Record>>(emptyList()) }
    var searchResults by remember { mutableStateOf<List<Record>>(emptyList()) }
    var loading by remember { mutableStateOf(feed.shelves.isEmpty()) }
    var categoryLoading by remember { mutableStateOf(false) }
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

    LaunchedEffect(selectedCategory) {
        val term = podcastCategories.firstOrNull { it.key == selectedCategory }?.query.orEmpty()
        if (term.isBlank()) {
            categoryShows = emptyList()
            categoryLoading = false
            return@LaunchedEffect
        }
        val yt = model.youtube ?: return@LaunchedEffect
        categoryLoading = true
        categoryShows = yt.searchPodcasts(term)
        categoryLoading = false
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
    val activeTrackId = if (playback.hasStarted) playback.track.id else null

    // Hero editorial items (matching Home's "Novidades para você" snapping feature carousel)
    val heroItems = remember(feed) {
        feed.shelves.firstOrNull()?.items.orEmpty().take(8)
    }
    val remainingShelves = remember(feed, heroItems) {
        if (heroItems.isNotEmpty() && feed.shelves.size > 1) feed.shelves.drop(1)
        else if (heroItems.isNotEmpty()) emptyList()
        else feed.shelves
    }

    var showSearch by rememberSaveable { mutableStateOf(false) }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            if (refreshing) return@PullToRefreshBox
            val yt = model.youtube ?: return@PullToRefreshBox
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
            contentPadding = edge.padding(bottom = edge.bottom + 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item("podcasts-header") {
                StudioScreenHeader(
                    eyebrow = stringResource(R.string.studio_eyebrow_podcasts),
                    title = stringResource(R.string.nav_podcasts)
                ) {
                    Glyph(
                        if (showSearch || query.isNotEmpty()) Icons.Default.Close else Icons.Default.Search,
                        stringResource(if (showSearch || query.isNotEmpty()) R.string.clear_search else R.string.nav_search),
                        if (showSearch || query.isNotEmpty()) Neutral.accent else Neutral.ink
                    ) {
                        if (showSearch || query.isNotEmpty()) {
                            query = ""
                            showSearch = false
                            focusManager.clearFocus()
                        } else {
                            showSearch = true
                        }
                    }
                }
            }

            item("podcasts-search") {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showSearch || query.isNotEmpty(),
                    enter = if (MotionSystem.reducedMotion()) androidx.compose.animation.fadeIn(androidx.compose.animation.core.snap())
                        else androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(MotionSystem.state)) +
                            androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(MotionSystem.state)),
                    exit = if (MotionSystem.reducedMotion()) androidx.compose.animation.fadeOut(androidx.compose.animation.core.snap())
                        else androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(MotionSystem.feedback)) +
                            androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(MotionSystem.feedback))
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        placeholder = {
                            Text(
                                stringResource(R.string.podcasts_search_hint),
                                color = NeutralMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = NeutralMuted) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Clear, stringResource(R.string.clear_search), tint = NeutralMuted)
                                }
                            }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        shape = RoundedCornerShape(RadiusTokens.pill),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Neutral.container,
                            unfocusedContainerColor = Neutral.container,
                            focusedBorderColor = Neutral.accent.copy(alpha = .5f),
                            unfocusedBorderColor = Neutral.ink.copy(alpha = .08f),
                            focusedTextColor = Neutral.ink,
                            unfocusedTextColor = Neutral.ink
                        )
                    )
                }
            }

            if (query.trim().length >= 2) {
                item("podcasts-search-title") { SectionTitle(stringResource(R.string.podcasts_results)) }
                if (searchLoading && searchResults.isEmpty()) {
                    item("podcasts-search-shimmer") { PodcastGridShimmer() }
                } else if (searchResults.isEmpty()) {
                    item("podcasts-search-empty") {
                        Text(
                            stringResource(R.string.podcasts_empty_search),
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = NeutralMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    items(searchResults.chunked(2), key = { row -> "pod-search-row-${row.joinToString { it.id }}" }) { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { show ->
                                Box(Modifier.weight(1f)) {
                                    PodcastShowGridCard(show) {
                                        model.remoteRecords[show.id] = show
                                        open("ytm-podcast/${show.id}")
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                // Continuar ouvindo: largura total quando houver apenas 1 episódio, carrossel horizontal quando 2+
                if (inProgress.isNotEmpty()) {
                    item("podcasts-continue-title") { SectionTitle(stringResource(R.string.podcasts_continue)) }
                    if (inProgress.size == 1) {
                        val single = inProgress.first()
                        item("podcasts-continue-single") {
                            val track = remember(single) { single.toTrack() }
                            val isActive = activeTrackId == single.trackId
                            ContinueEpisodeCard(
                                item = single,
                                isActive = isActive,
                                isPlaying = isActive && playback.playing,
                                fullWidth = true,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    if (isActive) model.toggle()
                                    else model.playPodcastEpisode(listOf(track), track)
                                }
                            )
                        }
                    } else {
                        item("podcasts-continue-row") {
                            val continueState = rememberLazyListState()
                            LazyRow(
                                state = continueState,
                                flingBehavior = rememberSnapFlingBehavior(continueState),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(inProgress, key = { "pod-prog-${it.trackId}" }) { item ->
                                    val track = remember(item) { item.toTrack() }
                                    val isActive = activeTrackId == item.trackId
                                    ContinueEpisodeCard(
                                        item = item,
                                        isActive = isActive,
                                        isPlaying = isActive && playback.playing,
                                        fullWidth = false,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            if (isActive) model.toggle()
                                            else model.playPodcastEpisode(listOf(track), track)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (myShows.isNotEmpty()) {
                    item("podcasts-followed-title") { SectionTitle(stringResource(R.string.podcasts_your_shows)) }
                    item("podcasts-followed-row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(myShows, key = { "pod-mine-${it.id}" }) { show ->
                                PodcastShowCard(show) {
                                    model.remoteRecords[show.id] = show
                                    open("ytm-podcast/${show.id}")
                                }
                            }
                        }
                    }
                }

                item("podcasts-categories") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(podcastCategories, key = { it.key }) { cat ->
                            val selected = selectedCategory == cat.key
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    selectedCategory = cat.key
                                },
                                label = {
                                    Text(
                                        stringResource(cat.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(RadiusTokens.pill),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Neutral.container,
                                    labelColor = Neutral.ink.copy(alpha = .82f),
                                    selectedContainerColor = Neutral.selected,
                                    selectedLabelColor = Neutral.accent
                                )
                            )
                        }
                    }
                }

                if (selectedCategory != "trending") {
                    val catObj = podcastCategories.firstOrNull { it.key == selectedCategory }
                    item("podcasts-cat-title") { SectionTitle(stringResource(catObj?.labelRes ?: R.string.podcast_cat_trending)) }
                    if (categoryLoading && categoryShows.isEmpty()) {
                        item("podcasts-cat-shimmer") { PodcastGridShimmer() }
                    } else if (categoryShows.isEmpty()) {
                        item("podcasts-cat-empty") {
                            Text(
                                stringResource(R.string.podcasts_empty_feed),
                                Modifier.padding(horizontal = 16.dp),
                                color = NeutralMuted,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        items(categoryShows.chunked(2), key = { row -> "pod-cat-row-${row.joinToString { it.id }}" }) { row ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                row.forEach { show ->
                                    Box(Modifier.weight(1f)) {
                                        PodcastShowGridCard(show) {
                                            model.remoteRecords[show.id] = show
                                            open("ytm-podcast/${show.id}")
                                        }
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else if (loading && feed.shelves.isEmpty()) {
                    item("podcasts-feed-shimmer") { PodcastGridShimmer() }
                } else if (feed.shelves.isEmpty()) {
                    item("podcasts-feed-empty") {
                        Text(
                            stringResource(R.string.podcasts_empty_feed),
                            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            color = NeutralMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    if (heroItems.isNotEmpty()) {
                        val rawHeroTitle = feed.shelves.firstOrNull()?.title?.takeIf(String::isNotBlank)
                        item("podcasts-hero-title") {
                            SectionTitle(rawHeroTitle ?: stringResource(R.string.podcast_cat_trending))
                        }
                        item("podcasts-hero-carousel") {
                            val heroState = rememberLazyListState()
                            LazyRow(
                                state = heroState,
                                flingBehavior = rememberSnapFlingBehavior(heroState),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(heroItems, key = { "pod-hero-${it.id}" }) { item ->
                                    when (item) {
                                        is RemoteHomeItem.Song -> {
                                            val ep = item.track.copy(isPodcast = true)
                                            val isActive = activeTrackId == ep.id
                                            EditorialFeatureCard(
                                                eyebrow = stringResource(R.string.nav_podcasts).uppercase(),
                                                title = ep.title,
                                                subtitle = ep.artistLabel.ifBlank { ep.record.name },
                                                artworkUrl = ep.record.artworkUrl,
                                                record = ep.record,
                                                isActive = isActive,
                                                isPlaying = isActive && playback.playing,
                                                onCardClick = {
                                                    if (isActive) model.toggle()
                                                    else model.playPodcastEpisode(listOf(ep), ep)
                                                },
                                                onPlayClick = {
                                                    if (isActive) model.toggle()
                                                    else model.playPodcastEpisode(listOf(ep), ep)
                                                }
                                            )
                                        }
                                        is RemoteHomeItem.Playlist -> EditorialFeatureCard(
                                            eyebrow = stringResource(R.string.nav_podcasts).uppercase(),
                                            title = item.record.name,
                                            subtitle = item.record.artist,
                                            artworkUrl = item.record.artworkUrl,
                                            record = item.record,
                                            onCardClick = {
                                                model.remoteRecords[item.record.id] = item.record
                                                open("ytm-podcast/${item.record.id}")
                                            },
                                            onPlayClick = {
                                                model.remoteRecords[item.record.id] = item.record
                                                open("ytm-podcast/${item.record.id}")
                                            }
                                        )
                                        is RemoteHomeItem.Album -> EditorialFeatureCard(
                                            eyebrow = stringResource(R.string.nav_podcasts).uppercase(),
                                            title = item.record.name,
                                            subtitle = item.record.artist,
                                            artworkUrl = item.record.artworkUrl,
                                            record = item.record,
                                            onCardClick = {
                                                model.remoteRecords[item.record.id] = item.record
                                                open("ytm-podcast/${item.record.id}")
                                            },
                                            onPlayClick = {
                                                model.remoteRecords[item.record.id] = item.record
                                                open("ytm-podcast/${item.record.id}")
                                            }
                                        )
                                        is RemoteHomeItem.Artist -> EditorialFeatureCard(
                                            eyebrow = stringResource(R.string.nav_podcasts).uppercase(),
                                            title = item.record.artist,
                                            subtitle = item.record.genre,
                                            artworkUrl = item.record.artworkUrl,
                                            record = item.record,
                                            onCardClick = {
                                                model.remoteRecords[item.record.id] = item.record
                                                open("ytm-artist/${item.record.id}")
                                            },
                                            onPlayClick = {
                                                model.remoteRecords[item.record.id] = item.record
                                                open("ytm-artist/${item.record.id}")
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Todas as demais prateleiras em carrosséis horizontais (mesmo padrão da Home)
                    remainingShelves.forEach { shelf ->
                        if (shelf.items.isEmpty()) return@forEach
                        item("pod-shelf-title-${shelf.title}") { SectionTitle(shelf.title) }
                        item("pod-shelf-row-${shelf.title}") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(shelf.items, key = { "pod-item-${shelf.title}-${it.id}" }) { item ->
                                    when (item) {
                                        is RemoteHomeItem.Playlist -> PodcastShowCard(item.record) {
                                            model.remoteRecords[item.record.id] = item.record
                                            open("ytm-podcast/${item.record.id}")
                                        }
                                        is RemoteHomeItem.Album -> PodcastShowCard(item.record) {
                                            model.remoteRecords[item.record.id] = item.record
                                            open("ytm-podcast/${item.record.id}")
                                        }
                                        is RemoteHomeItem.Song -> {
                                            val ep = item.track.copy(isPodcast = true)
                                            val isActive = activeTrackId == ep.id
                                            PodcastEpisodeCard(ep, isActive, isActive && playback.playing) {
                                                if (isActive) model.toggle()
                                                else model.playPodcastEpisode(listOf(ep), ep)
                                            }
                                        }
                                        is RemoteHomeItem.Artist -> PodcastShowCard(
                                            item.record.copy(name = item.record.artist)
                                        ) {
                                            model.remoteRecords[item.record.id] = item.record
                                            open("ytm-artist/${item.record.id}")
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
    val title = displayShow.name.ifBlank { stringResource(R.string.nav_podcasts) }
    val metadata = if (episodes.isNotEmpty()) {
        pluralStringResource(R.plurals.track_count, episodes.size, episodes.size)
    } else ""

    EditorialDetail(
        title = title,
        kind = DetailKind.Playlist,
        colors = colors,
        back = back,
        hero = { anchor ->
            EditorialHero(
                kind = DetailKind.Playlist,
                title = title,
                colors = colors,
                titleModifier = anchor,
                subtitle = displayShow.artist,
                metadata = metadata,
                eyebrow = stringResource(R.string.nav_podcasts).uppercase(),
                hasArtwork = displayShow.artworkUrl != null
            ) { mod, radius ->
                PlaybackArtwork(
                    ArtKey.Focus.takeIf { displayShow.artworkUrl != null },
                    mod,
                    radius.dp,
                    colors,
                    displayShow.artworkUrl
                )
            }
        }
    ) {
        item("actions") {
            Box(Modifier.padding(horizontal = 16.dp)) {
                MusicActionGroup(
                    colors = colors,
                    saved = followed,
                    play = {
                        val first = episodes.firstOrNull() ?: return@MusicActionGroup
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        model.playPodcastEpisode(episodes, first)
                    },
                    save = {
                        haptics.performHapticFeedback(
                            if (followed) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
                        )
                        model.podcastStore.toggleFollow(displayShow)
                    },
                    shuffle = {
                        val shuffled = episodes.shuffled()
                        val first = shuffled.firstOrNull() ?: return@MusicActionGroup
                        model.playPodcastEpisode(shuffled, first)
                    },
                    primaryLabel = stringResource(R.string.podcasts_play_latest),
                    primaryIcon = Icons.Default.PlayArrow,
                    more = null
                )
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
            itemsIndexed(episodes, key = { _, ep -> "show-ep-${ep.id}" }) { index, ep ->
                val isActive = activeTrackId == ep.id
                val savedFrac = inProgress.firstOrNull { it.trackId == ep.id }?.fraction
                Column {
                    PlaylistTrackItem(
                        ep,
                        index + 1,
                        isActive,
                        isActive && playback.playing,
                        false,
                        null,
                        colors,
                        {
                            if (isActive) model.toggle()
                            else model.playPodcastEpisode(episodes, ep)
                        }
                    ) {
                        TrackMenu(ep, model, saved, colors, open)
                    }
                    if (savedFrac != null && savedFrac > 0.01f) {
                        Box(
                            Modifier.fillMaxWidth()
                                .padding(start = 24.dp, end = 24.dp, bottom = 6.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(colors.ink.copy(alpha = .14f))
                        ) {
                            Box(
                                Modifier.fillMaxHeight()
                                    .fillMaxWidth(savedFrac.coerceIn(0.03f, 1f))
                                    .clip(CircleShape)
                                    .background(colors.accent)
                            )
                        }
                    }
                }
            }
            if (cursor != null) {
                item("episodes-more") {
                    androidx.compose.material3.TextButton(
                        onClick = { loading = true; pageTrigger++ },
                        modifier = Modifier.padding(horizontal = 16.dp),
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = colors.accent)
                    ) {
                        Text(stringResource(R.string.mb_load_more))
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueEpisodeCard(
    item: PodcastProgress,
    isActive: Boolean,
    isPlaying: Boolean,
    fullWidth: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val cardTones = tones(Record(item.showId, item.showName, item.creator, "Podcast", ArtKey.Focus, item.artworkUrl))
    val shape = RoundedCornerShape(RadiusTokens.recap)
    val remainingSec = ((1f - item.fraction) * item.durationSeconds).toInt().coerceAtLeast(0)
    val remainingLabel = when {
        item.durationSeconds <= 0 -> "${(item.fraction * 100).toInt()}%"
        remainingSec >= 3600 -> stringResource(R.string.time_remaining, "${remainingSec / 3600}h ${(remainingSec % 3600) / 60}m")
        remainingSec >= 60 -> stringResource(R.string.time_remaining, "${remainingSec / 60} min")
        else -> stringResource(R.string.time_remaining, "${remainingSec}s")
    }
    val sizeMod = if (fullWidth) Modifier.fillMaxWidth().padding(horizontal = 16.dp) else Modifier.width(268.dp)
    Column(
        sizeMod
            .tactilePress(interaction, .97f)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(lerp(Neutral.container, cardTones.container, .55f), Neutral.container)
                )
            )
            .border(
                1.dp,
                if (isActive) cardTones.accent.copy(alpha = .6f) else cardTones.accent.copy(alpha = .2f),
                shape
            )
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlaybackArtwork(
                ArtKey.Focus,
                Modifier.size(if (fullWidth) 64.dp else 54.dp),
                RadiusTokens.card,
                FloatingTokens.missingArtwork,
                item.artworkUrl
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.showName,
                    color = cardTones.accent,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.title,
                    color = Neutral.ink,
                    style = if (fullWidth) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (fullWidth) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(cardTones.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        stringResource(if (isPlaying) R.string.pause else R.string.play),
                        Modifier.size(22.dp),
                        readableOn(cardTones.accent)
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    remainingLabel,
                    color = NeutralMuted,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontFeatureSettings = "tnum"
                    )
                )
                if (isActive && !fullWidth) Equalizer(isPlaying, cardTones.accent)
            }
            Box(
                Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                    .background(Neutral.ink.copy(alpha = .14f))
            ) {
                Box(
                    Modifier.fillMaxHeight()
                        .fillMaxWidth(item.fraction.coerceIn(0.04f, 1f))
                        .clip(CircleShape)
                        .background(cardTones.accent)
                )
            }
        }
    }
}

@Composable
private fun PodcastShowCard(show: Record, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier.width(142.dp)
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
            show.name.ifBlank { show.artist },
            color = Neutral.ink,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (show.artist.isNotBlank() && show.artist != show.name) {
            Text(
                show.artist,
                color = NeutralMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
            show.name.ifBlank { show.artist },
            color = Neutral.ink,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (show.artist.isNotBlank() && show.artist != show.name) {
            Text(
                show.artist,
                color = NeutralMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PodcastEpisodeCard(
    episode: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier.width(156.dp)
            .tactilePress(interaction, .96f)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .clip(RoundedCornerShape(RadiusTokens.card))
                .then(
                    if (isActive) Modifier.border(1.5.dp, Neutral.accent.copy(alpha = .8f), RoundedCornerShape(RadiusTokens.card))
                    else Modifier
                )
        ) {
            PlaybackArtwork(
                ArtKey.Focus,
                Modifier.fillMaxSize().clearAndSetSemantics {},
                RadiusTokens.card,
                FloatingTokens.missingArtwork,
                episode.record.artworkUrl
            )
            if (isActive) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = .65f))
                        .padding(horizontal = 7.dp, vertical = 5.dp)
                ) {
                    Equalizer(isPlaying, Color.White)
                }
            }
        }
        Text(
            episode.title,
            color = if (isActive) Neutral.accent else Neutral.ink,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            listOf(episode.artistLabel, episode.durationLabel).filter { it.isNotBlank() && it != "—" }.joinToString(" · "),
            color = NeutralMuted,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
