package com.resonance.music

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

class MusicModel @JvmOverloads constructor(
    application: Application,
    val catalog: CatalogRepository = Catalog
) : AndroidViewModel(application), PlaybackController {
    // Library and playback stay on the simulated catalog; Buscar, Home releases and real detail pages consult MusicBrainz (debug pilot).
    private val simulatedFixture = catalog === AdversarialCatalog
    val remote: CatalogRepository? = if (simulatedFixture) null else remoteSearchSource()
    // Session memory cache: real records seen (titles for detail pages) and successful detail results; failures are retried.
    val remoteRecords = mutableMapOf<String, Record>()
    internal val detailTracks = mutableMapOf<String, Track>()
    val remoteDetails = mutableMapOf<String, CatalogResult<*>>()
    // Home "Lançamentos em alta": null while loading; any non-Success keeps the simulated shelf with the fallback label.
    private val _trending = MutableStateFlow<CatalogResult<Record>?>(null)
    val trending = _trending.asStateFlow()
    private var trendingJob: Job? = null
    private val regionalReleases = mutableMapOf<String, CatalogResult.Success<Record>>()

    private val homePreferences = application.getSharedPreferences("home_preferences", 0)
    private val _market = MutableStateFlow(homePreferences.getString("market", "BR").orEmpty())
    val market = _market.asStateFlow()
    private val _rhythms = MutableStateFlow(homePreferences.getStringSet("rhythms", emptySet()).orEmpty().toSet())
    val rhythms = _rhythms.asStateFlow()

    fun setMarket(value: String) {
        if (value == _market.value) return
        homePreferences.edit().putString("market", value).apply()
        _market.value = value
        trendingJob?.cancel()
        trendingJob = null
        refreshTrending()
    }

    fun toggleRhythm(value: String) {
        _rhythms.update { if (value in it) it - value else it + value }
        homePreferences.edit().putStringSet("rhythms", _rhythms.value).apply()
    }

    internal suspend fun artistNews(artists: List<String>): List<Record> {
        if (artists.isEmpty()) return emptyList()
        val records = (remote?.recentReleases("", artists) as? CatalogResult.Success)?.items.orEmpty()
        val withArtwork = records.mapIndexed { index, record ->
            if (index < 2) releaseCover(record) else record
        }.sortedByDescending { it.artworkUrl != null }
        withArtwork.forEach { remoteRecords[it.id] = it }
        return withArtwork
    }

    internal suspend fun rhythmTracks(rhythms: Set<String>): List<Track> {
        val source = youtube ?: return emptyList()
        return rhythms.sorted().take(3).flatMap { rhythm ->
            (source.searchTracks(rhythm) as? CatalogResult.Success)?.items.orEmpty().take(4)
        }.distinctBy(Track::id)
    }

    private suspend fun releaseCover(record: Record): Record {
        if (record.artworkUrl != null || record.artist.isBlank() || record.name.isBlank()) return record
        remoteRecords[record.id]?.artworkUrl?.let { return record.copy(artworkUrl = it) }
        val source = youtube ?: return record
        val album = withTimeoutOrNull(7_000) {
            val result = source.searchReleases("${record.artist} ${record.name}")
            val candidates = (result as? CatalogResult.Success)?.items.orEmpty()
            candidates.filter { sameMusicCredit(it.name, record.name) && sameMusicCredit(it.artist, record.artist) }
                .distinctBy(Record::id).singleOrNull()
        }
        return record.copy(artworkUrl = album?.artworkUrl)
    }

    fun refreshTrending() {
        val source = remote ?: return
        if (trendingJob?.isActive == true) return
        val requestedMarket = _market.value
        _trending.value = regionalReleases[requestedMarket]
        trendingJob = viewModelScope.launch {
            var result = source.recentReleases(requestedMarket)
            if (result == CatalogResult.ServiceUnavailable || result == CatalogResult.Offline) {
                delay(2_000)
                result = source.recentReleases(requestedMarket)
            }
            if (BuildConfig.DEBUG) android.util.Log.d("ResonanceCatalog", "regional result=${result.javaClass.simpleName}")
            if (result is CatalogResult.Success) {
                var releases = result.copy(items = result.items.map { known ->
                    remoteRecords[known.id]?.artworkUrl?.let { known.copy(artworkUrl = it) } ?: known
                })
                regionalReleases[requestedMarket] = releases
                releases.items.forEach { remoteRecords[it.id] = it }
                _trending.value = releases
                for (record in releases.items.take(4)) {
                    val enriched = releaseCover(record)
                    if (enriched.artworkUrl == null) continue
                    remoteRecords[record.id] = enriched
                    releases = releases.copy(items = releases.items.map { if (it.id == record.id) enriched else it })
                    regionalReleases[requestedMarket] = releases
                    _trending.value = releases
                }
            } else _trending.value = regionalReleases[requestedMarket] ?: result
        }
    }

    // Debug-only Google session (DEC-RAES-017); null when the login flag is off (always in release).
    val ytmSession: YouTubeMusicSession? = if (!simulatedFixture && youTubeMusicLogin) YouTubeMusicSession(KeystoreSessionStore(application.noBackupFilesDir), ::clearWebSession) else null
    // YouTube Music provider (debug flag YTM_PILOT, anonymous unless signed in); null keeps the simulated catalog.
    // Screens see only the CatalogRepository contract; the concrete provider stays here for stream resolution.
    private val ytm = if (simulatedFixture) null else youTubeMusicSource(session = { ytmSession?.cookie() })
    val youtube: CatalogRepository? = ytm
    // Real Media3 engine only when the debug flag is on; it plays "ytm:" tracks from the provider and
    // other tracks from local files at filesDir/audio/<track id>.
    private val transport = if (!simulatedFixture && BuildConfig.REAL_PLAYBACK) Media3Transport(application) else null
    val realPlayback = transport != null
    private val engine: PlaybackController = SimulatedPlaybackEngine(viewModelScope, catalog, startEmpty = realPlayback).let { queue ->
        transport?.let { TransportPlaybackEngine(viewModelScope, queue, it) { track ->
            if (track.id.startsWith(YTM_PREFIX)) ytm?.streamUrl(track)
            else File(application.filesDir, "audio/${track.id}").takeIf(File::exists)?.toURI()?.toString()
        } } ?: queue
    }

    override fun onCleared() {
        transport?.release()
    }
    override val playback get() = engine.playback
    override val progress get() = engine.progress
    override fun foreground(active: Boolean) {
        engine.foreground(active)
        if (!active) {
            trendingJob?.cancel()
            trendingJob = null
        } else if (_trending.value == null) refreshTrending()
    }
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
    private val legacyFavorites = preferences
        .getStringSet("saved", if (BuildConfig.YTM_PILOT) emptySet() else setOf("horizonte", "mostarda", "artist-acustico", "neon-0"))
        .orEmpty().map { typedLibraryKey(it, catalog.records) }.toSet()
    private val library = LocalLibrary.get(application, legacyFavorites).dao()
    private val favorites = library.favorites()
        .stateIn(viewModelScope, SharingStarted.Eagerly, legacyFavorites.map { LibraryFavorite(it) })
    val saved = favorites.map { entries -> entries.mapTo(mutableSetOf(), LibraryFavorite::id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, legacyFavorites)
    val savedTracks = favorites.map { entries -> entries.mapNotNull { it.snapshot?.let(::libraryTrack) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    internal val playlists = library.playlists().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val listeningHistory = library.history().map { entries -> entries.map { libraryTrack(it.snapshot) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        if (transport != null && !simulatedFixture) viewModelScope.launch {
            playback.combine(progress) { state, fraction -> state.takeIf { it.playing && fraction > 0f } }
                .filter { it != null }.map { checkNotNull(it) }
                .distinctUntilChangedBy { it.entryId to it.track.id }.collect {
                library.recordPlayback(LibraryHistory(it.track.id, it.track.librarySnapshot(), System.currentTimeMillis()))
            }
        }
    }

    private val _recent = MutableStateFlow(preferences.getString("searches",
        if (BuildConfig.YTM_PILOT) "" else "Cidade à Meia-Noite\nLucas Veloso\nMostarda & Vinil").orEmpty().lines().filter(String::isNotBlank))
    private val _downloaded = MutableStateFlow(
        preferences.getStringSet("simulated-downloads", emptySet()).orEmpty().toSet()
    )
    val downloaded = _downloaded.asStateFlow()
    val recent = _recent.asStateFlow()
    fun save(id: String, track: Track? = null) {
        if (simulatedFixture) return
        viewModelScope.launch { library.toggleFavorite(LibraryFavorite(id, track?.librarySnapshot())) }
    }

    internal fun playlistEntries(id: Long) = library.entries(id)
    fun addToPlaylist(id: Long, track: Track) {
        viewModelScope.launch { library.addEntry(LocalPlaylistEntry(playlistId = id, snapshot = track.librarySnapshot())) }
    }

    fun createPlaylist(name: String, track: Track) {
        if (name.isBlank()) return
        viewModelScope.launch { library.createPlaylistWithTrack(name.trim(), track.librarySnapshot()) }
    }

    fun removePlaylistEntry(playlistId: Long, entryId: Long) {
        viewModelScope.launch { library.removeEntry(playlistId, entryId) }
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

// Migrates persisted favorites to track:/album:/artist: keys without dropping any entry: legacy untyped ids,
// "release:" keys and artist keys that carried a Record id ("artist-<id>" or "artist:<id>") become artist-name keys.
internal fun typedLibraryKey(stored: String, records: List<Record>): String {
    val artistOf = { id: String -> records.find { it.id == id }?.artist }
    return when {
        stored.startsWith("release:") -> libraryKey(LibraryKind.Album, stored.removePrefix("release:"))
        stored.startsWith("artist:") -> libraryKey(LibraryKind.Artist, stored.removePrefix("artist:").let { artistOf(it) ?: it })
        ':' in stored -> stored
        stored.startsWith("artist-") -> libraryKey(LibraryKind.Artist, stored.removePrefix("artist-").let { artistOf(it) ?: it })
        records.any { it.id == stored } -> libraryKey(LibraryKind.Album, stored)
        else -> libraryKey(LibraryKind.Track, stored)
    }
}
