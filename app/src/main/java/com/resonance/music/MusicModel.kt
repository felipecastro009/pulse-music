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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

enum class HomeModule(val key: String) {
    QuickGrid("quick_grid"),
    Stations("stations"),
    EditorialHero("editorial_hero"),
    Releases("releases"),
    Discovery("discovery"),
    MusicVideos("music_videos"),
    DailyDiscover("daily_discover"),
    Community("community");

    companion object {
        val defaultOrder: List<HomeModule> = listOf(
            QuickGrid, EditorialHero, Stations, Releases, Discovery, MusicVideos, DailyDiscover, Community
        )
        fun fromKey(key: String): HomeModule? = entries.firstOrNull { it.key == key }
    }
}

class MusicModel @JvmOverloads constructor(
    application: Application,
    val catalog: CatalogRepository = Catalog
) : AndroidViewModel(application), PlaybackController {
    // Library and playback stay on the simulated catalog; Buscar, Home releases and real detail pages consult MusicBrainz (debug pilot).
    private val simulatedFixture = catalog === AdversarialCatalog
    val remote: CatalogRepository? = if (simulatedFixture) null else remoteSearchSource()
    // Session memory cache: real records seen (titles for detail pages) and successful detail results; failures are retried.
    val remoteRecords = androidx.compose.runtime.mutableStateMapOf<String, Record>()
    internal val podcastEpisodeCache = java.util.concurrent.ConcurrentHashMap<String, Track>()
    internal val detailTracks = mutableMapOf<String, Track>()
    val remoteDetails = mutableMapOf<String, CatalogResult<*>>()
    // Home "Lançamentos em alta": null while loading; any non-Success keeps the simulated shelf with the fallback label.
    private val _trending = MutableStateFlow<CatalogResult<Record>?>(null)
    val trending = _trending.asStateFlow()
    private var trendingJob: Job? = null
    private val regionalReleases = mutableMapOf<String, CatalogResult.Success<Record>>()

    private val homePreferences = application.getSharedPreferences("home_preferences", 0)
    internal val homeFeedCache = HomeFeedDiskCache(application)
    internal val podcastSummaryCache = PodcastSummaryCache(File(application.noBackupFilesDir, "podcast-summaries"))
    private val failedPodcastSummaries = java.util.concurrent.ConcurrentHashMap.newKeySet<Pair<String, String>>()
    internal val playStats = MonthlyPlayStats(homePreferences)
    internal val podcastStore = PodcastStore(application.getSharedPreferences("podcasts_store", 0))
    private val _podcastsFeed = MutableStateFlow(RemoteHomeFeed())
    internal val podcastsFeed = _podcastsFeed.asStateFlow()
    private val _accountPodcasts = MutableStateFlow<List<Record>>(emptyList())
    internal val accountPodcasts = _accountPodcasts.asStateFlow()
    internal val personalMixes = mutableMapOf<String, PersonalMixSummary>()
    internal val stationSpecs = mutableMapOf<String, StationSpec>()
    internal val genreSpecs = mutableMapOf<String, GenreSpec>()

    // The account profile lives only in memory and is re-fetched at start (refreshAccountProfile).
    private val _accountProfile = MutableStateFlow<AccountProfile?>(null)
    internal val accountProfile = _accountProfile.asStateFlow()
    private var profileJob: Job? = null

    init {
        // Earlier builds kept name, handle and avatar in plaintext SharedPreferences: delete that file.
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            getApplication<Application>().deleteSharedPreferences("account_profile")
        }
    }

    internal fun refreshAccountProfile(signedIn: Boolean) {
        profileJob?.cancel()
        profileJob = null
        if (!signedIn) {
            _accountProfile.value = null
            accountLibraryJob?.cancel()
            accountLibraryLoaded = false
            _accountPlaylists.value = emptyList()
            _accountLikedSongs.value = emptyList()
            _accountAlbums.value = emptyList()
            _accountArtists.value = emptyList()
            _accountLibraryLoading.value = false
            return
        }
        val yt = youtube ?: return
        _accountProfile.update { it?.copy(isPremium = false) }
        profileJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val loaded = yt.accountProfile()
            if (loaded != null && ytmSession?.signedIn?.value != false) {
                _accountProfile.value = loaded
            }
        }
    }

    internal suspend fun loadPodcasts(signedIn: Boolean, forceRefresh: Boolean = false) {
        val yt = youtube ?: return
        if (!forceRefresh && _podcastsFeed.value.shelves.isNotEmpty()) return
        coroutineScope {
            val f = async { yt.podcastsFeed(forceRefresh) }
            val a = async { if (signedIn) yt.accountPodcasts() else emptyList() }
            val freshFeed = f.await()
            if (freshFeed.shelves.isNotEmpty() || forceRefresh) _podcastsFeed.value = freshFeed
            _accountPodcasts.value = a.await()
        }
    }
    private val _market = MutableStateFlow(homePreferences.getString("market", "BR").orEmpty())
    val market = _market.asStateFlow()
    // False until the user (or the welcome flow) stores a region; the welcome flow then suggests one from the system country.
    val marketChosen: Boolean get() = homePreferences.contains("market")
    private val _rhythms = MutableStateFlow(homePreferences.getStringSet("rhythms", emptySet()).orEmpty().toSet())
    val rhythms = _rhythms.asStateFlow()
    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(homePreferences.getString("theme_mode", ThemeMode.Dark.name).orEmpty()) }
            .getOrDefault(ThemeMode.Dark)
    )
    val themeMode = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        if (mode == _themeMode.value) return
        homePreferences.edit().putString("theme_mode", mode.name).apply()
        _themeMode.value = mode
    }

    private val _playerCoverStyle = MutableStateFlow(
        runCatching { PlayerCoverStyle.valueOf(homePreferences.getString("player_cover_style", PlayerCoverStyle.Studio.name).orEmpty()) }
            .getOrDefault(PlayerCoverStyle.Studio)
    )
    val playerCoverStyle = _playerCoverStyle.asStateFlow()

    fun setPlayerCoverStyle(style: PlayerCoverStyle) {
        if (style == _playerCoverStyle.value) return
        homePreferences.edit().putString("player_cover_style", style.name).apply()
        _playerCoverStyle.value = style
    }

    private val _audioQuality = MutableStateFlow(
        runCatching { AudioQuality.valueOf(homePreferences.getString("audio_quality", AudioQuality.High.name).orEmpty()) }
            .getOrDefault(AudioQuality.High)
    )
    val audioQuality = _audioQuality.asStateFlow()

    fun setAudioQuality(quality: AudioQuality) {
        if (quality == _audioQuality.value) return
        homePreferences.edit().putString("audio_quality", quality.name).apply()
        _audioQuality.value = quality
    }

    private val _skipSilence = MutableStateFlow(homePreferences.getBoolean("skip_silence", false))
    val skipSilence = _skipSilence.asStateFlow()

    fun setSkipSilence(enabled: Boolean) {
        if (enabled == _skipSilence.value) return
        homePreferences.edit().putBoolean("skip_silence", enabled).apply()
        _skipSilence.value = enabled
        transport?.setSkipSilence(enabled)
    }

    private val _equalizerPreset = MutableStateFlow(
        runCatching { EqualizerPreset.valueOf(homePreferences.getString("eq_preset", EqualizerPreset.Off.name).orEmpty()) }
            .getOrDefault(EqualizerPreset.Off)
    )
    val equalizerPreset = _equalizerPreset.asStateFlow()

    fun setEqualizerPreset(preset: EqualizerPreset) {
        if (preset == _equalizerPreset.value) return
        homePreferences.edit().putString("eq_preset", preset.name).apply()
        _equalizerPreset.value = preset
        transport?.setAudioEffects(preset, _normalizeLoudness.value)
    }

    private val _normalizeLoudness = MutableStateFlow(homePreferences.getBoolean("normalize_loudness", false))
    val normalizeLoudness = _normalizeLoudness.asStateFlow()

    fun setNormalizeLoudness(enabled: Boolean) {
        if (enabled == _normalizeLoudness.value) return
        homePreferences.edit().putBoolean("normalize_loudness", enabled).apply()
        _normalizeLoudness.value = enabled
        transport?.setAudioEffects(_equalizerPreset.value, enabled)
    }

    private val _crossfadeSeconds = MutableStateFlow(homePreferences.getInt("crossfade_seconds", 0).coerceIn(0, 12))
    val crossfadeSeconds = _crossfadeSeconds.asStateFlow()

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        if (clamped == _crossfadeSeconds.value) return
        homePreferences.edit().putInt("crossfade_seconds", clamped).apply()
        _crossfadeSeconds.value = clamped
        (engine as? TransportPlaybackEngine)?.crossfadeSeconds = clamped
    }

    private val _offlineOnlyMode = MutableStateFlow(homePreferences.getBoolean("offline_only_mode", false))
    val offlineOnlyMode = _offlineOnlyMode.asStateFlow()

    fun setOfflineOnlyMode(enabled: Boolean) {
        if (enabled == _offlineOnlyMode.value) return
        homePreferences.edit().putBoolean("offline_only_mode", enabled).apply()
        _offlineOnlyMode.value = enabled
    }


    private val _currentAudioInfo = MutableStateFlow<AudioStreamInfo?>(null)
    internal val currentAudioInfo = _currentAudioInfo.asStateFlow()

    private val _homeModuleOrder = MutableStateFlow(
        homePreferences.getString("home_module_order", null)
            ?.split(",")
            ?.mapNotNull(HomeModule::fromKey)
            ?.let { saved -> (saved + HomeModule.defaultOrder).distinct() }
            ?: HomeModule.defaultOrder
    )
    val homeModuleOrder = _homeModuleOrder.asStateFlow()

    private val _hiddenHomeModules = MutableStateFlow(
        homePreferences.getStringSet("home_hidden_modules", emptySet())
            .orEmpty()
            .mapNotNull(HomeModule::fromKey)
            .toSet()
    )
    val hiddenHomeModules = _hiddenHomeModules.asStateFlow()

    fun moveHomeModule(module: HomeModule, delta: Int) {
        val list = _homeModuleOrder.value.toMutableList()
        val idx = list.indexOf(module)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return
        list.removeAt(idx)
        list.add(target, module)
        _homeModuleOrder.value = list
        homePreferences.edit().putString("home_module_order", list.joinToString(",") { it.key }).apply()
    }

    fun toggleHomeModule(module: HomeModule) {
        val current = _hiddenHomeModules.value
        val next = if (module in current) current - module else current + module
        if (next.size >= HomeModule.entries.size) return // Keep at least one module visible
        _hiddenHomeModules.value = next
        homePreferences.edit().putStringSet("home_hidden_modules", next.mapTo(mutableSetOf()) { it.key }).apply()
    }

    fun resetHomeLayout() {
        _homeModuleOrder.value = HomeModule.defaultOrder
        _hiddenHomeModules.value = emptySet()
        homePreferences.edit()
            .remove("home_module_order")
            .remove("home_hidden_modules")
            .apply()
    }

    fun clearCaches() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            homeFeedCache.clear()
            podcastSummaryCache.clear()
            failedPodcastSummaries.clear()
        }
        ytm?.clearCache()
    }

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

    private val geminiKeyStore = if (simulatedFixture) null else GeminiKeyStore(application.noBackupFilesDir)
    @Volatile private var cachedGeminiKey: String? = null
    private val _geminiConfigured = MutableStateFlow(false)
    val geminiConfigured = _geminiConfigured.asStateFlow()

    init {
        if (geminiKeyStore != null) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val loaded = geminiKeyStore.read()
                cachedGeminiKey = loaded
                _geminiConfigured.value = loaded != null
            }
        }
    }

    fun geminiApiKey(): String? = cachedGeminiKey

    fun saveGeminiKey(apiKey: String): Boolean {
        val clean = apiKey.trim()
        val ok = geminiKeyStore?.write(clean) == true
        if (ok) {
            cachedGeminiKey = clean
            _geminiConfigured.value = true
        }
        return ok
    }

    fun clearGeminiKey() {
        cachedGeminiKey = null
        geminiKeyStore?.clear()
        _geminiConfigured.value = false
        _aiDiscoveryTracks.value = emptyList()
    }

    private val _accountPlaylists = MutableStateFlow<List<Record>>(emptyList())
    val accountPlaylists = _accountPlaylists.asStateFlow()
    private val _accountLikedSongs = MutableStateFlow<List<Track>>(emptyList())
    val accountLikedSongs = _accountLikedSongs.asStateFlow()
    private val _accountAlbums = MutableStateFlow<List<Record>>(emptyList())
    val accountAlbums = _accountAlbums.asStateFlow()
    private val _accountArtists = MutableStateFlow<List<Record>>(emptyList())
    val accountArtists = _accountArtists.asStateFlow()
    private val _accountLibraryLoading = MutableStateFlow(false)
    val accountLibraryLoading = _accountLibraryLoading.asStateFlow()
    private var accountLibraryLoaded = false
    private var accountLibraryJob: Job? = null

    internal data class SearchCacheEntry(
        val tracks: List<Track>,
        val albums: List<Record>,
        val artists: List<Record>,
        val playlists: CatalogResult<Record>?
    )
    internal val searchCache = LinkedHashMap<String, SearchCacheEntry>(16, 0.75f, true)
    internal var cachedGenres: List<RemoteMoodGenre> = emptyList()
    internal var lastHomeFeed: RemoteHomeFeed = RemoteHomeFeed()
    internal var lastAccountHistory: List<Track> = emptyList()
    internal var lastBasedOnTracks: List<Track> = emptyList()
    internal var lastHomeRefreshMs: Long = 0L

    fun ensureAccountLibraryLoaded(forceRefresh: Boolean = false) {
        if (!realPlayback || ytmSession?.signedIn?.value != true) {
            accountLibraryJob?.cancel()
            accountLibraryLoaded = false
            _accountPlaylists.value = emptyList()
            _accountLikedSongs.value = emptyList()
            _accountAlbums.value = emptyList()
            _accountArtists.value = emptyList()
            _accountLibraryLoading.value = false
            return
        }
        if (accountLibraryLoaded && !forceRefresh) return
        if (accountLibraryJob?.isActive == true) return
        val yt = youtube ?: return
        accountLibraryJob = viewModelScope.launch {
            _accountLibraryLoading.value = true
            try {
                coroutineScope {
                    val p = async { yt.accountPlaylists() }
                    val l = async { yt.accountLikedSongs() }
                    val a = async { yt.accountAlbums() }
                    val ar = async { yt.accountArtists() }
                    _accountPlaylists.value = p.await()
                    _accountLikedSongs.value = l.await()
                    _accountAlbums.value = a.await()
                    _accountArtists.value = ar.await()
                    accountLibraryLoaded = true
                }
            } finally {
                _accountLibraryLoading.value = false
            }
        }
    }

    private val _aiDiscoveryTracks = MutableStateFlow<List<Track>>(emptyList())
    internal val aiDiscoveryTracks = _aiDiscoveryTracks.asStateFlow()
    private var aiDiscoverySeedKey: String? = null

    internal suspend fun loadAiDiscovery(recentArtists: List<String>, languageTag: String, forceRefresh: Boolean = false) {
        val apiKey = geminiApiKey() ?: return
        val yt = youtube ?: return
        val key = recentArtists.take(5).joinToString("|")
        if (key.isBlank() || (!forceRefresh && key == aiDiscoverySeedKey && _aiDiscoveryTracks.value.isNotEmpty())) return
        val queries = GeminiClient.discoverOutsideBubble(apiKey, recentArtists, languageTag)
        if (queries.isEmpty()) return
        val tracks = coroutineScope {
            queries.take(8).map { q ->
                async {
                    val parts = q.split(" - ", limit = 2)
                    val queryObj = if (parts.size == 2) {
                        TrackMatchingEngine.MatchQuery(title = parts[1], artist = parts[0])
                    } else {
                        TrackMatchingEngine.MatchQuery(title = q, artist = "")
                    }
                    TrackMatchingEngine.resolveCached(queryObj) { searchStr ->
                        (yt.searchTracks(searchStr, limit = 5) as? CatalogResult.Success)?.items.orEmpty()
                    } ?: (yt.searchTracks(q, limit = 1) as? CatalogResult.Success)?.items?.firstOrNull()
                }
            }.map { it.await() }.filterNotNull().distinctBy(Track::id)
        }
        if (tracks.isNotEmpty()) {
            aiDiscoverySeedKey = key
            _aiDiscoveryTracks.value = tracks
        }
    }

    // Debug-only Google session (DEC-RAES-017); null when the login flag is off (always in release).
    val ytmSession: YouTubeMusicSession? = if (!simulatedFixture && youTubeMusicLogin) YouTubeMusicSession(KeystoreSessionStore(application.noBackupFilesDir), ::clearWebSession) else null
    // YouTube Music provider (debug flag YTM_PILOT, anonymous unless signed in); null keeps the simulated catalog.
    // Screens see only the CatalogRepository contract; the concrete provider stays here for stream resolution.
    private val ytm = if (simulatedFixture) null else youTubeMusicSource(session = { ytmSession?.cookie() }, region = { _market.value })
    val youtube: CatalogRepository? = ytm
    private val offlineDownloads = OfflineDownloadManager(application)
    // Real Media3 engine only when the debug flag is on; it plays downloaded local files first,
    // then "ytm:" tracks from the provider, and other tracks from filesDir/audio/<track id>.
    private val transport = if (!simulatedFixture && BuildConfig.REAL_PLAYBACK) Media3Transport(application) else null
    val realPlayback = transport != null
    private val engine: PlaybackController = SimulatedPlaybackEngine(viewModelScope, catalog, startEmpty = realPlayback).let { queue ->
        transport?.let { t ->
            t.setSkipSilence(_skipSilence.value)
            t.setAudioEffects(_equalizerPreset.value, _normalizeLoudness.value)
            t.onAudioFormatChanged = { live ->
                if (live != null) {
                    val prev = _currentAudioInfo.value
                    _currentAudioInfo.value = AudioStreamInfo(
                        codec = live.codec.ifBlank { prev?.codec.orEmpty() },
                        bitrateKbps = if (live.bitrateKbps > 0) live.bitrateKbps else (prev?.bitrateKbps ?: 0),
                        isOffline = live.isOffline
                    )
                }
            }
            TransportPlaybackEngine(viewModelScope, queue, t) { track ->
                val local = offlineDownloads.localUri(track.id)
                if (local != null) {
                    _currentAudioInfo.value = AudioStreamInfo("M4A", 0, isOffline = true)
                    local
                } else if (_offlineOnlyMode.value) {
                    _currentAudioInfo.value = null
                    null
                } else if (track.id.startsWith(YTM_PREFIX)) {
                    val fmt = ytm?.streamFormat(track, _audioQuality.value)
                    if (fmt != null) {
                        val mime = fmt.mimeType.lowercase()
                        val codec = when {
                            "opus" in mime -> "OPUS"
                            "mp4a" in mime || "aac" in mime || "mp4" in mime -> "AAC"
                            "webm" in mime -> "OPUS"
                            else -> "AUDIO"
                        }
                        _currentAudioInfo.value = AudioStreamInfo(codec, (fmt.bitrate / 1000).coerceAtLeast(0), isOffline = false)
                    } else {
                        _currentAudioInfo.value = null
                    }
                    fmt?.url
                } else {
                    _currentAudioInfo.value = AudioStreamInfo("LOCAL", 0, isOffline = true)
                    resolveLocalAudioUri(application.filesDir, track.id)
                }
            }.also {
                it.crossfadeSeconds = _crossfadeSeconds.value
                // 403/410 on a remote stream (e.g. a seek rejected by the client that issued the URL): re-resolve once,
                // skipping that client, so the ladder falls through to the seek-safe anonymous visionOS / ANDROID_VR path.
                it.recoverUri = { track, failedUri ->
                    if (!track.id.startsWith(YTM_PREFIX)) null else {
                        RejectedStreamClients.reject(track.id.removePrefix(YTM_PREFIX), googleVideoClient(failedUri))
                        ytm?.streamFormat(track, _audioQuality.value)?.url?.takeIf { url -> url != failedUri }
                    }
                }
            }
        } ?: queue
    }

    private val _sleepTimerSeconds = MutableStateFlow<Int?>(null)
    val sleepTimerSeconds = _sleepTimerSeconds.asStateFlow()
    private var sleepTimerJob: Job? = null

    private val _playbackSpeed = MutableStateFlow(1f)
    val playbackSpeed = _playbackSpeed.asStateFlow()
    private val _realDurationSeconds = MutableStateFlow(0)
    val realDurationSeconds = _realDurationSeconds.asStateFlow()
    private var resumeSeekJob: Job? = null

    init {
        if (transport != null) {
            PlaybackServiceBridge.onSkipNext = { next() }
            PlaybackServiceBridge.onSkipPrevious = { previous() }
            PlaybackServiceBridge.onSetPlaying = { wantPlay ->
                if (playback.value.playing != wantPlay) toggle()
            }
            PlaybackServiceBridge.onToggleLike = {
                val t = playback.value.track
                if (playback.value.hasStarted) save(libraryKey(LibraryKind.Track, t.id), t)
            }
            PlaybackServiceBridge.onSeekBySeconds = { seekBySeconds(it) }
            PlaybackServiceBridge.onPlayTrackById = { trackId ->
                viewModelScope.launch {
                    val pool = (offlineTracks.value + savedTracks.value + listeningHistory.value + catalog.tracks)
                        .distinctBy(Track::id)
                    val target = pool.firstOrNull { it.id == trackId } ?: return@launch
                    play(pool, target)
                }
            }
        }
        if (realPlayback) viewModelScope.launch {
            engine.keepAutoplayFilled(
                offlineOnly = offlineOnlyMode,
                dislikedIds = { dislikedTrackIds.value },
                earlySkippedIds = { sessionEarlySkippedIds.value }
            ) { trackId ->
                ytm?.recommendations(trackId).orEmpty()
            }
        }
        viewModelScope.launch {
            var lastSavedMs = 0L
            var lastTrackId: String? = null
            var wasPlaying = false
            combine(playback, progress) { state, frac -> state to frac }.collect { (state, frac) ->
                if (!state.hasStarted) {
                    _realDurationSeconds.value = 0
                    wasPlaying = false
                    return@collect
                }
                val track = state.track
                if (track.id != lastTrackId) {
                    lastTrackId = track.id
                    _realDurationSeconds.value = track.seconds
                }
                val realSec = ((transport?.durationMs ?: 0L) / 1_000L).toInt()
                if (realSec > 0 && realSec != _realDurationSeconds.value) {
                    _realDurationSeconds.value = realSec
                }
                if (!track.isPodcast && _playbackSpeed.value != 1f) {
                    setPlaybackSpeed(1f)
                }
                if (track.isPodcast && frac > 0f) {
                    val now = System.currentTimeMillis()
                    val justPaused = wasPlaying && !state.playing
                    if (justPaused || (state.playing && now - lastSavedMs >= 3_000L) || frac >= 0.95f) {
                        val effectiveTrack = if (realSec > 0 && track.seconds <= 0) track.copy(seconds = realSec) else track
                        podcastStore.saveProgress(effectiveTrack, frac)
                        lastSavedMs = now
                    }
                }
                wasPlaying = state.playing
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 3f)
        _playbackSpeed.value = clamped
        transport?.setSpeed(clamped)
    }

    fun seekBySeconds(deltaSeconds: Int) {
        val state = playback.value
        if (!state.hasStarted) return
        val realDuration = transport?.durationMs?.takeIf { it > 0L }
        val durationMs = realDuration ?: (state.track.seconds.coerceAtLeast(1) * 1_000L)
        val currentMs = if (realDuration != null) transport.positionMs else (progress.value * durationMs).toLong()
        val targetMs = (currentMs + deltaSeconds * 1_000L).coerceIn(0L, durationMs)
        seek((targetMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f))
    }

    fun playPodcastEpisode(episodes: List<Track>, episode: Track) {
        val normalized = episodes.map { if (it.isPodcast) it else it.copy(isPodcast = true) }
        val target = normalized.firstOrNull { it.id == episode.id } ?: episode.copy(isPodcast = true)
        val savedFrac = podcastStore.savedFraction(target.id)
        play(normalized, target)
        transport?.setSpeed(_playbackSpeed.value)
        resumeSeekJob?.cancel()
        if (savedFrac != null && savedFrac in 0.02f..0.94f) {
            resumeSeekJob = viewModelScope.launch {
                if (transport != null) {
                    repeat(30) {
                        if (transport.durationMs > 0L) {
                            seek(savedFrac)
                            return@launch
                        }
                        delay(150L)
                    }
                }
                seek(savedFrac)
            }
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes == null || minutes <= 0) {
            _sleepTimerSeconds.value = null
            return
        }
        _sleepTimerSeconds.value = minutes * 60
        sleepTimerJob = viewModelScope.launch {
            while ((_sleepTimerSeconds.value ?: 0) > 0) {
                kotlinx.coroutines.delay(1_000L)
                val next = (_sleepTimerSeconds.value ?: 1) - 1
                _sleepTimerSeconds.value = next.takeIf { it > 0 }
            }
            if (playback.value.playing) toggle()
        }
    }

    fun signOut() {
        profileJob?.cancel()
        profileJob = null
        ytmSession?.signOut()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            homeFeedCache.clear()
        }
        ytm?.clearCache()
        _accountProfile.value = null
        accountLibraryJob?.cancel()
        accountLibraryLoaded = false
        _accountPlaylists.value = emptyList()
        _accountAlbums.value = emptyList()
        _accountArtists.value = emptyList()
        _accountLibraryLoading.value = false
    }

    override fun onCleared() {
        profileJob?.cancel()
        sleepTimerJob?.cancel()
        resumeSeekJob?.cancel()
        PlaybackServiceBridge.onToggleLike = null
        PlaybackServiceBridge.onSeekBySeconds = null
        PlaybackServiceBridge.onPlayTrackById = null
        transport?.release()
    }
    override val playback get() = engine.playback
    override val progress get() = engine.progress
    override fun foreground(active: Boolean) {
        engine.foreground(active)
        if (!active) {
            trendingJob?.cancel()
            trendingJob = null
        } else {
            if (_trending.value == null) refreshTrending()
        }
    }
    // Source of the current playback; calls that do not name one (play, playEntries) leave it unknown.
    private val _playingFrom = MutableStateFlow<PlayingFrom?>(null)
    internal val playingFrom = _playingFrom.asStateFlow()
    internal fun playFrom(source: PlayingFrom?, tracks: List<Track>, track: Track? = null) {
        play(tracks, track)
        _playingFrom.value = source
    }
    internal fun playEntriesFrom(source: PlayingFrom?, entries: List<TrackEntry>, entryId: String? = null) {
        playEntries(entries, entryId)
        _playingFrom.value = source
    }
    override fun play(tracks: List<Track>, track: Track?) {
        _playingFrom.value = null
        engine.play(tracks, track)
    }
    override fun playEntries(entries: List<TrackEntry>, entryId: String?) {
        _playingFrom.value = null
        engine.playEntries(entries, entryId)
    }
    override fun playQueued(entryId: String) = engine.playQueued(entryId)
    override fun toggle() = engine.toggle()
    override fun next() = engine.next()
    override fun previous() = engine.previous()
    internal suspend fun generatePodcastSummary(track: Track, languageTag: String, force: Boolean): AiPodcastSummary? {
        val apiKey = geminiApiKey() ?: return null
        val key = track.id to languageTag
        return viewModelScope.async {
            podcastSummaryCache.getOrGenerate(track.id, languageTag, force) {
                if (!force && key in failedPodcastSummaries) return@getOrGenerate null
                if (BuildConfig.DEBUG) {
                    android.util.Log.d("PulseSummary", "Gemini summary requested")
                }
                val context = withTimeoutOrNull(15_000L) { youtube?.episodeContext(track.id) }
                val showName = track.record.name.ifBlank { track.artistLabel }
                GeminiClient.summarizeEpisode(apiKey, track.title, showName, context, languageTag).also {
                    if (it == null) failedPodcastSummaries.add(key) else failedPodcastSummaries.remove(key)
                }
            }
        }.await()
    }

    internal fun playPodcastExcerpt(trackId: String, startMs: Long): Boolean {
        val state = playback.value
        val duration = transport?.durationMs ?: return false
        if (!state.hasStarted || !state.track.isPodcast || state.track.id != trackId ||
            startMs !in 0 until duration ||
            state.phase !in setOf(PlaybackPhase.Playing, PlaybackPhase.Paused)
        ) return false
        seek(startMs / duration.toFloat())
        if (!state.playing) toggle()
        return true
    }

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

    init {
        // Declared after `saved` so the flow is not null while the class initialises.
        if (transport != null) {
            viewModelScope.launch {
                playback.combine(saved) { state, ids -> state.hasStarted && libraryKey(LibraryKind.Track, state.track.id) in ids }
                    .collect { PlaybackServiceBridge.currentLiked.value = it }
            }
        }
    }
    val savedTracks = favorites.map { entries -> entries.mapNotNull { it.snapshot?.let(::libraryTrack) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    internal val playlists = library.playlists().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val listeningHistory = library.history().map { entries -> entries.map { libraryTrack(it.snapshot) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val dislikedTrackIds = library.dislikedTrackIds().map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    private val _sessionEarlySkippedIds = MutableStateFlow<Set<String>>(emptySet())
    val sessionEarlySkippedIds = _sessionEarlySkippedIds.asStateFlow()
    private val _privateSession = MutableStateFlow(false)
    val privateSession = _privateSession.asStateFlow()

    fun setPrivateSession(enabled: Boolean) {
        _privateSession.value = enabled
    }

    fun toggleDislikeTrack(track: Track) {
        if (simulatedFixture) return
        val currentlyDisliked = track.id in dislikedTrackIds.value
        val artistKey = (track.artists.firstOrNull()?.ifBlank { track.artistLabel } ?: track.artistLabel).trim().lowercase()
        viewModelScope.launch {
            if (currentlyDisliked) {
                library.removeFeedback(track.id)
            } else {
                library.upsertFeedback(TrackFeedbackRow(track.id, artistKey, "DISLIKED", System.currentTimeMillis()))
            }
        }
        if (!currentlyDisliked && playback.value.hasStarted && playback.value.track.id == track.id) {
            next()
        }
    }

    private fun currentHourBucket(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMs }
        val period = cal.get(java.util.Calendar.HOUR_OF_DAY) / 6 // 0..3
        val dow = cal.get(java.util.Calendar.DAY_OF_WEEK)
        val weekend = dow == java.util.Calendar.SATURDAY || dow == java.util.Calendar.SUNDAY
        return period + if (weekend) 4 else 0
    }

    private fun currentSourceType(): String {
        val route = _playingFrom.value?.route.orEmpty()
        return when {
            route.startsWith("station/") || route.startsWith("genre/") -> "RADIO"
            route.startsWith("search") -> "SEARCH"
            route.startsWith("playlist/") || route.startsWith("ytm-playlist/") || route.startsWith("ytm-album/") -> "LIBRARY"
            route.isBlank() -> "AUTOPLAY"
            else -> "HOME"
        }
    }

    private val playbackStatePrefs = application.getSharedPreferences("playback_state", 0)

    private fun savePlaybackSnapshot(state: Playback, fraction: Float) {
        if (!state.hasStarted || state.queue.isEmpty() || simulatedFixture) return
        val windowStart = (state.index - 5).coerceAtLeast(0)
        val windowEnd = (state.index + 20).coerceAtMost(state.queue.size)
        val slice = state.queue.subList(windowStart, windowEnd)
        val arr = org.json.JSONArray()
        slice.forEach { t ->
            arr.put(org.json.JSONObject(t.librarySnapshot()).put("isPodcast", t.isPodcast))
        }
        val payload = org.json.JSONObject()
            .put("index", state.index - windowStart)
            .put("fraction", fraction.coerceIn(0f, 0.99f).toDouble())
            .put("queue", arr)
        _playingFrom.value?.let { src ->
            payload.put("fromLabel", src.label)
            if (src.route != null) payload.put("fromRoute", src.route)
        }
        playbackStatePrefs.edit().putString("last", payload.toString()).apply()
    }

    private fun restoreLastPlayback() {
        if (!realPlayback || simulatedFixture) return
        val raw = playbackStatePrefs.getString("last", null) ?: return
        runCatching {
            val obj = org.json.JSONObject(raw)
            val arr = obj.optJSONArray("queue") ?: return
            val tracks = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val isPod = item.optBoolean("isPodcast", false)
                    add(libraryTrack(item.toString()).copy(isPodcast = isPod))
                }
            }
            if (tracks.isEmpty()) return
            val idx = obj.optInt("index", 0).coerceIn(0, tracks.lastIndex)
            val frac = obj.optDouble("fraction", 0.0).toFloat().coerceIn(0f, 0.99f)
            val fromLabel = obj.optString("fromLabel", "").takeIf(String::isNotBlank)
            val fromRoute = obj.optString("fromRoute", "").takeIf(String::isNotBlank)
            if (fromLabel != null) _playingFrom.value = PlayingFrom.of(fromLabel, fromRoute)
            when (val eng = engine) {
                is TransportPlaybackEngine -> eng.restorePaused(tracks, idx, frac)
                is SimulatedPlaybackEngine -> eng.restorePaused(tracks, idx, frac)
            }
        }
    }

    init {
        restoreLastPlayback()
        viewModelScope.launch {
            playback.collect { state ->
                val active = state.hasStarted
                PulseAppWidgetProvider.updateAll(
                    application,
                    title = if (active) state.track.title else null,
                    artist = if (active) state.track.artistLabel else null,
                    playing = active && state.playing
                )
            }
        }
        if (realPlayback && !simulatedFixture) viewModelScope.launch {
            var lastSavedTrackId: String? = null
            var lastSavedAtMs = 0L
            playback.combine(progress) { state, fraction -> state to fraction }.collect { (state, fraction) ->
                if (!state.hasStarted || state.queue.isEmpty()) return@collect
                val now = System.currentTimeMillis()
                val trackChanged = state.track.id != lastSavedTrackId
                if (trackChanged || !state.playing || now - lastSavedAtMs >= 5_000L) {
                    lastSavedTrackId = state.track.id
                    lastSavedAtMs = now
                    savePlaybackSnapshot(state, fraction)
                }
            }
        }
        if (transport != null && !simulatedFixture) viewModelScope.launch {
            var activeEntryId: String? = null
            var activeTrack: Track? = null
            var activeStartedMs = 0L
            var activeMaxFraction = 0f
            var activeFlushed = false
            var lastEndedTrackId: String? = null
            var eventsSincePrune = 0

            suspend fun flushActiveSession(nowMs: Long) {
                val track = activeTrack ?: return
                if (activeFlushed || track.isPodcast) return
                activeFlushed = true
                val durationMs = (track.seconds.coerceAtLeast(1) * 1_000L)
                val playedMs = (durationMs * activeMaxFraction).toLong().coerceAtLeast(0L)
                val skippedEarly = playedMs in 1_000L until 30_000L && activeMaxFraction < 0.50f
                if (skippedEarly) {
                    _sessionEarlySkippedIds.value = (_sessionEarlySkippedIds.value + track.id).toList().takeLast(64).toSet()
                }
                if (_privateSession.value) return
                if (playedMs < 1_000L && activeMaxFraction < 0.02f) return
                val artistKey = (track.artists.firstOrNull()?.ifBlank { track.artistLabel } ?: track.artistLabel).trim().lowercase()
                library.insertPlayEvent(
                    PlayEventRow(
                        trackId = track.id,
                        artistKey = artistKey,
                        startedAtMs = activeStartedMs,
                        playedMs = playedMs,
                        durationMs = durationMs,
                        completionRatio = activeMaxFraction.coerceIn(0f, 1f),
                        skippedEarly = skippedEarly,
                        repeated = lastEndedTrackId == track.id,
                        hourBucket = currentHourBucket(activeStartedMs),
                        sourceType = currentSourceType()
                    )
                )
                lastEndedTrackId = track.id
                if (++eventsSincePrune >= 25) {
                    eventsSincePrune = 0
                    library.prunePlayEvents()
                }
            }

            playback.combine(progress) { state, fraction -> state to fraction }.collect { (state, fraction) ->
                if (!state.hasStarted || state.track.isPodcast) return@collect
                val now = System.currentTimeMillis()
                if (state.entryId != activeEntryId) {
                    flushActiveSession(now)
                    activeEntryId = state.entryId
                    activeTrack = state.track
                    activeStartedMs = now
                    activeMaxFraction = 0f
                    activeFlushed = false
                }
                if (state.playing && fraction > 0f) {
                    if (activeMaxFraction == 0f && !_privateSession.value) {
                        library.recordPlayback(LibraryHistory(state.track.id, state.track.librarySnapshot(), now))
                        playStats.recordPlay(state.track.id)
                    }
                    if (fraction > activeMaxFraction) activeMaxFraction = fraction
                    if (activeMaxFraction >= 0.85f && !activeFlushed) {
                        flushActiveSession(now)
                    }
                }
            }
        }
    }

    private val _recent = MutableStateFlow(preferences.getString("searches",
        if (BuildConfig.YTM_PILOT) "" else "Cidade à Meia-Noite\nLucas Veloso\nMostarda & Vinil").orEmpty().lines().filter(String::isNotBlank))
    private val _downloaded = MutableStateFlow(
        preferences.getStringSet("simulated-downloads", emptySet()).orEmpty().toSet()
    )
    val downloaded = if (realPlayback) offlineDownloads.downloadedIds else _downloaded.asStateFlow()
    val downloadingProgress = offlineDownloads.downloading
    val downloadsPaused = offlineDownloads.paused
    val offlineTracks = offlineDownloads.tracks
    val offlineBytes = offlineDownloads.totalBytes
    val recent = _recent.asStateFlow()
    fun save(id: String, track: Track? = null) {
        if (simulatedFixture) return
        val willSave = id !in saved.value
        viewModelScope.launch {
            library.toggleFavorite(LibraryFavorite(id, track?.librarySnapshot()))
            if (realPlayback && ytmSession?.signedIn?.value == true) {
                when {
                    id.startsWith("track:$YTM_PREFIX") -> {
                        ytm?.rateSong(id.removePrefix("track:"), willSave)
                    }
                    id.startsWith("artist:UC") -> {
                        ytm?.setSubscription(id.removePrefix("artist:"), willSave)
                    }
                }
            }
        }
    }

    internal fun playlistEntries(id: Long) = library.entries(id)
    fun addToPlaylist(id: Long, track: Track) {
        viewModelScope.launch { library.addEntry(LocalPlaylistEntry(playlistId = id, snapshot = track.librarySnapshot())) }
    }

    fun createPlaylist(name: String, track: Track) {
        if (name.isBlank()) return
        viewModelScope.launch { library.createPlaylistWithTrack(name.trim(), track.librarySnapshot()) }
    }

    internal val listeningInsights: kotlinx.coroutines.flow.StateFlow<ListeningInsightsSnapshot> =
        combine(library.observePlayEvents(), dislikedTrackIds) { events, disliked ->
            val hourBucket = (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) / 3).coerceIn(0, 7)
            UserTasteProfile.compute(events, dislikedTrackIds = disliked, currentHourBucket = hourBucket)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserTasteProfile.compute(emptyList()))

    internal fun startSmartRadio(seeds: List<Track>, mode: RadioGenerator.RadioMode, sourceLabel: String) {
        val yt = youtube ?: return
        viewModelScope.launch {
            val generated = RadioGenerator.generate(
                seeds = seeds,
                mode = mode,
                youtube = yt,
                insights = listeningInsights.value,
                existingQueue = playback.value.queue,
                dislikedIds = dislikedTrackIds.value
            )
            if (generated.isNotEmpty()) {
                _playingFrom.value = PlayingFrom(sourceLabel)
                play(generated, generated.first())
            }
        }
    }

    /** LGPD-compliant profile & library export (strictly excludes session cookies and API keys). */
    internal fun exportProfileJson(): String {
        val snap = listeningInsights.value
        val root = org.json.JSONObject()
            .put("exportedAtMs", System.currentTimeMillis())
            .put("totalListeningMs", snap.totalListeningMs)
            .put("totalPlays", snap.totalPlays)
            .put("completedPlays", snap.completedPlays)
            .put("uniqueArtists", snap.uniqueArtists)
            .put("peakHourBucket", snap.peakHourBucket)
            .put("favoritesCount", favorites.value.size)
            .put("historyCount", listeningHistory.value.size)
            .put("playlistsCount", playlists.value.size)
        val artistsArr = org.json.JSONArray()
        snap.topArtists.forEach { a: ArtistAffinity ->
            artistsArr.put(
                org.json.JSONObject()
                    .put("artist", a.artistKey)
                    .put("plays", a.playCount)
                    .put("affinity", a.combined.toDouble())
            )
        }
        root.put("topArtists", artistsArr)
        return root.toString(2)
    }

    internal fun clearTasteProfile() {
        viewModelScope.launch {
            library.clearPlayEvents()
            library.clearTrackFeedback()
        }
    }

    fun createEmptyPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { library.insertPlaylist(LocalPlaylist(name = name.trim())) }
    }

    internal suspend fun importSpotifyPlaylist(
        url: String,
        saveToYouTubeMusic: Boolean = false,
        onProgress: (done: Int, total: Int, playlistName: String) -> Unit = { _, _, _ -> }
    ): SpotifyImportResult {
        val (payload, err) = SpotifyPlaylistImporter.fetchPlaylist(url)
        if (err != null || payload == null) return SpotifyImportResult(error = err ?: SpotifyImportError.FetchFailed)
        val total = payload.tracks.size
        onProgress(0, total, payload.name)
        val matched = mutableListOf<Track>()
        val source = ytm
        payload.tracks.forEachIndexed { index, ref ->
            val found = if (source != null) {
                val matchQuery = TrackMatchingEngine.MatchQuery(
                    title = ref.title,
                    artist = ref.artist
                )
                TrackMatchingEngine.resolveCached(matchQuery) { searchStr ->
                    (source.searchTracks(searchStr, limit = 6) as? CatalogResult.Success)?.items.orEmpty()
                }
            } else {
                catalog.tracks.firstOrNull {
                    it.title.contains(ref.title, ignoreCase = true) ||
                        (ref.artist.isNotBlank() && it.artistLabel.contains(ref.artist, ignoreCase = true))
                }
            }
            if (found != null) matched += found
            onProgress(index + 1, total, payload.name)
        }
        if (matched.isEmpty()) {
            return SpotifyImportResult(playlistName = payload.name, matchedCount = 0, totalCount = total, error = SpotifyImportError.NoMatches)
        }
        val id = library.insertPlaylist(LocalPlaylist(name = payload.name))
        matched.forEach { track ->
            library.addEntry(LocalPlaylistEntry(playlistId = id, snapshot = track.librarySnapshot()))
        }
        if (saveToYouTubeMusic && realPlayback && ytmSession?.signedIn?.value == true) {
            val remoteId = ytm?.createRemotePlaylist(payload.name, matched.map(Track::id))
            if (remoteId != null) ensureAccountLibraryLoaded(forceRefresh = true)
        }
        return SpotifyImportResult(playlistName = payload.name, matchedCount = matched.size, totalCount = total)
    }

    internal fun reorderPlaylist(playlistId: Long, ordered: List<LocalPlaylistEntry>) {
        viewModelScope.launch { library.reorderEntries(playlistId, ordered) }
    }

    fun removePlaylistEntry(playlistId: Long, entryId: Long) {
        viewModelScope.launch { library.removeEntry(playlistId, entryId) }
    }

    fun toggleSimulatedDownload(id: String) {
        _downloaded.update { if (id in it) it - id else it + id }
        preferences.edit().putStringSet("simulated-downloads", _downloaded.value).apply()
    }

    fun toggleDownload(track: Track) {
        if (!realPlayback) {
            toggleSimulatedDownload(track.id)
            return
        }
        if (offlineDownloads.isDownloading(track.id)) {
            offlineDownloads.cancel(listOf(track.id))
        } else if (offlineDownloads.isDownloaded(track.id)) {
            offlineDownloads.remove(track.id)
        } else {
            viewModelScope.launch {
                offlineDownloads.download(track) { t ->
                    if (t.id.startsWith(YTM_PREFIX)) ytm?.streamUrl(t, _audioQuality.value) else null
                }
            }
        }
    }

    fun downloadTracks(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        if (!realPlayback) {
            val ids = tracks.filter(Track::available).map(Track::id).toSet()
            _downloaded.update { it + ids }
            preferences.edit().putStringSet("simulated-downloads", _downloaded.value).apply()
            return
        }
        viewModelScope.launch {
            offlineDownloads.downloadAll(tracks) { t ->
                if (t.id.startsWith(YTM_PREFIX)) ytm?.streamUrl(t, _audioQuality.value) else null
            }
        }
    }

    /** Cancels the running or queued downloads among [trackIds]; partial files are removed. No-op for simulated downloads. */
    fun cancelDownloads(trackIds: Collection<String>) {
        if (realPlayback) offlineDownloads.cancel(trackIds)
    }

    fun setDownloadsPaused(paused: Boolean) {
        if (realPlayback) offlineDownloads.setPaused(paused)
    }

    fun clearOfflineDownloads() {
        offlineDownloads.clearAll()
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

// Resolves local audio strictly inside filesDir/audio/ to prevent path traversal.
private val SAFE_LOCAL_TRACK_ID = Regex("^[A-Za-z0-9._-]+$")
internal fun resolveLocalAudioUri(filesDir: File, trackId: String): String? {
    if (!SAFE_LOCAL_TRACK_ID.matches(trackId) || ".." in trackId) return null
    val audioDir = File(filesDir, "audio").canonicalFile
    val candidate = File(audioDir, trackId).canonicalFile
    return candidate.takeIf { it.parentFile == audioDir && it.isFile }?.toURI()?.toString()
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
