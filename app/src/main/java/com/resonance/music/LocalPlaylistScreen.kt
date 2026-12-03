package com.resonance.music

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun AddToPlaylistDialog(track: Track, model: MusicModel, close: () -> Unit) {
    val playlists by model.playlists.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.add_to_playlist)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (playlists.isNotEmpty()) LazyColumn(Modifier.heightIn(max = 192.dp)) {
                    itemsIndexed(playlists, key = { _, playlist -> playlist.id }) { _, playlist ->
                        ListItem(
                            modifier = Modifier.clickable { model.addToPlaylist(playlist.id, track); close() }
                                .heightIn(min = 48.dp)
                        ) { Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
                OutlinedTextField(name, { name = it }, singleLine = true,
                    label = { Text(stringResource(R.string.new_playlist_name)) })
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { model.createPlaylist(name, track); close() }) {
                Text(stringResource(R.string.create_playlist))
            }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
internal fun LocalPlaylistScreen(
    id: Long, model: MusicModel, playback: Playback, saved: Set<String>, back: () -> Unit
) {
    val playlists by model.playlists.collectAsStateWithLifecycle()
    val stored by remember(id) { model.playlistEntries(id) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val entries = remember(stored) {
        stored.map { TrackEntry("playlist:${it.id}", libraryTrack(it.snapshot)) }
    }
    val title = playlists.firstOrNull { it.id == id }?.name ?: stringResource(R.string.playlists)
    val edge = LocalSurfaceContinuity.current
    val list = rememberLazyListState()
    Column(Modifier.fillMaxSize().padding(top = edge.top)) {
        ContentTopBar(title, Neutral, back)
        LazyColumn(Modifier.fillMaxSize().scrollAwareContinuity(list), state = list,
            contentPadding = edge.padding(top = 0.dp)) {
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { model.playEntries(entries) }, enabled = entries.isNotEmpty()) {
                        Text(stringResource(R.string.play))
                    }
                    TextButton(onClick = { model.playEntries(entries.shuffled()) }, enabled = entries.isNotEmpty()) {
                        Text(stringResource(R.string.shuffle))
                    }
                }
            }
            itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                val active = playback.hasStarted && playback.entryId == entry.id
                PlaylistTrackItem(entry.track, index + 1, active, playback.playing, false, null, Neutral,
                    { if (active) model.toggle() else model.playEntries(entries, entry.id) }) {
                    Glyph(Icons.Default.Close, stringResource(R.string.remove_from_playlist), Neutral.ink) {
                        model.removePlaylistEntry(id, stored[index].id)
                    }
                    TrackMenu(entry.track, model, saved, Neutral, null)
                }
            }
        }
    }
}

@Composable
internal fun RemotePlaylistScreen(
    id: String, model: MusicModel, playback: Playback, saved: Set<String>, back: () -> Unit, album: Boolean = false,
    initial: CatalogResult.Success<RemotePlaylist>? = null
) {
    val provider = model.youtube ?: return
    var record by remember(id) { mutableStateOf(initial?.items?.singleOrNull()?.record) }
    var entries by remember(id) { mutableStateOf(initial?.items?.singleOrNull()?.entries.orEmpty()) }
    var cursor by remember(id) { mutableStateOf(initial?.next) }
    var requesting by remember(id) { mutableStateOf(initial == null) }
    var failed by remember(id) { mutableStateOf(false) }
    var request by remember(id) { mutableIntStateOf(0) }
    LaunchedEffect(id, request) {
        if (!requesting) return@LaunchedEffect
        try {
            when (val result = provider.playlist(id, cursor)) {
                is CatalogResult.Success -> {
                    val details = result.items.single()
                    record = details.record
                    entries = (entries + details.entries).distinctBy(TrackEntry::id)
                    cursor = result.next
                    failed = false
                }
                CatalogResult.Empty -> cursor = null
                else -> failed = true
            }
        } finally {
            requesting = false
        }
    }
    val edge = LocalSurfaceContinuity.current
    val list = rememberLazyListState()
    val colors = tones(record)
    Column(Modifier.fillMaxSize().padding(top = edge.top)) {
        ContentTopBar(record?.name?.ifBlank { null } ?: stringResource(if (album) R.string.albums else R.string.playlists), colors, back)
        LazyColumn(Modifier.fillMaxSize().scrollAwareContinuity(list), state = list, contentPadding = edge.padding(top = 0.dp)) {
            record?.let { content ->
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        PlaybackArtwork(content.art.takeIf { content.artworkUrl != null },
                            Modifier.widthIn(max = 254.dp).fillMaxWidth(.72f).aspectRatio(1f),
                            20.dp, colors, content.artworkUrl)
                        Text(content.name, Modifier.padding(top = heroTitleGap(true)),
                            color = colors.ink, style = MaterialTheme.typography.headlineLarge,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (content.artist.isNotBlank()) Text(content.artist, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (entries.isNotEmpty() && model.realPlayback) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { model.playEntries(entries) }) { Text(stringResource(R.string.play)) }
                            TextButton(onClick = { model.playEntries(entries.shuffled()) }) { Text(stringResource(R.string.shuffle)) }
                        }
                    }
                }
            }
            itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                val active = playback.hasStarted && playback.entryId == entry.id
                PlaylistTrackItem(entry.track, index + 1, active, playback.playing, false, null, colors,
                    { if (model.realPlayback) { if (active) model.toggle() else model.playEntries(entries, entry.id) } }) {
                    if (model.realPlayback) TrackMenu(entry.track, model, saved, colors, null)
                }
            }
            if (requesting || failed || cursor != null || entries.isEmpty()) item {
                when {
                    requesting -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
                    failed || cursor != null -> TextButton(onClick = { requesting = true; request++ }) {
                        Text(stringResource(if (failed) R.string.retry else R.string.mb_load_more))
                    }
                    else -> Text(stringResource(R.string.no_results), Modifier.padding(16.dp))
                }
            }
        }
    }
}
