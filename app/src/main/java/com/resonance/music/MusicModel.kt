package com.resonance.music

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MusicModel(application: Application) : AndroidViewModel(application), PlaybackController {
    // Home, library and playback stay on the simulated catalog; only Buscar consults MusicBrainz (debug pilot).
    val catalog: CatalogRepository = Catalog
    val remote: MusicBrainzCatalog? = remoteSearchSource()
    private val engine: PlaybackController = SimulatedPlaybackEngine(viewModelScope, catalog)
    override val playback get() = engine.playback
    override val progress get() = engine.progress
    override fun foreground(active: Boolean) = engine.foreground(active)
    override fun play(tracks: List<Track>, track: Track?) = engine.play(tracks, track)
    override fun playEntries(entries: List<TrackEntry>, entryId: String?) = engine.playEntries(entries, entryId)
    override fun playQueued(entryId: String) = engine.playQueued(entryId)
    override fun toggle() = engine.toggle()
    override fun next() = engine.next()
    override fun previous() = engine.previous()
    override fun seek(fraction: Float) = engine.seek(fraction)
    override fun shuffle() = engine.shuffle()
    override fun repeat() = engine.repeat()
    override fun move(from: Int, to: Int) = engine.move(from, to)
    override fun clearUpcoming() = engine.clearUpcoming()
    override fun enqueue(track: Track) = engine.enqueue(track)
    override fun remove(index: Int) = engine.remove(index)

    private val preferences = application.getSharedPreferences("library", 0)
    private val _saved = MutableStateFlow(
        preferences.getStringSet("saved", setOf("horizonte", "mostarda", "artist-acustico", "neon-0")).orEmpty()
            .map { typedLibraryKey(it, catalog.records.map(Record::id).toSet()) }.toSet()
    )
    val saved = _saved.asStateFlow()
    private val _recent = MutableStateFlow(preferences.getString("searches", "Cidade à Meia-Noite\nLucas Veloso\nMostarda & Vinil").orEmpty().lines().filter(String::isNotBlank))
    private val _downloaded = MutableStateFlow(
        preferences.getStringSet("simulated-downloads", emptySet()).orEmpty().toSet()
    )
    val downloaded = _downloaded.asStateFlow()
    val recent = _recent.asStateFlow()
    fun save(id: String) {
        _saved.update { if (id in it) it - id else it + id }
        preferences.edit().putStringSet("saved", _saved.value).apply()
    }

    fun toggleSimulatedDownload(id: String) {
        _downloaded.update { if (id in it) it - id else it + id }
        preferences.edit().putStringSet("simulated-downloads", _downloaded.value).apply()
    }

    fun rememberSearch(value: String) {
        val query = value.trim()
        if (query.isEmpty()) return
        _recent.update { (listOf(query) + it.filterNot { old -> old.equals(query, true) }).take(6) }
        preferences.edit().putString("searches", _recent.value.joinToString("\n")).apply()
    }

    fun clearSearches() {
        _recent.value = emptyList()
        preferences.edit().putString("searches", "").apply()
    }
}

// Migrates the legacy untyped favorites set (release ids, track ids and "artist-" ids mixed together).
internal fun typedLibraryKey(stored: String, releaseIds: Set<String>) = when {
    ':' in stored -> stored
    stored.startsWith("artist-") -> libraryKey(LibraryKind.Artist, stored.removePrefix("artist-"))
    stored in releaseIds -> libraryKey(LibraryKind.Release, stored)
    else -> libraryKey(LibraryKind.Track, stored)
}
