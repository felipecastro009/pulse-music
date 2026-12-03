package com.resonance.music

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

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
    var musicBrainzDetail by remember(track, artist) { mutableStateOf(artist) }
    var tracks by remember(track, artist) { mutableStateOf<List<Track>?>(null) }
    LaunchedEffect(track, artist) {
        if (artist) {
            val candidates = (model.remote?.searchArtists(credit) as? CatalogResult.Success)?.items.orEmpty()
            resolved = candidates.firstOrNull { sameMusicCredit(it.artist, credit) }
            resolved?.let { model.remoteRecords[it.id] = it }
        } else if (title.isNotBlank() && credit.isNotBlank()) {
            val candidates = (model.youtube?.searchReleases("$credit $title") as? CatalogResult.Success)?.items.orEmpty()
            resolved = candidates.filter {
                sameMusicCredit(it.name, title) && sameMusicCredit(it.artist, credit)
            }.distinctBy(Record::id).singleOrNull()
            if (resolved == null) {
                val metadata = (model.remote?.searchTracks("$credit ${track.title}") as? CatalogResult.Success)?.items.orEmpty()
                val recording = matchingRecording(track, metadata)
                val edition = recording?.record?.takeIf { it.id.isNotBlank() && it.name.isNotBlank() }
                if (edition != null) {
                    musicBrainzDetail = true
                    model.remoteRecords[edition.id] = edition
                    resolved = edition
                }
            }
        }
        if (resolved == null) {
            val term = if (artist) credit else "$credit $title".trim()
            val result = if (term.isBlank()) null else model.youtube?.searchTracks(term)
            val listed = (result as? CatalogResult.Success)?.items.orEmpty().filter { candidate ->
                candidate.artists.any { sameMusicCredit(it, credit) } &&
                    (artist || sameMusicCredit(candidate.title, track.title) || sameMusicCredit(candidate.record.name, title))
            }
            tracks = (listOf(track) + listed).distinctBy(Track::id)
        }
    }
    val item = resolved
    if (item != null) {
        if (musicBrainzDetail) RemoteDetail(item.id, artist, model, back, open, Neutral)
        else RemotePlaylistScreen(item.id, model, playback, saved, back, album = true)
        return
    }
    val edge = LocalSurfaceContinuity.current
    Column(Modifier.fillMaxSize().padding(top = edge.top)) {
        ContentTopBar(title.ifBlank { stringResource(R.string.state_unavailable) }, Neutral, back)
        val songs = tracks
        if (songs == null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        else LazyColumn(contentPadding = edge.padding(top = 0.dp)) {
            item { ContentNotice(stringResource(R.string.state_unavailable), stringResource(R.string.track_detail_unavailable)) }
            items(songs, key = Track::id) { song ->
                val active = playback.hasStarted && playback.track.id == song.id
                SearchTrackItem(song, active, playback.playing, false, Neutral,
                    { if (active) model.toggle() else model.play(songs, song) }) {
                    TrackMenu(song, model, saved, Neutral, null)
                }
            }
        }
    }
}
