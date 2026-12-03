package com.resonance.music

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow

@Composable
internal fun UnavailableTrackDetail(back: () -> Unit) {
    val edge = LocalSurfaceContinuity.current
    Column(Modifier.fillMaxSize().padding(top = edge.top)) {
        ContentTopBar(stringResource(R.string.state_unavailable), Neutral, back)
        ContentNotice(stringResource(R.string.no_results), stringResource(R.string.track_detail_unavailable))
    }
}

@Composable
internal fun TrackDetails(
    track: Track, artist: Boolean, model: MusicModel, playback: Playback,
    saved: Set<String>, back: () -> Unit, open: (String) -> Unit
) {
    val credit = track.artists.firstOrNull { it.isNotBlank() } ?: track.record.artist
    val title = if (artist) credit else track.record.name.ifBlank { track.title }
    var resolved by remember(track, artist) { mutableStateOf<Record?>(null) }
    var sourceAlbum by remember(track, artist) { mutableStateOf<CatalogResult.Success<RemotePlaylist>?>(null) }
    var tracks by remember(track, artist) { mutableStateOf(listOf(track)) }
    var loading by remember(track, artist) { mutableStateOf(true) }
    var attempt by remember(track, artist) { mutableIntStateOf(0) }
    LaunchedEffect(track, artist, attempt) {
        loading = true
        val remote = model.remote
        val youtube = model.youtube
        if (artist && credit.isNotBlank() && remote != null) {
            val candidates = (remote.searchArtists(credit) as? CatalogResult.Success)?.items.orEmpty()
            for (candidate in candidates.filter { sameMusicCredit(it.artist, credit) }.distinctBy(Record::id).take(2)) {
                val releases = remote.artistReleases(candidate.id, null, 25)
                if (releases is CatalogResult.Success && releases.items.isNotEmpty()) {
                    model.remoteRecords[candidate.id] = candidate
                    model.remoteDetails["artist:${candidate.id}"] = releases
                    resolved = candidate
                    break
                }
            }
        } else if (!artist && title.isNotBlank() && credit.isNotBlank()) {
            val candidates = (youtube?.searchReleases("$credit $title") as? CatalogResult.Success)?.items.orEmpty()
            val album = candidates.filter {
                sameMusicCredit(it.name, title) && sameMusicCredit(it.artist, credit)
            }.distinctBy(Record::id).singleOrNull()
            if (album != null && youtube != null) {
                val result = youtube.playlist(album.id) as? CatalogResult.Success
                val details = result?.items?.singleOrNull()
                if (result != null && details != null && details.entries.isNotEmpty() &&
                    (details.entries.any { it.track.id == track.id } ||
                        matchingRecording(track, details.entries.map(TrackEntry::track)) != null)
                ) {
                    val record = details.record.copy(artworkUrl = details.record.artworkUrl ?: album.artworkUrl)
                    sourceAlbum = result.copy(items = listOf(details.copy(record = record)))
                    resolved = record
                }
            }
            if (resolved == null && remote != null) {
                val recordings = (remote.searchTracks("$credit ${track.title}") as? CatalogResult.Success)?.items.orEmpty()
                val edition = matchingRecording(track, recordings)?.record
                    ?.takeIf { it.id.isNotBlank() && it.name.isNotBlank() }
                if (edition != null) {
                    val result = remote.release(edition.id)
                    val details = (result as? CatalogResult.Success)?.items?.singleOrNull()
                    if (details != null && matchingRecording(track, details.entries.map(TrackEntry::track)) != null) {
                        model.remoteRecords[edition.id] = edition
                        model.remoteDetails["release:${edition.id}"] = result
                        resolved = edition
                    }
                }
            }
        }
        if (resolved == null && artist && credit.isNotBlank()) {
            val result = youtube?.searchTracks(credit)
            val listed = (result as? CatalogResult.Success)?.items.orEmpty().filter { candidate ->
                candidate.artists.any { sameMusicCredit(it, credit) }
            }
            tracks = (listOf(track) + listed).distinctBy(Track::id)
        }
        loading = false
    }
    val item = resolved
    if (item != null) {
        val album = sourceAlbum
        if (album == null) RemoteDetail(item.id, artist, model, back, open, Neutral)
        else RemotePlaylistScreen(item.id, model, playback, saved, back, album = true, initial = album)
        return
    }
    val edge = LocalSurfaceContinuity.current
    val colors = tones(track.record.takeIf { it.artworkUrl != null })
    Column(Modifier.fillMaxSize().padding(top = edge.top)) {
        ContentTopBar(title.ifBlank { stringResource(R.string.state_unavailable) }, colors, back)
        LazyColumn(contentPadding = edge.padding(top = 0.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    PlaybackArtwork(track.artwork, Modifier.widthIn(max = 254.dp).fillMaxWidth(.72f).aspectRatio(1f),
                        20.dp, colors, track.record.artworkUrl)
                    Text(title.ifBlank { track.title }, Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.headlineLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            item {
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
                else ContentNotice(stringResource(R.string.state_unavailable), stringResource(R.string.track_detail_unavailable),
                    retry = { attempt++ })
            }
            items(tracks, key = Track::id) { song ->
                val active = playback.hasStarted && playback.track.id == song.id
                SearchTrackItem(song, active, playback.playing, false, colors,
                    { if (active) model.toggle() else model.play(tracks, song) }) {
                    TrackMenu(song, model, saved, colors, null)
                }
            }
        }
    }
}
