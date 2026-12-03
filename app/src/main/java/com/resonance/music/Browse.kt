package com.resonance.music

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun Home(open: (String) -> Unit, play: (Record) -> Unit,
    sections: List<HomeSection> = listOf(HomeSection.Recent, HomeSection.Releases, HomeSection.Mixes, HomeSection.Artists),
    catalog: CatalogRepository, records: List<Record> = catalog.records, recommendations: List<Track> = emptyList(),
    playTrack: (Track) -> Unit = {}, realPlayback: Boolean = false, signedIn: Boolean? = null,
    pilot: Boolean = false, trending: CatalogResult<Record>? = null, retryTrending: () -> Unit = {},
    marketLabel: String? = null, artistNews: List<Record> = emptyList(), rhythmTracks: List<Track> = emptyList()
) {
    val realReleases = (trending as? CatalogResult.Success)?.items.orEmpty().distinctBy(Record::id)
    var mood by rememberSaveable { mutableIntStateOf(0) }
    val moods = listOf(stringResource(R.string.filter_all), stringResource(R.string.mood_relax),
        stringResource(R.string.mood_energy), stringResource(R.string.mood_focus))
    val picks = when (mood) {
        1 -> records.take(3)
        2 -> records.reversed()
        3 -> records.drop(1)
        else -> records.sortedBy { listOf("neon", "acustico", "horizonte", "mostarda").indexOf(it.id) }
    }
    val edge = LocalSurfaceContinuity.current
    val list = rememberLazyListState()
    val columns = gridColumns(windowWidthDp())
    LazyColumn(
        Modifier.fillMaxSize().scrollAwareContinuity(list), state = list,
        contentPadding = edge.padding(top = edge.top + 8.dp, bottom = edge.bottom + 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (realPlayback) item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Text(stringResource(R.string.nav_home), style = MaterialTheme.typography.titleLarge) }
                Icon(Icons.Default.NotificationsNone, null, tint = NeutralMuted)
                if (signedIn != null) {
                    Glyph(
                        if (signedIn) Icons.Default.AccountCircle else Icons.Default.PersonOutline,
                        stringResource(if (signedIn) R.string.ytm_account else R.string.ytm_sign_in),
                        Neutral.ink
                    ) { open(if (signedIn) "settings" else "ytm-login") }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.home_overline), color = Neutral.accent,
                        style = MaterialTheme.typography.labelMedium, letterSpacing = 1.sp)
                    Text(stringResource(R.string.greeting), style = MaterialTheme.typography.headlineLarge)
                }
                if (!realPlayback || recommendations.isNotEmpty()) FilledTonalButton(
                    onClick = {
                        if (realPlayback) recommendations.randomOrNull()?.let(playTrack)
                        else picks.randomOrNull()?.let(play)
                    },
                    enabled = realPlayback || picks.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Default.Radio, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.quick_radio), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (!realPlayback) item {
            Filters(moods, moods[mood], icons = listOf(Icons.Default.MusicNote, Icons.Default.Spa,
                Icons.Default.Bolt, Icons.Default.Headphones)) { mood = moods.indexOf(it) }
        }
        sections.forEach { section -> when (section) {
            HomeSection.Recent -> {
        item {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SectionTitle(stringResource(R.string.listen_again)) }
                TextButton(onClick = { open("tab/2") }) { Text(stringResource(R.string.see_all)) }
            }
        }
        items(picks.chunked(columns), key = { row -> row.joinToString { it.id } }) { row ->
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { record ->
                    Column(Modifier.weight(1f)) {
                        Box {
                            Cover(record, Modifier.fillMaxWidth().aspectRatio(1f).clearAndSetSemantics {}
                                .clickable { open("record/${record.id}") }, sharedKey = "record-${record.id}")
                            TonalPlayButton(
                                colors = tones(record),
                                onClick = { play(record) },
                                label = stringResource(R.string.play_item, record.name),
                                modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
                            )
                        }
                        RecordCaption(record, "record/${record.id}", open)
                    }
                }
                if (row.size < columns) Spacer(Modifier.weight((columns - row.size).toFloat()))
            }
        }
            }
            HomeSection.Releases -> {
        item {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SectionTitle(when {
                        !pilot -> stringResource(R.string.trending_releases)
                        marketLabel == null -> stringResource(R.string.home_new_releases)
                        else -> stringResource(R.string.home_market_releases, marketLabel)
                    })
                }
                TextButton(onClick = { open("tab/1") }) { Text(stringResource(R.string.explore)) }
            }
        }
        if (pilot && realReleases.isEmpty()) item {
            when (trending) {
                null -> Box(Modifier.fillMaxWidth().height(164.dp), contentAlignment = Alignment.Center) {
                    LinearProgressIndicator(Modifier.width(126.dp).clearAndSetSemantics {})
                    Text(stringResource(R.string.mb_loading), Modifier.align(Alignment.BottomCenter))
                }
                CatalogResult.Empty, is CatalogResult.Success -> SourceNote(stringResource(R.string.no_results))
                CatalogResult.NotConfigured -> SourceNote(stringResource(R.string.state_unavailable))
                else -> ContentNotice(
                    stringResource(R.string.state_unavailable),
                    stringResource(if (trending == CatalogResult.Offline) R.string.home_releases_offline else R.string.home_releases_error),
                    retryTrending
                )
            }
        } else {
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (pilot) items(realReleases, key = { "mb-release-${it.id}" }) { record ->
                        val route = "mb-record/${record.id}"
                        Column(Modifier.width(126.dp)) {
                            val artwork = Modifier.fillMaxWidth().aspectRatio(1f)
                                .clearAndSetSemantics {}.clickable { open(route) }
                            if (record.artworkUrl == null) PlaybackArtwork(null, artwork, 14.dp, FloatingTokens.missingArtwork)
                            else Cover(record, artwork)
                            RecordCaption(record, route, open)
                        }
                    } else items(records.reversed().take(3), key = { "release-${it.id}" }) { record ->
                        Column(Modifier.width(126.dp)) {
                            val artwork = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp))
                                .clearAndSetSemantics {}.clickable { open("record/${record.id}") }
                            if (record.id == "neon") {
                                Image(painterResource(R.drawable.destaque_noite), null, artwork,
                                    contentScale = ContentScale.Crop)
                            } else Cover(record, artwork)
                            RecordCaption(record, "record/${record.id}", open)
                        }
                    }
                }
            }
        }
            }
            HomeSection.Mixes -> {
        item { SectionTitle(stringResource(R.string.mixes_for_you)) }
        item {
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Neutral.container).clickable { open("record/mostarda") }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(painterResource(R.drawable.destaque_foco), null,
                    Modifier.size(68.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.mix_mostarda_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.editorial_mix, stringResource(R.string.mix_mpb_soul)), color = NeutralMuted, style = MaterialTheme.typography.bodySmall)
                }
                TonalPlayButton(tones(catalog.records[1]), { play(catalog.records[1]) },
                    stringResource(R.string.play_item, stringResource(R.string.mix_mostarda_title)))
            }
        }
            }
            HomeSection.Artists -> if (records.any { it.id == "acustico" }) {
                item { SectionTitle(stringResource(R.string.artists)) }
                item { RecordRow(catalog.records[2], "artist/acustico", open,
                    stringResource(R.string.artist_with, "Folk"), catalog.records[2].artist) }
            }
            HomeSection.Tracks -> {
                if (!realPlayback || recommendations.isNotEmpty()) item {
                    SectionTitle(stringResource(if (realPlayback) R.string.listen_again else R.string.track_recommendations))
                }
                if (!realPlayback && recommendations.isEmpty()) item {
                    ContentNotice(stringResource(R.string.no_recommendations), stringResource(R.string.no_recommendations_hint))
                }
                items(recommendations, key = { "home-${it.id}" }) { track ->
                    SearchTrackItem(track, false, false, false, Neutral, { playTrack(track) }) {}
                }
            }
            HomeSection.ForYou -> {
                item {
                    Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SectionTitle(stringResource(R.string.home_for_you)) }
                        TextButton(onClick = { open("settings") }) {
                            Text(stringResource(R.string.home_rhythms_setting), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (artistNews.isNotEmpty()) item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(artistNews.distinctBy(Record::id), key = Record::id) { record ->
                            Column(Modifier.width(126.dp)) {
                                val route = "mb-record/${record.id}"
                                PlaybackArtwork(record.art.takeIf { record.artworkUrl != null },
                                    Modifier.fillMaxWidth().aspectRatio(1f).clickable { open(route) },
                                    14.dp, FloatingTokens.missingArtwork, record.artworkUrl)
                                RecordCaption(record, route, open)
                            }
                        }
                    }
                }
                items(rhythmTracks, key = { "home-rhythm-${it.id}" }) { track ->
                    SearchTrackItem(track, false, false, false, Neutral, { playTrack(track) }) {}
                }
            }
            HomeSection.Genres -> item {
                SectionTitle(stringResource(R.string.genres_moods))
                Filters(records.map { it.genre }.distinct(), "", onChange = { genre ->
                    records.firstOrNull { it.genre == genre }?.let { open("record/${it.id}") }
                })
            }
        } }

    }
}

@Composable
internal fun ScreenTitle(title: String) {
    Text(title, Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp),
        style = MaterialTheme.typography.headlineSmall)
}

@Composable
internal fun SectionTitle(title: String, colors: Tones = Neutral) {
    Text(title, Modifier.padding(horizontal = 16.dp), color = colors.ink, style = MaterialTheme.typography.titleLarge)
}

@Composable
internal fun Filters(labels: List<String>, selected: String, tones: Tones = Neutral,
    icons: List<androidx.compose.ui.graphics.vector.ImageVector> = emptyList(), onChange: (String) -> Unit
) {
    val selectedTone = lerp(tones.container, tones.accent, .18f)
    val labelTone = if (contrast(tones.ink, selectedTone) >= 4.5f) tones.ink else tones.onAccent
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(labels, key = { _, title -> title }) { index, title ->
            val icon = icons.getOrNull(index)
            FilterChip(
                selected = title == selected,
                onClick = { onChange(title) },
                leadingIcon = icon?.let { { Icon(it, null, Modifier.size(16.dp)) } },
                label = { Text(title, style = MaterialTheme.typography.labelMedium) },
                shapes = FilterChipDefaults.shapes(
                    shape = RoundedCornerShape(12.dp),
                    selectedShape = CircleShape,
                    pressedShape = RoundedCornerShape(8.dp)
                ),
                colors = FilterChipDefaults.filterChipColors(
                    labelColor = tones.ink,
                    selectedContainerColor = selectedTone,
                    selectedLabelColor = labelTone
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = title == selected,
                    borderColor = tones.ink.copy(alpha = .25f)
                )
            )
        }
    }
}

@Composable
private fun RecordCaption(record: Record, route: String, open: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().clickable { open(route) }.padding(vertical = 4.dp)) {
        Text(record.name.ifBlank { stringResource(R.string.home_release_untitled) },
            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(record.artist.ifBlank { stringResource(R.string.unknown_artist) },
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RecordRow(
    record: Record, route: String, open: (String) -> Unit, subtitle: String,
    title: String = record.name, artworkKey: String? = null
) {
    ListItem(
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) },
        leadingContent = { Cover(record, Modifier.size(52.dp), 9, sharedKey = artworkKey) },
        modifier = Modifier.clickable { open(route) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    ) { Text(title, style = MaterialTheme.typography.titleMedium) }
}

// Visible data-source label in Buscar: MusicBrainz attribution, loading or simulated-catalog fallback.
@Composable
private fun SourceNote(text: String) {
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun TrackMenu(
    track: Track, model: MusicModel, saved: Set<String>, colors: Tones, open: ((String) -> Unit)?,
    downloaded: Boolean? = null
) {
    var expanded by remember { mutableStateOf(false) }
    var choosePlaylist by remember { mutableStateOf(false) }
    if (choosePlaylist) AddToPlaylistDialog(track, model) { choosePlaylist = false }
    Box {
        TrackAction(Icons.Default.MoreVert, stringResource(R.string.options_for, track.title), colors.ink) { expanded = true }
        DropdownMenu(expanded, onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(18.dp), containerColor = colors.elevated) {
            val options = MenuDefaults.itemColors(textColor = colors.ink, leadingIconColor = colors.ink)
            val key = libraryKey(LibraryKind.Track, track.id)
            DropdownMenuItem(text = { Text(stringResource(if (key in saved) R.string.remove_favorite else R.string.add_favorite)) },
                leadingIcon = { Icon(Icons.Default.FavoriteBorder, null) }, colors = options,
                onClick = { model.save(key, track); expanded = false })
            if (downloaded != null && track.available) DropdownMenuItem(
                text = { Text(stringResource(if (downloaded) R.string.remove_simulated_download else R.string.simulate_download)) },
                leadingIcon = { Icon(Icons.Default.Download, null) }, colors = options,
                onClick = { model.toggleSimulatedDownload(track.id); expanded = false }
            )
            if (track.available) DropdownMenuItem(text = { Text(stringResource(R.string.add_to_queue)) },
                leadingIcon = { Icon(Icons.Default.Add, null) }, colors = options,
                onClick = { model.enqueue(track); expanded = false })
            if (track.available) DropdownMenuItem(text = { Text(stringResource(R.string.add_to_playlist)) },
                leadingIcon = { Icon(Icons.Default.PlaylistAdd, null) }, colors = options,
                onClick = { expanded = false; choosePlaylist = true })
            if (open != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.open_collection)) },
                    leadingIcon = { Icon(Icons.Default.Album, null) }, colors = options,
                    onClick = {
                        expanded = false
                        if (track.id.startsWith(YTM_PREFIX)) {
                            model.detailTracks[track.id] = track
                            open("track-detail/album/${track.id}")
                        } else open("record/${track.record.id}")
                    })
                DropdownMenuItem(text = { Text(stringResource(R.string.view_artist)) },
                    leadingIcon = { Icon(Icons.Default.Person, null) }, colors = options,
                    onClick = {
                        expanded = false
                        if (track.id.startsWith(YTM_PREFIX)) {
                            model.detailTracks[track.id] = track
                            open("track-detail/artist/${track.id}")
                        } else open("artist/${track.record.id}")
                    })
            }
        }
    }
}

private enum class SearchFilter(@StringRes val label: Int) {
    All(R.string.filter_all), Tracks(R.string.songs), Albums(R.string.albums), Artists(R.string.artists),
    Playlists(R.string.playlists);

    fun includes(category: SearchFilter) = this == All || this == category
}

@Composable
internal fun Search(model: MusicModel, playback: Playback, saved: Set<String>, open: (String) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(SearchFilter.All) }
    var focus by remember { mutableStateOf(false) }
    val inset by animateDpAsState(if (focus) 8.dp else 16.dp, MotionSystem.spatial(), label = "campo de busca")
    val focusManager = LocalFocusManager.current
    val recent by model.recent.collectAsStateWithLifecycle()
    val downloaded by model.downloaded.collectAsStateWithLifecycle()
    val suggestions = remember(input, recent, focus, model.realPlayback) {
        val term = input.trim()
        if (!focus || model.realPlayback) emptyList() else model.catalog.suggestions(term, recent, limit = 2)
    }
    LaunchedEffect(input) {
        if (input.isNotBlank()) delay(MotionSystem.state.toLong())
        else filter = SearchFilter.All
        query = input.trim()
    }
    // Debug pilot: MusicBrainz answers Buscar; null while loading, Fallback when offline, 429/503 or not configured.
    var remote by remember { mutableStateOf<RemoteSearch?>(null) }
    var loadingMore by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Debug pilot: YouTube Music songs fill the tracks section; empty when off or on any failure.
    var ytmTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    LaunchedEffect(query) {
        ytmTracks = emptyList()
        val youtube = model.youtube ?: return@LaunchedEffect
        if (query.isNotBlank()) ytmTracks = (youtube.searchTracks(query) as? CatalogResult.Success)?.items.orEmpty()
    }
    var remotePlaylists by remember { mutableStateOf<CatalogResult<Record>?>(null) }
    LaunchedEffect(query, filter) {
        remotePlaylists = null
        if (query.isNotBlank() && filter == SearchFilter.Playlists) {
            remotePlaylists = model.youtube?.searchPlaylists(query)
        }
    }
    var retryRemote by remember { mutableIntStateOf(0) }
    val artistFilter = filter == SearchFilter.Artists
    LaunchedEffect(query, artistFilter, retryRemote) {
        remote = null
        val source = model.remote ?: return@LaunchedEffect
        if (query.isNotBlank()) remote = if (artistFilter) {
            when (val result = source.searchArtists(query)) {
                is CatalogResult.Success -> RemoteSearch.Real(emptyList(), result.items, null, result.next)
                CatalogResult.Empty -> RemoteSearch.Real(emptyList(), emptyList(), null, null)
                else -> RemoteSearch.Fallback(result)
            }
        } else source.searchRemote(query)
    }
    val edge = LocalSurfaceContinuity.current
    val density = LocalDensity.current
    var headerHeight by remember { mutableIntStateOf(0) }
    val header = with(density) { headerHeight.toDp() }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(query.isNotBlank(), modifier = Modifier.fillMaxSize(), transitionSpec = {
            (fadeIn(tween(MotionSystem.state)) togetherWith fadeOut(tween(MotionSystem.feedback)))
                .using(SizeTransform(clip = false))
        }, label = "resultados") { results ->
            if (results) {
                val real = remote as? RemoteSearch.Real
                val simulated = !model.realPlayback && (model.remote == null || remote is RemoteSearch.Fallback)
                val found = remember(query, model.catalog, real, simulated, ytmTracks) {
                    when {
                        real != null -> CatalogSearch(emptyList(), real.releases, real.artists)
                        simulated -> model.catalog.results(query)
                        else -> CatalogSearch(emptyList(), emptyList(), emptyList())
                    }.let { if (ytmTracks.isNotEmpty()) it.copy(tracks = ytmTracks) else it }
                }
                val metadataOnly = stringResource(R.string.mb_metadata_only)
                val tracksShown = if (filter.includes(SearchFilter.Tracks)) found.tracks else emptyList()
                val albumsShown = if (filter.includes(SearchFilter.Albums)) found.collections.filter { it.id != "mostarda" } else emptyList()
                val playlistsShown = if (filter.includes(SearchFilter.Playlists)) found.collections.filter { it.id == "mostarda" } else emptyList()
                val artistsShown = if (filter.includes(SearchFilter.Artists)) found.artists else emptyList()
                val sectionTracks = tracksShown.isNotEmpty()
                val onOpen: (String) -> Unit = { route ->
                    model.rememberSearch(query)
                    focusManager.clearFocus()
                    open(route)
                }
                val list = rememberLazyListState()
                LazyColumn(Modifier.fillMaxSize().scrollAwareContinuity(list, elevatedHeader = header),
                    state = list, contentPadding = edge.padding(top = edge.top + header)) {
                    item("filtros de busca") {
                        val labels = SearchFilter.entries.map { stringResource(it.label) }
                        Filters(labels, labels[filter.ordinal]) { label ->
                            filter = SearchFilter.entries[labels.indexOf(label)]
                        }
                    }
                    when {
                        model.remote != null && simulated -> item("fallback") { SourceNote(stringResource(R.string.mb_fallback)) }
                        model.remote != null && remote == null -> item("carregando") {
                            LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                        }
                        remote is RemoteSearch.Fallback && (artistFilter || !sectionTracks) -> item("falha na busca") {
                            val reason = (remote as RemoteSearch.Fallback).reason
                            ContentNotice(stringResource(R.string.state_unavailable),
                                stringResource(if (reason == CatalogResult.Offline) R.string.home_releases_offline else R.string.home_releases_error),
                                retry = { retryRemote++ })
                        }
                    }
                    if (suggestions.isNotEmpty()) {
                        item { SectionTitle(stringResource(R.string.suggestions)) }
                        items(suggestions, key = { "sugestão-$it" }) { suggestion ->
                            ListItem(
                                leadingContent = { Icon(Icons.Default.Search, null) },
                                trailingContent = { Icon(Icons.Default.NorthWest, null) },
                                modifier = Modifier.clickable {
                                    input = suggestion
                                    query = suggestion
                                    model.rememberSearch(suggestion)
                                    focusManager.clearFocus()
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            ) { Text(suggestion, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                    if ((real != null || simulated) && !sectionTracks && albumsShown.isEmpty() && playlistsShown.isEmpty() && artistsShown.isEmpty()) {
                        if (filter != SearchFilter.Playlists || model.youtube == null ||
                            remotePlaylists == CatalogResult.Empty) item { SectionTitle(stringResource(R.string.no_results)) }
                    }
                    if (sectionTracks) item { SectionTitle(stringResource(R.string.songs)) }
                    items(tracksShown, key = { "faixa-${it.id}" }) { track ->
                        val active = playback.hasStarted && playback.track == track
                        val isDownloaded = track.id in downloaded
                        val rowTones = if (active) activeTrackTones(Neutral, tones(track.record)) else Neutral
                        SearchTrackItem(track, active, playback.playing, isDownloaded, rowTones, onClick = {
                            model.rememberSearch(query)
                            if (active) model.toggle()
                            else model.play(if (track.id.startsWith(YTM_PREFIX)) ytmTracks else model.catalog.tracksFor(track.record), track)
                            focusManager.clearFocus()
                        }) { TrackMenu(track, model, saved, Neutral, open, isDownloaded) }
                    }
                    if (albumsShown.isNotEmpty()) item { SectionTitle(stringResource(R.string.albums)) }
                    items(albumsShown, key = { "álbum-${it.id}" }) { record ->
                        if (real != null) RecordRow(record, "mb-record/${record.id}", { model.remoteRecords[record.id] = record; onOpen(it) },
                            stringResource(R.string.album_with, "${record.artist} · $metadataOnly"))
                        else RecordRow(record, "record/${record.id}", onOpen, stringResource(R.string.album_with, record.artist))
                    }
                    if (artistsShown.isNotEmpty()) item { SectionTitle(stringResource(R.string.artists)) }
                    items(artistsShown, key = { "artista-${it.id}" }) { record ->
                        if (real != null) RecordRow(record, "mb-artist/${record.id}", { model.remoteRecords[record.id] = record; onOpen(it) },
                            stringResource(R.string.artist_with, metadataOnly), record.artist)
                        else RecordRow(record, "artist/${record.id}", onOpen, stringResource(R.string.artist_with, record.genre), record.artist)
                    }
                    if (real != null && (real.releasesNext != null || real.artistsNext != null)) item("carregar mais") {
                        TextButton(onClick = {
                            val source = model.remote ?: return@TextButton
                            val asked = query
                            loadingMore = true
                            scope.launch {
                                val next = source.searchRemote(asked, real)
                                val current = remote as? RemoteSearch.Real
                                // A failed page keeps the shown results and cursors so the user can retry.
                                if (asked == query && current != null && next is RemoteSearch.Real) remote = RemoteSearch.Real(
                                    (current.releases + next.releases).distinctBy { it.id },
                                    (current.artists + next.artists).distinctBy { it.id },
                                    next.releasesNext, next.artistsNext
                                )
                                loadingMore = false
                            }
                        }, enabled = !loadingMore, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(stringResource(R.string.mb_load_more))
                        }
                    }
                    if (filter == SearchFilter.Playlists && model.youtube != null) {
                        val remoteItems = (remotePlaylists as? CatalogResult.Success)?.items.orEmpty()
                        when {
                            remoteItems.isNotEmpty() -> {
                                item { SectionTitle(stringResource(R.string.playlists)) }
                                items(remoteItems, key = { "ytm-playlist-${it.id}" }) { record ->
                                    RecordRow(record, "ytm-playlist/${record.id}", onOpen, record.artist)
                                }
                            }
                            remotePlaylists == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) }
                            remotePlaylists == CatalogResult.Empty -> Unit
                            else -> item { SourceNote(stringResource(R.string.state_unavailable)) }
                        }
                    }
                    if (playlistsShown.isNotEmpty()) item { SectionTitle(stringResource(R.string.playlists)) }
                    items(playlistsShown, key = { "playlist-${it.id}" }) { record ->
                        val count = model.catalog.tracksFor(record).size
                        RecordRow(record, "record/${record.id}", onOpen,
                            stringResource(R.string.playlist_with, pluralStringResource(R.plurals.track_count, count, count)))
                    }
                }
            } else {
                val list = rememberLazyListState()
                LazyColumn(Modifier.fillMaxSize().scrollAwareContinuity(list, elevatedHeader = header),
                    state = list, contentPadding = edge.padding(top = edge.top + header),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (recent.isNotEmpty()) {
                        item {
                            Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) { SectionTitle(stringResource(R.string.recent_searches)) }
                                TextButton(onClick = model::clearSearches) { Text(stringResource(R.string.clear)) }
                            }
                        }
                        items(recent) { value ->
                            val track = if (model.realPlayback) null else model.catalog.search(value).firstOrNull()
                            ListItem(
                                leadingContent = {
                                    if (track != null) TrackArtwork(track, Neutral, 36.dp)
                                    else Icon(Icons.Default.History, null)
                                },
                                supportingContent = track?.let { { Text(displayArtist(it)) } },
                                trailingContent = { Icon(Icons.Default.NorthWest, null) },
                                modifier = Modifier.clickable { input = value },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            ) { Text(value, style = MaterialTheme.typography.titleMedium) }
                        }
                    }
                    if (!model.realPlayback) item { SectionTitle(stringResource(R.string.explore_genres_moods)) }
                    val picks = if (model.realPlayback) emptyList() else listOf(3, 1, 0, 4, 2, 5)
                    items(picks.chunked(2), key = { it.first() }) { pair ->
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { index ->
                                val record = model.catalog.records[when (index) { 4 -> 0; 5 -> 3; else -> index }]
                                val colors = tones(record)
                                val label = when (index) {
                                    4 -> stringResource(R.string.mood_focus); 5 -> stringResource(R.string.mood_energy); else -> record.genre
                                }
                                val subtitle = stringResource(when (index) {
                                    0 -> R.string.genre_hint_indie
                                    1 -> R.string.genre_hint_classics
                                    2 -> R.string.genre_hint_acoustic
                                    3 -> R.string.genre_hint_club
                                    4 -> R.string.genre_hint_instrumental
                                    else -> R.string.genre_hint_rhythm
                                })
                                val tile = when (index) {
                                    1 -> colors.surface
                                    4 -> Color(0xFFBCD7E9)
                                    5 -> Color(0xFF3C304D)
                                    else -> colors.accent
                                }
                                Box(
                                    Modifier.weight(1f).heightIn(min = 100.dp).clip(RoundedCornerShape(14.dp))
                                        .background(tile)
                                        .clickable { input = record.genre }
                                ) {
                                    val ink = if (contrast(Color.Black, tile) >= contrast(Color.White, tile)) Neutral.surface else Color.White
                                    if (index >= 4) {
                                        Image(painterResource(if (index == 4) R.drawable.destaque_foco else R.drawable.destaque_noite),
                                            null, Modifier.align(Alignment.BottomEnd).padding(5.dp).size(48.dp)
                                                .clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                                    } else Cover(record, Modifier.align(Alignment.BottomEnd).padding(5.dp).size(48.dp), 8)
                                    Column(Modifier.padding(12.dp).padding(end = 34.dp)) {
                                        Text(label, color = ink, style = MaterialTheme.typography.titleLarge)
                                        Text(subtitle, color = ink, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = edge.top)
            .onSizeChanged { headerHeight = it.height }
            .background(Brush.verticalGradient(listOf(edge.upper.copy(alpha = .94f),
                edge.upper.copy(alpha = .84f), Color.Transparent)))) {
            ScreenTitle(stringResource(R.string.nav_search))
            TextField(
                input, { input = it }, placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { if (input.isNotBlank()) Glyph(Icons.Default.Close, stringResource(R.string.clear_search), Neutral.ink) { input = "" } },
                modifier = Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 8.dp).testTag("campo-busca").onFocusChanged { focus = it.hasFocus },
                singleLine = true, shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = NeutralSelection, unfocusedContainerColor = Neutral.container,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { query = input.trim(); model.rememberSearch(query); focusManager.clearFocus() })
            )
        }

    }
}

@Composable
internal fun Library(model: MusicModel, playback: Playback, saved: Set<String>, open: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf("Tudo") }
    var grid by rememberSaveable { mutableStateOf(false) }
    var alphabetical by rememberSaveable { mutableStateOf(false) }
    val downloaded by model.downloaded.collectAsStateWithLifecycle()
    val playlists by model.playlists.collectAsStateWithLifecycle()
    val visiblePlaylists = if (filter in listOf("Tudo", "Playlists")) playlists else emptyList()
    val records = model.catalog.records.filter {
        !model.realPlayback && libraryKey(LibraryKind.Album, it.id) in saved && when (filter) {
            "Playlists" -> it.id == "mostarda"
            "Álbuns" -> it.id != "mostarda"
            "Artistas", "Favoritas", "Downloads" -> false
            else -> true
        }
    }
    val visibleRecords = if (alphabetical) records.sortedBy { it.name } else records
    val savedTracks by model.savedTracks.collectAsStateWithLifecycle()
    val favorites = (savedTracks + model.catalog.tracks.filter { !model.realPlayback && libraryKey(LibraryKind.Track, it.id) in saved })
        .distinctBy(Track::id).let { tracks ->
        if (alphabetical) tracks.sortedBy { it.title } else tracks
    }
    val visibleTracks = when (filter) {
        "Tudo", "Favoritas" -> favorites
        "Downloads" -> model.catalog.tracks.filter { it.id in downloaded }.let { tracks ->
            if (alphabetical) tracks.sortedBy { it.title } else tracks
        }
        else -> emptyList()
    }
    val artists = model.catalog.records.filter { !model.realPlayback && libraryKey(LibraryKind.Artist, it.artist) in saved }.distinctBy { it.artist }.let { entries ->
        if (alphabetical) entries.sortedBy { it.artist } else entries
    }
    val edge = LocalSurfaceContinuity.current
    val list = rememberLazyListState()
    val columns = gridColumns(windowWidthDp())
    LazyColumn(Modifier.fillMaxSize().scrollAwareContinuity(list), state = list, contentPadding = edge.padding(bottom = edge.bottom + 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { ScreenTitle(stringResource(R.string.nav_library)) }
                Glyph(Icons.Default.Settings, stringResource(R.string.settings), Neutral.ink) { open("settings") }
                Glyph(if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    stringResource(if (grid) R.string.show_list else R.string.show_grid), Neutral.ink) { grid = !grid }
            }
        }
        item {
            // Internal filter keys stay stable; only the visible labels are localized.
            val keys = listOf("Tudo", "Playlists", "Álbuns", "Artistas", "Favoritas", "Downloads")
            val labels = listOf(R.string.filter_all, R.string.playlists, R.string.albums, R.string.artists,
                R.string.favorites, R.string.downloads).map { stringResource(it) }
            Filters(labels, labels[keys.indexOf(filter)]) { filter = keys[labels.indexOf(it)] }
        }
        item {
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xFFA1D5EF), Color(0xFFC6BCEB))), shape)
                    .padding(12.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).clickable { filter = "Favoritas" }.heightIn(min = 48.dp),
                    verticalArrangement = Arrangement.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.FavoriteBorder, null, Modifier.size(17.dp), Neutral.onAccent)
                        Text(stringResource(R.string.liked), color = Neutral.onAccent, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(pluralStringResource(R.plurals.track_count, favorites.size, favorites.size), color = Neutral.onAccent, style = MaterialTheme.typography.bodySmall)
                }
                FilledTonalButton(onClick = {
                    val order = favorites.shuffled()
                    if (order.isNotEmpty()) model.play(order)
                }, enabled = favorites.isNotEmpty()) {
                    Icon(Icons.Default.Shuffle, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.shuffle))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SectionTitle(stringResource(if (filter == "Downloads") R.string.simulated_downloads else R.string.saved_items))
                }
                TextButton(onClick = { alphabetical = !alphabetical }) {
                    Icon(Icons.AutoMirrored.Filled.Sort, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(if (alphabetical) R.string.sort_alphabetical else R.string.sort_catalog))
                }
            }
        }
        if (visibleRecords.isNotEmpty()) item("coleções salvas") {
            SharedTransitionLayout {
                val shared = this
                AnimatedContent(
                    grid,
                    transitionSpec = { fadeIn(tween(MotionSystem.state)) togetherWith fadeOut(tween(MotionSystem.feedback)) },
                    label = "layout das coleções"
                ) { showGrid ->
                    CompositionLocalProvider(LocalArtworkTransition provides ArtworkTransition(shared, this)) {
                        Column {
                            if (showGrid) {
                                visibleRecords.chunked(columns).forEach { pair ->
                                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        pair.forEach { record ->
                                            Column(Modifier.weight(1f)) {
                                                Cover(record, Modifier.fillMaxWidth().aspectRatio(1f).clearAndSetSemantics {}
                                                    .clickable { open("record/${record.id}") }, sharedKey = "coleção-${record.id}")
                                                RecordCaption(record, "record/${record.id}", open)
                                            }
                                        }
                                        if (pair.size < columns) Spacer(Modifier.weight((columns - pair.size).toFloat()))
                                    }
                                }
                            } else visibleRecords.forEach { record ->
                                RecordRow(record, "record/${record.id}", open, record.artist, artworkKey = "coleção-${record.id}")
                            }
                        }
                    }
                }
            }
        }
        items(visiblePlaylists, key = { "local-playlist-${it.id}" }) { playlist ->
            ListItem(
                leadingContent = { Icon(Icons.Default.QueueMusic, null) },
                modifier = Modifier.clickable { open("local-playlist/${playlist.id}") }.heightIn(min = 48.dp),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (filter == "Tudo" || filter == "Artistas") {
            items(artists, key = { "artist-${it.id}" }) { RecordRow(it, "artist/${it.id}", open, stringResource(R.string.artist), it.artist) }
        }
        items(visibleTracks, key = { "faixa-${it.id}" }) { track ->
            val active = playback.hasStarted && playback.track == track
            val isDownloaded = track.id in downloaded
            val rowTones = if (active) activeTrackTones(Neutral, tones(track.record)) else Neutral
            SearchTrackItem(track, active, playback.playing, isDownloaded, rowTones,
                { if (active) model.toggle() else model.play(visibleTracks, track) }) {
                TrackMenu(track, model, saved, Neutral, open, isDownloaded)
            }
        }
        val empty = records.isEmpty() && visiblePlaylists.isEmpty() && (filter !in listOf("Tudo", "Artistas") || artists.isEmpty()) &&
            visibleTracks.isEmpty()
        if (empty) item {
            Text(stringResource(if (filter == "Downloads") R.string.library_empty_downloads else R.string.library_empty),
                Modifier.padding(16.dp),
                color = NeutralMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun Detail(
    record: Record, artist: Boolean, model: MusicModel, playback: Playback, saved: Set<String>,
    back: () -> Unit, open: (String) -> Unit, colors: Tones
) {
    val entries = remember(record) { model.catalog.entriesFor(record) }
    val tracks = remember(entries) { entries.map { it.track } }
    val state = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    // Wide album: cover and info share the first item as a side pane, so the title lives in item 0.
    val sidePane = !artist && usesSidePane(windowWidthDp())
    val header = rememberCollapsingHeader(state, titleItemIndex = if (artist || sidePane) 0 else 1)
    val saveId = if (artist) libraryKey(LibraryKind.Artist, record.artist) else libraryKey(LibraryKind.Album, record.id)
    var menu by remember { mutableStateOf(false) }
    val downloaded by model.downloaded.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable(stateSaver = listSaver<List<String>, String>(
        save = { it }, restore = { it }
    )) { mutableStateOf(emptyList()) }
    val playlist = record.id == "mostarda" && !artist
    val shown = remember(entries, filter, saved, downloaded) {
        entries.withIndex().filter { (_, entry) ->
            when (filter) {
                1 -> libraryKey(LibraryKind.Track, entry.track.id) in saved
                2 -> entry.track.id in downloaded
                else -> true
            }
        }
    }
    val currentId = currentEntryId(entries, playback)
    fun endSelection() {
        selecting = false
        selectedIds = emptyList()
    }
    BackHandler(enabled = selecting) { endSelection() }
    val edge = LocalSurfaceContinuity.current
    val headerInset = if (artist) 0.dp else edge.top + DetailHeaderHeight
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(0f to colors.surface, .54f to colors.container, 1f to colors.surface)
    )) {
        Column(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize().scrollAwareContinuity(state, elevatedHeader = DetailHeaderHeight, collapsingHeader = header),
                state = state, contentPadding = edge.padding(top = headerInset, bottom = edge.bottom + 8.dp)) {
                val info: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (playlist) Text(stringResource(R.string.editorial_playlist), Modifier.padding(top = heroLabelGap(playlist)),
                            color = colors.ink, style = MaterialTheme.typography.labelMedium)
                        Text(record.name, header.heroAnchor().padding(top = heroTitleGap(playlist)), color = colors.ink,
                            style = MaterialTheme.typography.headlineLarge)
                        Text(record.artist, color = colors.accent, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.clickable { open("artist/${record.id}") }
                                .heightIn(min = 48.dp).wrapContentHeight(Alignment.CenterVertically))
                        Text("2025 · ${record.genre} · ${pluralStringResource(R.plurals.track_count, tracks.size, tracks.size)} · " +
                            stringResource(R.string.minutes, tracks.sumOf { it.seconds } / 60),
                            color = colors.ink, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(5.dp))
                        Text(stringResource(when (record.id) {
                            "horizonte" -> R.string.record_about_horizonte
                            "mostarda" -> R.string.record_about_mostarda
                            "acustico" -> R.string.record_about_acustico
                            else -> R.string.record_about_neon
                        }), color = colors.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall)

                    }
                }
                item { Row(verticalAlignment = Alignment.CenterVertically) {
                    BoxWithConstraints(Modifier.weight(1f).padding(horizontal = if (artist) 0.dp else 16.dp),
                        contentAlignment = Alignment.Center) {
                        val size = when {
                            artist -> minOf(maxWidth, 520.dp)
                            playlist -> minOf(maxWidth * .62f, 254.dp)
                            else -> minOf(maxWidth * .79f, 328.dp)
                        }
                        Box(Modifier.width(size).aspectRatio(if (artist) 1.18f else 1f)) {
                            Cover(record, Modifier.fillMaxSize(), if (artist) 0 else 20,
                                sharedKey = if (artist) null else "record-${record.id}")
                            if (artist) {
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                                    0f to colors.surface.copy(alpha = .22f),
                                    .25f to Color.Transparent, .50f to Color.Transparent, 1f to colors.container)))
                                Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 18.dp, bottom = 20.dp)) {
                                    Text(record.artist, header.heroAnchor(), color = colors.ink,
                                        style = MaterialTheme.typography.headlineLarge)
                                    Text(stringResource(R.string.fictional_profile, record.genre), color = colors.ink, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    if (sidePane) info(Modifier.weight(1f))
                } }
                if (!artist && !sidePane) item { info(Modifier.fillMaxWidth()) }
                item {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        val save = {
                            model.save(saveId)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        val shuffle = { model.playEntries(entries.shuffled()) }
                        if (artist) {
                            Row(
                                Modifier.fillMaxWidth().clip(CircleShape).background(colors.container).padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(save, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent, contentColor = colors.onAccent
                                )) {
                                    Text(stringResource(if (saveId in saved) R.string.following else R.string.follow))
                                }
                                Glyph(Icons.Default.Radio, stringResource(R.string.radio), colors.ink) { model.play(tracks) }
                                Glyph(Icons.Default.Shuffle, stringResource(R.string.shuffle), colors.ink, shuffle)
                            }
                        } else MusicActionGroup(colors, saveId in saved, { model.playEntries(entries) }, save, shuffle) { compactActions ->
                            Box {
                                Glyph(Icons.Default.MoreVert, stringResource(R.string.more_options), colors.ink) { menu = true }
                                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                                    if (compactActions) {
                                        DropdownMenuItem(text = { Text(stringResource(R.string.play_shuffled)) },
                                            onClick = { menu = false; shuffle() })
                                        DropdownMenuItem(
                                            text = { Text(stringResource(if (saveId in saved) R.string.remove_from_library else R.string.save_to_library)) },
                                            onClick = { menu = false; save() }
                                        )
                                    }
                                    DropdownMenuItem(text = { Text(stringResource(R.string.add_to_queue)) },
                                        onClick = { tracks.forEach(model::enqueue); menu = false })
                                    DropdownMenuItem(text = { Text(stringResource(if (artist) R.string.view_album else R.string.view_artist)) },
                                        onClick = { menu = false; open(if (artist) "record/${record.id}" else "artist/${record.id}") })
                                }
                            }
                        }
                    }
                }
                if (playlist) item {
                    val filters = listOf(stringResource(R.string.filter_all_count, tracks.size),
                        stringResource(R.string.filter_liked), stringResource(R.string.filter_downloaded))
                    Filters(filters, filters[filter], colors) {
                        filter = filters.indexOf(it)
                        endSelection()
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (artist) stringResource(R.string.popular_songs)
                            else if (selecting) pluralStringResource(R.plurals.selected_count, selectedIds.size, selectedIds.size)
                            else if (playlist) stringResource(R.string.songs) else stringResource(R.string.songs).uppercase(),
                            Modifier.weight(1f), color = colors.ink,
                            style = if (artist) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge
                        )
                        if (artist) TextButton(onClick = { open("popular/${record.id}") }) {
                            Text(stringResource(R.string.see_all), color = colors.accent)
                        } else if (selecting) {
                            TextButton(enabled = selectedIds.isNotEmpty(), onClick = {
                                model.playEntries(shown.map { it.value }.filter { it.id in selectedIds })
                                endSelection()
                            }) {
                                Text(stringResource(R.string.play), color = if (selectedIds.isEmpty()) colors.ink.copy(alpha = .5f) else colors.accent)
                            }
                            TextButton(onClick = ::endSelection) { Text(stringResource(R.string.cancel), color = colors.accent) }
                        } else TextButton(onClick = { selecting = true }) { Text(stringResource(R.string.select), color = colors.accent) }
                    }
                }
                if (shown.isEmpty()) item {
                    Text(stringResource(if (filter == 2) R.string.no_simulated_downloads else R.string.no_liked_tracks),
                        Modifier.padding(16.dp), color = colors.ink)
                }
                items(shown, key = { it.value.id }) { (index, entry) ->
                    val track = entry.track
                    val active = entry.id == currentId
                    val select = if (selecting) entry.id in selectedIds else null
                    val onClick = {
                        if (selecting) {
                            selectedIds = if (entry.id in selectedIds) selectedIds - entry.id else selectedIds + entry.id
                        } else if (active) model.toggle()
                        else model.playEntries(shown.map { it.value }, entry.id)
                    }
                    val more: @Composable () -> Unit = {
                        TrackMenu(track, model, saved, colors, open, downloaded = (track.id in downloaded).takeIf { playlist })
                    }
                    val key = libraryKey(LibraryKind.Track, track.id)
                    when {
                        artist -> ArtistPopularTrackItem(track, index + 1, active, playback.playing, key in saved,
                            colors, onClick, { model.save(key) }, more)
                        playlist -> PlaylistTrackItem(track, index + 1, active, playback.playing, track.id in downloaded,
                            select, colors, onClick, more)
                        else -> AlbumTrackItem(track, index + 1, active, playback.playing, key in saved,
                            track.id in downloaded, select, colors, onClick, { model.save(key) },
                            { model.toggleSimulatedDownload(track.id) }, more)
                    }
                }
                if (artist) {
                    item { SectionTitle(stringResource(R.string.albums_singles), colors) }
                    item {
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            model.catalog.records.filter { it.artist == record.artist }.forEach { release ->
                                Column(Modifier.fillMaxWidth(.48f)) {
                                    Cover(release, Modifier.fillMaxWidth().aspectRatio(1f).clearAndSetSemantics {}.clickable { open("record/${release.id}") })
                                    RecordCaption(release, "record/${release.id}", open)
                                }
                            }
                        }
                    }
                }
            }
        }
        AdaptiveCollapsingHeader(if (artist) record.artist else record.name, colors, back, header)
    }
}

private fun currentEntryId(entries: List<TrackEntry>, playback: Playback): String? =
    if (!playback.hasStarted) null else entries.firstOrNull { it.id == playback.entryId && it.track == playback.track }?.id
        ?: entries.firstOrNull { it.track == playback.track }?.id

@Composable
internal fun ArtistTracks(
    record: Record, model: MusicModel, playback: Playback, saved: Set<String>, colors: Tones,
    back: () -> Unit, open: (String) -> Unit
) {
    val entries = remember(record) { model.catalog.entriesFor(record) }
    val activeId = currentEntryId(entries, playback)
    val edge = LocalSurfaceContinuity.current
    val list = rememberLazyListState()
    Column(Modifier.fillMaxSize().background(colors.surface).padding(top = edge.top)) {
        ContentTopBar(stringResource(R.string.popular_songs), colors, back)
        LazyColumn(Modifier.scrollAwareContinuity(list), state = list, contentPadding = edge.padding(top = 0.dp)) {
            itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                val track = entry.track
                val active = entry.id == activeId
                val key = libraryKey(LibraryKind.Track, track.id)
                ArtistPopularTrackItem(track, index + 1, active, playback.playing, key in saved, colors,
                    { if (active) model.toggle() else model.playEntries(entries, entry.id) }, { model.save(key) }) {
                    TrackMenu(track, model, saved, colors, open)
                }
            }
        }
    }
}

// MusicBrainz detail uses release metadata and the same visual hierarchy as the album screen.
@Composable
internal fun RemoteDetail(id: String, artist: Boolean, model: MusicModel, back: () -> Unit, open: (String) -> Unit, colors: Tones) {
    val cacheKey = (if (artist) "artist:" else "release:") + id
    var state by remember(cacheKey) { mutableStateOf(model.remoteDetails[cacheKey]) }
    var request by remember(cacheKey) { mutableIntStateOf(0) }
    LaunchedEffect(cacheKey, request) {
        if (state != null) return@LaunchedEffect
        val source = model.remote
        val result = when {
            source == null -> CatalogResult.NotConfigured
            artist -> source.artistReleases(id, null, 25)
            else -> source.release(id)
        }
        if (result is CatalogResult.Success) model.remoteDetails[cacheKey] = result
        state = result
    }
    val loaded = (state as? CatalogResult.Success<*>)?.items
    val release = loaded?.firstOrNull() as? RemoteRelease
    val releases = if (artist) loaded.orEmpty().filterIsInstance<Record>() else emptyList()
    val known = model.remoteRecords[id]
    val record = release?.record?.let { it.copy(artworkUrl = known?.artworkUrl ?: it.artworkUrl) }
        ?: known ?: Record(id, "", "", "", ArtKey.Jade)
    val title = (if (artist) known?.artist ?: releases.firstOrNull()?.artist.orEmpty() else record.name)
        .ifBlank { stringResource(if (artist) R.string.unknown_artist else R.string.home_release_untitled) }
    val metadataOnly = stringResource(R.string.mb_metadata_only)
    val canResolve = model.realPlayback && model.youtube != null
    val scope = rememberCoroutineScope()
    var resolvingId by remember(cacheKey) { mutableStateOf<String?>(null) }
    var unavailableId by remember(cacheKey) { mutableStateOf<String?>(null) }
    var artistPage by remember(cacheKey) { mutableStateOf<CatalogResult<Record>?>(null) }
    var extraReleases by remember(cacheKey) { mutableStateOf(emptyList<Record>()) }
    var requestingPage by remember(cacheKey) { mutableStateOf(false) }
    val edge = LocalSurfaceContinuity.current
    val list = rememberLazyListState()
    Column(Modifier.fillMaxSize().background(
        Brush.verticalGradient(0f to colors.surface, .54f to colors.container, 1f to colors.surface)
    ).padding(top = edge.top)) {
        ContentTopBar(title, colors, back)
        LazyColumn(Modifier.scrollAwareContinuity(list), state = list, contentPadding = edge.padding(top = 0.dp)) {
            item("cabeçalho") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val size = if (artist) minOf(maxWidth, 520.dp) else minOf(maxWidth * .79f, 328.dp)
                        val artwork = Modifier.width(size).aspectRatio(if (artist) 1.18f else 1f)
                        if (record.artworkUrl == null) PlaybackArtwork(null, artwork, 20.dp, colors)
                        else Cover(record, artwork, 20)
                    }
                    Text(title, Modifier.padding(top = heroTitleGap(false)), color = colors.ink,
                        style = MaterialTheme.typography.headlineLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    val credited = release?.artist
                    if (!artist && record.artist.isNotEmpty()) Text(record.artist, color = colors.accent,
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = if (credited == null) Modifier else Modifier.clickable {
                            model.remoteRecords[credited.id] = credited
                            open("mb-artist/${credited.id}")
                        }.heightIn(min = 48.dp).wrapContentHeight(Alignment.CenterVertically))
                    if (release != null) Text(
                        listOf(release.date, release.type,
                            pluralStringResource(R.plurals.track_count, release.entries.size, release.entries.size)).filter(String::isNotEmpty).joinToString(" · "),
                        color = colors.ink, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (loaded == null) item("estado") {
                when {
                    state == null -> Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(stringResource(R.string.mb_loading), style = MaterialTheme.typography.bodySmall)
                    }
                    state == CatalogResult.Empty -> SourceNote(stringResource(R.string.no_results))
                    state == CatalogResult.NotConfigured -> SourceNote(stringResource(R.string.state_unavailable))
                    else -> ContentNotice(
                        stringResource(R.string.state_unavailable),
                        stringResource(if (state == CatalogResult.Offline) R.string.home_releases_offline else R.string.home_releases_error),
                        retry = { state = null; request++ }
                    )
                }
            }
            if (release != null) {
                item { SectionTitle(stringResource(R.string.songs), colors) }
                if (!canResolve) item { SourceNote(metadataOnly) }
                itemsIndexed(release.entries, key = { _, entry -> entry.id }) { index, entry ->
                    val track = entry.track
                    ListItem(
                        modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 64.dp),
                        leadingContent = { Text((index + 1).toString().padStart(2, '0'), color = colors.ink) },
                        headlineContent = {
                            Text(track.title.ifBlank { stringResource(R.string.state_unavailable) },
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Text(track.artistLabel.ifBlank { stringResource(R.string.unknown_artist) },
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(track.durationLabel)
                                if (canResolve) {
                                    val label = stringResource(R.string.play_item, track.title)
                                    IconButton(
                                        enabled = resolvingId == null,
                                        onClick = {
                                            val provider = model.youtube ?: return@IconButton
                                            resolvingId = entry.id
                                            unavailableId = null
                                            scope.launch {
                                                try {
                                                    val query = listOf(track.title, track.artistLabel, record.name).joinToString(" ")
                                                    val results = (provider.searchTracks(query) as? CatalogResult.Success)?.items.orEmpty()
                                                    val matched = matchingRecording(track, results)
                                                    if (matched == null) unavailableId = entry.id else model.play(listOf(matched))
                                                } finally {
                                                    resolvingId = null
                                                }
                                            }
                                        }
                                    ) {
                                        if (resolvingId == entry.id) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                        else Icon(Icons.Default.PlayArrow, label)
                                    }
                                }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent, headlineColor = colors.ink,
                            supportingColor = colors.ink, trailingIconColor = colors.ink)
                    )
                    if (unavailableId == entry.id) SourceNote(stringResource(R.string.track_unavailable, track.title))
                }
            }
            if (releases.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.albums_singles), colors) }
                items((releases + extraReleases).distinctBy(Record::id), key = { "mb-álbum-${it.id}" }) { item ->
                    RecordRow(item, "mb-record/${item.id}", { model.remoteRecords[item.id] = item; open(it) },
                        stringResource(R.string.album_with, metadataOnly))
                }
                val next = when (artistPage) {
                    CatalogResult.Empty -> null
                    is CatalogResult.Success -> (artistPage as CatalogResult.Success).next
                    else -> (state as? CatalogResult.Success<*>)?.next
                }
                if (next != null) item {
                    TextButton(enabled = !requestingPage, onClick = {
                        val source = model.remote ?: return@TextButton
                        requestingPage = true
                        scope.launch {
                            try {
                                when (val page = source.artistReleases(id, next, 25)) {
                                    is CatalogResult.Success -> {
                                        extraReleases = extraReleases + page.items
                                        artistPage = page
                                    }
                                    CatalogResult.Empty -> artistPage = page
                                    else -> Unit
                                }
                            } finally {
                                requestingPage = false
                            }
                        }
                    }) { Text(stringResource(R.string.mb_load_more)) }
                }
            }
        }
    }
}
