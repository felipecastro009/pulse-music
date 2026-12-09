// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Resonance
// Derived from Prism by Yigder (https://github.com/Yigder/Prism) at 38b926d082, GPL-3.0-or-later:
//   app/src/main/java/com/prism/music/data/stream/StreamResolver.kt (resolve: visionOS then NewPipe ladder;
//   NewPipeDownloader: OkHttp downloader, 429 as ReCaptchaException)
// YouTube Music provider (DEC-RAES-013/016/017): debug only, behind BuildConfig.YTM_PILOT. Anonymous by default;
// stream resolution uses the signed-in session only when one exists (V16-11).
// Uses the NewPipeExtractor v0.26.5 library (GPL-3.0, https://github.com/TeamNewPipe/NewPipeExtractor) as the
// anonymous fallback of the Prism@38b926d082 ladder; the visionOS direct step derived from Prism is in VisionOs.kt.
package com.resonance.music

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

const val YTM_PREFIX = "ytm:"

data class YtmSong(
    val videoId: String, val title: String, val artists: List<String>, val album: String?, val seconds: Int,
    val thumbnail: String? = null, val artistId: String? = null, val albumId: String? = null
)

// Widest thumbnail offered (url to width; unknown width is negative). The URL is used as is, never resized up.
internal fun bestThumbnail(thumbnails: List<Pair<String, Int>>): String? =
    thumbnails.filter { it.first.isNotBlank() }.maxByOrNull { it.second }?.first

/** One audio format offered for a video; [drm] marks formats with DRM families, which are never played. */
data class YtmFormat(val url: String, val mimeType: String, val bitrate: Int, val drm: Boolean)

/** Network side of the provider; the app uses NewPipe, JVM tests use a fake (no real network). */
interface YouTubeMusicBackend {
    suspend fun search(query: String): List<YtmSong>
    suspend fun searchPlaylists(query: String): List<Record> = emptyList()
    suspend fun searchPodcasts(query: String): List<Record> = emptyList()
    suspend fun searchAlbums(query: String): List<Record> = emptyList()
    suspend fun searchArtists(query: String): List<Record> = emptyList()
    suspend fun artistArtwork(channelId: String): String? = null
    suspend fun artistChannelMeta(channelId: String): Pair<String?, String?> = artistArtwork(channelId) to null
    suspend fun artistPage(browseId: String): RemoteArtistPage? = null
    suspend fun artistPage(browseId: String, cookie: String?): RemoteArtistPage? = artistPage(browseId)
    suspend fun homeFeed(params: String? = null, cookie: String? = null): RemoteHomeFeed = RemoteHomeFeed()
    suspend fun podcastsFeed(cookie: String? = null): RemoteHomeFeed = RemoteHomeFeed()
    suspend fun accountPodcasts(cookie: String? = null): List<Record> = emptyList()
    suspend fun episodeContext(videoId: String): EpisodeContext? = null
    suspend fun moodsAndGenres(): List<RemoteMoodGenre> = emptyList()
    suspend fun genreTracks(title: String, params: String? = null): List<Track> = emptyList()
    suspend fun accountProfile(cookie: String? = null): AccountProfile? = null
    suspend fun accountHistory(cookie: String? = null): List<YtmSong> = emptyList()
    suspend fun accountPlaylists(cookie: String? = null): List<Record> = emptyList()
    suspend fun accountLikedSongs(cookie: String? = null): List<YtmSong> = emptyList()
    suspend fun accountAlbums(cookie: String? = null): List<Record> = emptyList()
    suspend fun accountArtists(cookie: String? = null): List<Record> = emptyList()
    suspend fun searchSuggestions(input: String, cookie: String? = null): List<String> = emptyList()
    suspend fun ytmLyrics(videoId: String, cookie: String? = null): String? = null
    suspend fun rateSong(videoId: String, liked: Boolean, cookie: String): Boolean = false
    suspend fun setSubscription(channelId: String, subscribe: Boolean, cookie: String): Boolean = false
    suspend fun createRemotePlaylist(title: String, videoIds: List<String>, cookie: String): String? = null
    suspend fun relatedTracks(videoId: String, cookie: String? = null): List<YtmSong> = emptyList()
    suspend fun playlist(id: String, cursor: CatalogCursor?): CatalogResult<RemotePlaylist> = CatalogResult.NotConfigured
    suspend fun playlist(id: String, cursor: CatalogCursor?, cookie: String?): CatalogResult<RemotePlaylist> = playlist(id, cursor)
    // [cookie] is the signed-in session (V16-11) or null for the anonymous path.
    suspend fun audioFormats(videoId: String, cookie: String? = null): List<YtmFormat>
    suspend fun videoStreams(videoId: String, cookie: String? = null): YtmVideoStreams? = null
}

data class YtmVideoStreams(val videoUrl: String, val audioUrl: String? = null)

// Mandatory filter (DEC-RAES-016): DRM formats are discarded, never decrypted.
internal fun YtmFormat.isProtected() = drm

class YouTubeMusicProvider(private val backend: YouTubeMusicBackend, private val session: () -> String? = { null }) : CatalogRepository {
    // No synchronous cache: synchronous members stay empty, searchTracks hits the backend.
    override val records = emptyList<Record>()
    override val tracks = emptyList<Track>()
    override fun entriesFor(record: Record) = emptyList<TrackEntry>()
    override fun tracksFor(record: Record) = emptyList<Track>()
    override fun search(query: String) = emptyList<Track>()
    override fun matches(query: String, metadata: String) = textMatches(query, metadata)

    // Songs become Tracks with a "ytm:" id so the playback engine knows to resolve them here.
    // The backend returns one page only: cursor and limit are ignored and next is always null.
    override suspend fun searchTracks(query: String, cursor: CatalogCursor?, limit: Int): CatalogResult<Track> = try {
        val songs = backend.search(query).distinctBy(YtmSong::videoId)
        if (songs.isEmpty()) CatalogResult.Empty else CatalogResult.Success(songs.map(::toTrack), null)
    } catch (e: CancellationException) {
        throw e
    } catch (_: IOException) {
        CatalogResult.Offline
    } catch (e: Exception) {
        CatalogResult.Failure(e.javaClass.simpleName)
    }

    override suspend fun searchReleases(query: String, cursor: CatalogCursor?, limit: Int): CatalogResult<Record> = catalogCall {
        if (cursor != null) return@catalogCall CatalogResult.Empty
        val records = backend.searchAlbums(query).distinctBy(Record::id).take(limit)
        if (records.isEmpty()) CatalogResult.Empty else CatalogResult.Success(records, null)
    }

    override suspend fun searchArtists(query: String, cursor: CatalogCursor?, limit: Int): CatalogResult<Record> = catalogCall {
        if (cursor != null) return@catalogCall CatalogResult.Empty
        val records = backend.searchArtists(query).distinctBy(Record::id).take(limit)
        if (records.isEmpty()) CatalogResult.Empty else CatalogResult.Success(records, null)
    }

    private val artistPageCache = ConcurrentHashMap<String, RemoteArtistPage>()
    private val songArtistIds = ConcurrentHashMap<String, String>()
    private val songAlbumIds = ConcurrentHashMap<String, String>()

    override fun artistIdFor(trackId: String): String? = songArtistIds[trackId]
    override fun albumIdFor(trackId: String): String? = songAlbumIds[trackId]

    override suspend fun artistPage(browseId: String): CatalogResult<RemoteArtistPage> = catalogCall {
        val cleanId = if (browseId.startsWith("MPLAUC")) browseId.removePrefix("MPLA") else browseId
        artistPageCache[cleanId]?.let { return@catalogCall CatalogResult.Success(listOf(it), null) }
        val cookie = session()?.takeIf(::hasYtmSession)
        val raw = backend.artistPage(cleanId, cookie) ?: return@catalogCall CatalogResult.Empty
        val needsChannelMeta = raw.artworkUrl == null || raw.description.isBlank()
        val channelMeta = if (needsChannelMeta) runCatching { backend.artistChannelMeta(cleanId) }.getOrNull() else null
        val resolvedArt = raw.artworkUrl
            ?: channelMeta?.first
            ?: raw.albums.firstOrNull { it.artworkUrl != null }?.artworkUrl
        val resolvedDesc = raw.description.ifBlank { channelMeta?.second.orEmpty() }
        val page = if (resolvedArt != raw.artworkUrl || resolvedDesc != raw.description) {
            raw.copy(artworkUrl = resolvedArt, description = resolvedDesc)
        } else raw
        if (page.songs.isNotEmpty()) {
            if (artistPageCache.size >= 64) artistPageCache.clear()
            artistPageCache[cleanId] = page
        }
        CatalogResult.Success(listOf(page), null)
    }

    override suspend fun resolveArtistPageByName(name: String): CatalogResult<RemoteArtistPage> = catalogCall {
        val candidates = backend.searchArtists(name)
        val match = candidates.firstOrNull { sameMusicCredit(it.artist, name) }
            ?: candidates.firstOrNull()
            ?: return@catalogCall CatalogResult.Empty
        when (val result = artistPage(match.id)) {
            is CatalogResult.Success -> {
                val page = result.items.single()
                val art = page.artworkUrl ?: match.artworkUrl
                if (art != page.artworkUrl) {
                    val upgraded = page.copy(artworkUrl = art)
                    artistPageCache[match.id] = upgraded
                    CatalogResult.Success(listOf(upgraded), null)
                } else result
            }
            else -> result
        }
    }

    private val cachedHomeFeeds = ConcurrentHashMap<String, RemoteHomeFeed>()

    fun clearCache() {
        cachedHomeFeeds.clear()
    }

    override suspend fun homeFeed(params: String?, forceRefresh: Boolean): RemoteHomeFeed {
        val cookie = session()?.takeIf(::hasYtmSession)
        val cacheKey = "${cookie != null}:${params.orEmpty()}"
        if (!forceRefresh) cachedHomeFeeds[cacheKey]?.let { return it }
        return try {
            backend.homeFeed(params, cookie).also { feed ->
                if (feed.shelves.isNotEmpty() || feed.releases.isNotEmpty() || feed.mixes.isNotEmpty() || feed.quickPicks.isNotEmpty()) {
                    if (cachedHomeFeeds.size >= 16) cachedHomeFeeds.clear()
                    cachedHomeFeeds[cacheKey] = feed
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            RemoteHomeFeed()
        }
    }

    override suspend fun podcastsFeed(forceRefresh: Boolean): RemoteHomeFeed {
        val cookie = session()?.takeIf(::hasYtmSession)
        val cacheKey = "podcasts:${cookie != null}"
        if (!forceRefresh) cachedHomeFeeds[cacheKey]?.let { return it }
        return try {
            val raw = backend.podcastsFeed(cookie)
            val marked = raw.copy(
                shelves = raw.shelves.map { shelf ->
                    shelf.copy(items = shelf.items.map { item ->
                        if (item is RemoteHomeItem.Song) RemoteHomeItem.Song(item.track.copy(isPodcast = true)) else item
                    })
                },
                quickPicks = raw.quickPicks.map { it.copy(isPodcast = true) }
            )
            val feed = if (marked.shelves.isNotEmpty() || marked.mixes.isNotEmpty() || marked.quickPicks.isNotEmpty()) {
                marked
            } else {
                val shows = searchPodcasts("podcast brasil").take(12)
                if (shows.isEmpty()) RemoteHomeFeed()
                else RemoteHomeFeed(
                    shelves = listOf(RemoteHomeShelf("Podcasts em destaque", null, shows.map { RemoteHomeItem.Playlist(it) })),
                    mixes = shows
                )
            }
            if (feed.shelves.isNotEmpty() || feed.mixes.isNotEmpty()) {
                if (cachedHomeFeeds.size >= 16) cachedHomeFeeds.clear()
                cachedHomeFeeds[cacheKey] = feed
            }
            feed
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            RemoteHomeFeed()
        }
    }

    override suspend fun accountPodcasts(): List<Record> {
        val cookie = session()?.takeIf(::hasYtmSession) ?: return emptyList()
        return try {
            backend.accountPodcasts(cookie).distinctBy(Record::id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun searchPodcasts(query: String): List<Record> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        return try {
            backend.searchPodcasts(clean)
                .filter { it.name.isNotBlank() && it.artworkUrl != null }
                .distinctBy(Record::id)
                .take(16)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun episodeContext(trackId: String): EpisodeContext? {
        if (!trackId.startsWith(YTM_PREFIX)) return null
        return try {
            backend.episodeContext(trackId.removePrefix(YTM_PREFIX))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    @Volatile private var cachedMoodsAndGenres: List<RemoteMoodGenre>? = null

    override suspend fun moodsAndGenres(): List<RemoteMoodGenre> {
        cachedMoodsAndGenres?.takeIf { it.isNotEmpty() }?.let { return it }
        val loaded = try {
            backend.moodsAndGenres()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        if (loaded.isNotEmpty()) cachedMoodsAndGenres = loaded
        return loaded
    }

    override suspend fun genreTracks(title: String, params: String?): List<Track> {
        val fromBackend = try {
            backend.genreTracks(title, params)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        if (fromBackend.size >= 8) return fromBackend
        val searched = when (val res = searchTracks(title, limit = 16)) {
            is CatalogResult.Success -> res.items
            else -> emptyList()
        }
        return (fromBackend + searched).distinctBy(Track::id).take(20)
    }

    override suspend fun accountProfile(): AccountProfile? {
        val cookie = session()?.takeIf(::hasYtmSession) ?: return null
        return try {
            backend.accountProfile(cookie)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun accountHistory(): List<Track> {
        val cookie = session()?.takeIf(::hasYtmSession) ?: return emptyList()
        return try {
            backend.accountHistory(cookie)
                .filter { it.thumbnail != null }
                .distinctBy(YtmSong::videoId)
                .map(::toTrack)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun accountPlaylists(): List<Record> {
        val cookie = session()?.takeIf(::hasYtmSession) ?: return emptyList()
        return try {
            backend.accountPlaylists(cookie).distinctBy(Record::id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun accountAlbums(): List<Record> {
        val cookie = session()?.takeIf(::hasYtmSession) ?: return emptyList()
        return try {
            backend.accountAlbums(cookie).distinctBy(Record::id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun accountArtists(): List<Record> {
        val cookie = session()?.takeIf(::hasYtmSession) ?: return emptyList()
        return try {
            backend.accountArtists(cookie).distinctBy(Record::id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun accountLikedSongs(): List<Track> {
        val cookie = session()?.takeIf(::hasYtmSession) ?: return emptyList()
        return try {
            backend.accountLikedSongs(cookie).distinctBy(YtmSong::videoId).map(::toTrack)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun searchSuggestions(input: String): List<String> {
        val trimmed = input.trim()
        if (trimmed.length < 2) return emptyList()
        val cookie = session()?.takeIf(::hasYtmSession)
        return try {
            backend.searchSuggestions(trimmed, cookie)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun ytmLyrics(trackId: String): String? {
        if (!trackId.startsWith(YTM_PREFIX)) return null
        val cookie = session()?.takeIf(::hasYtmSession)
        return try {
            backend.ytmLyrics(trackId.removePrefix(YTM_PREFIX), cookie)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun rateSong(trackId: String, liked: Boolean): Boolean {
        if (!trackId.startsWith(YTM_PREFIX)) return false
        val cookie = session()?.takeIf(::hasYtmSession) ?: return false
        return try {
            backend.rateSong(trackId.removePrefix(YTM_PREFIX), liked, cookie)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun setSubscription(channelId: String, subscribe: Boolean): Boolean {
        val clean = channelId.trim()
        if (clean.isBlank()) return false
        val cookie = session()?.takeIf(::hasYtmSession) ?: return false
        return try {
            backend.setSubscription(clean, subscribe, cookie)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun createRemotePlaylist(title: String, trackIds: List<String>): String? {
        val cookie = session()?.takeIf(::hasYtmSession) ?: return null
        val videoIds = trackIds.filter { it.startsWith(YTM_PREFIX) }.map { it.removePrefix(YTM_PREFIX) }
        return try {
            backend.createRemotePlaylist(title, videoIds, cookie)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun themeFeed(theme: String): RemoteHomeFeed {
        val key = "theme:${theme.trim().lowercase()}"
        cachedHomeFeeds[key]?.let { return it }
        val query = when (theme.lowercase()) {
            "relaxar" -> "relaxar chill acústico"
            "energia" -> "energia treino hits"
            "foco" -> "foco instrumental lo-fi"
            "mpb" -> "MPB clássicos"
            "samba" -> "Samba pagode"
            "jazz" -> "Jazz instrumental"
            "rock" -> "Rock clássico"
            else -> theme
        }
        return try {
            val (playlists, allSongs, albums) = coroutineScope {
                val pDef = async { backend.searchPlaylists(query).filter { it.artworkUrl != null }.distinctBy(Record::id).take(8) }
                val sDef = async { backend.search(query).filter { it.thumbnail != null }.distinctBy(YtmSong::videoId) }
                val aDef = async { backend.searchAlbums(query).filter { it.artworkUrl != null }.distinctBy(Record::id).take(8) }
                Triple(pDef.await(), sDef.await(), aDef.await())
            }
            val songs = allSongs.filter { it.seconds in 1..900 }.ifEmpty { allSongs }.take(6).map(::toTrack)
            val shelves = buildList {
                if (playlists.isNotEmpty()) add(RemoteHomeShelf("Mixes e playlists · $theme", null, playlists.map { RemoteHomeItem.Playlist(it) }))
                if (songs.isNotEmpty()) add(RemoteHomeShelf("Faixas em destaque · $theme", null, songs.map { RemoteHomeItem.Song(it) }, isSongRows = true))
                if (albums.isNotEmpty()) add(RemoteHomeShelf("Álbuns · $theme", null, albums.map { RemoteHomeItem.Album(it) }))
            }
            RemoteHomeFeed(shelves = shelves, releases = albums, mixes = playlists, quickPicks = songs).also { feed ->
                if (shelves.isNotEmpty()) {
                    if (cachedHomeFeeds.size >= 16) cachedHomeFeeds.clear()
                    cachedHomeFeeds[key] = feed
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            RemoteHomeFeed()
        }
    }

    override suspend fun recommendations(trackId: String): List<Track> {
        if (!trackId.startsWith(YTM_PREFIX)) return emptyList()
        val cookie = session()?.takeIf(::hasYtmSession)
        return try {
            backend.relatedTracks(trackId.removePrefix(YTM_PREFIX), cookie)
                .filter { YTM_PREFIX + it.videoId != trackId }
                .distinctBy(YtmSong::videoId)
                .map(::toTrack)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun curatedRecommendations(
        seeds: List<Track>,
        excludeIds: Set<String>,
        limit: Int
    ): List<Track> {
        val chosen = seeds.filter { it.id.startsWith(YTM_PREFIX) }
            .distinctBy { it.artistLabel.trim().lowercase().ifBlank { it.id } }
            .take(3)
        if (chosen.isEmpty()) return emptyList()
        val buckets = coroutineScope {
            val nextBuckets = chosen.map { seed ->
                async { recommendations(seed.id).filter { it.record.artworkUrl != null } }
            }
            val relatedArtistBucket = async {
                val leadArtist = chosen.firstOrNull()?.artists?.firstOrNull(String::isNotBlank) ?: return@async emptyList()
                val cachedArtistId = chosen.firstOrNull()?.id?.let(::artistIdFor)
                val page = (if (cachedArtistId != null) artistPage(cachedArtistId) else resolveArtistPageByName(leadArtist))
                    .let { (it as? CatalogResult.Success)?.items?.singleOrNull() }
                    ?: return@async emptyList()
                val seedArtistKeys = chosen.mapTo(mutableSetOf()) { it.artistLabel.trim().lowercase() }
                val similar = page.relatedArtists
                    .filter { it.artist.trim().lowercase() !in seedArtistKeys }
                    .take(2)
                coroutineScope {
                    similar.map { rel ->
                        async {
                            ((artistPage(rel.id) as? CatalogResult.Success)?.items?.singleOrNull()?.songs.orEmpty())
                                .filter { it.record.artworkUrl != null }
                                .take(2)
                        }
                    }.flatMap { it.await() }
                }
            }
            nextBuckets.map { it.await() } + listOf(relatedArtistBucket.await())
        }
        val seedIds = chosen.mapTo(mutableSetOf(), Track::id)
        val blocked = excludeIds + seedIds
        val interleaved = mutableListOf<Track>()
        val maxLen = buckets.maxOfOrNull(List<Track>::size) ?: 0
        for (i in 0 until maxLen) {
            for (b in buckets) {
                if (i < b.size) interleaved += b[i]
            }
        }
        val seenIds = mutableSetOf<String>()
        val seenArtists = mutableSetOf<String>()
        val primary = mutableListOf<Track>()
        val fallback = mutableListOf<Track>()
        for (t in interleaved) {
            if (!seenIds.add(t.id)) continue
            if (t.id in blocked) continue
            val artistKey = t.artistLabel.trim().lowercase()
            if (artistKey.isBlank() || seenArtists.add(artistKey)) primary += t
            else fallback += t
            if (primary.size >= limit) break
        }
        return (primary + fallback).take(limit)
    }

    override suspend fun searchPlaylists(query: String): CatalogResult<Record> = catalogCall {
        val records = backend.searchPlaylists(query).distinctBy(Record::id)
        if (records.isEmpty()) CatalogResult.Empty else CatalogResult.Success(records, null)
    }

    override suspend fun playlist(id: String, cursor: CatalogCursor?): CatalogResult<RemotePlaylist> =
        catalogCall { backend.playlist(id, cursor, session()?.takeIf(::hasYtmSession)) }

    private suspend fun <T> catalogCall(load: suspend () -> CatalogResult<T>): CatalogResult<T> = try {
        load()
    } catch (e: CancellationException) {
        throw e
    } catch (_: IOException) {
        CatalogResult.Offline
    } catch (e: Exception) {
        CatalogResult.Failure(e.javaClass.simpleName)
    }

    suspend fun videoStreams(trackId: String): YtmVideoStreams? {
        if (!trackId.startsWith(YTM_PREFIX)) return null
        return try {
            backend.videoStreams(trackId.removePrefix(YTM_PREFIX), session()?.takeIf(::hasYtmSession))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    // Audio URL chosen according to the user's [AudioQuality] preference, or null on failure.
    suspend fun streamUrl(track: Track, quality: AudioQuality = AudioQuality.High): String? =
        streamFormat(track, quality)?.url

    suspend fun streamFormat(track: Track, quality: AudioQuality = AudioQuality.High): YtmFormat? {
        if (!track.id.startsWith(YTM_PREFIX)) return null
        val formats = try {
            backend.audioFormats(track.id.removePrefix(YTM_PREFIX), session()?.takeIf(::hasYtmSession))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        val valid = formats
            .filterNot { it.isProtected() }
            .filter { isSafeHttpsUrl(it.url) }
        if (valid.isEmpty()) return null
        return when (quality) {
            AudioQuality.High -> valid.maxByOrNull { it.bitrate }
            AudioQuality.Normal -> valid.filter { it.bitrate <= 135_000 }.maxByOrNull { it.bitrate }
                ?: valid.minByOrNull { it.bitrate }
            AudioQuality.DataSaver -> valid.filter { it.bitrate >= 40_000 }.minByOrNull { it.bitrate }
                ?: valid.minByOrNull { it.bitrate }
        }
    }

    private fun isSafeHttpsUrl(raw: String): Boolean {
        val uri = runCatching { java.net.URI(raw) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
    }

    private fun toTrack(song: YtmSong): Track {
        val trackId = YTM_PREFIX + song.videoId
        if (songArtistIds.size >= 512) songArtistIds.clear()
        if (songAlbumIds.size >= 512) songAlbumIds.clear()
        song.artistId?.let { songArtistIds[trackId] = it }
        song.albumId?.let { songAlbumIds[trackId] = it }
        val artist = song.artists.joinToString(", ")
        val record = Record(song.albumId ?: "ytm-album:${song.videoId}", song.album.orEmpty(), artist, "", ArtKey.Night, song.thumbnail)
        return Track(trackId, song.title, record, song.seconds, song.artists,
            artwork = record.art.takeIf { record.artworkUrl != null })
    }
}

// Pilot switch read when MusicModel is created; instrumented tests can turn it off so gates never reach the network.
internal var youTubeMusicPilot = BuildConfig.YTM_PILOT

// Null when the flag is off (always in release): Buscar and playback keep the simulated catalog.
fun youTubeMusicSource(
    enabled: Boolean = youTubeMusicPilot,
    session: () -> String? = { null },
    backend: () -> YouTubeMusicBackend = { NewPipeBackend }
): YouTubeMusicProvider? = if (enabled) YouTubeMusicProvider(backend(), session) else null

// Real backend: NewPipe's YouTube service (anonymous; NewPipe deciphers sig and n itself, authorized in debug by DEC-RAES-016).
internal object NewPipeBackend : YouTubeMusicBackend {
    init { org.schabi.newpipe.extractor.NewPipe.init(OkHttpDownloader()) }
    private val innerTube = InnerTubeClient(AUTH_HTTP)

    private inline fun <T> safeOrEmpty(block: () -> List<T>): List<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    override suspend fun search(query: String): List<YtmSong> {
        val fromInnerTube = safeOrEmpty {
            innerTube.search(query, InnerTubeClient.FILTER_SONGS)
                .findAll("musicResponsiveListItemRenderer")
                .mapNotNull { InnerTubeParser.parseSong(it) }
        }
        if (fromInnerTube.isNotEmpty()) return fromInnerTube
        return withContext(Dispatchers.IO) {
            val service = org.schabi.newpipe.extractor.ServiceList.YouTube
            val handler = service.searchQHFactory.fromQuery(
                query, listOf(org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory.MUSIC_SONGS), ""
            )
            val extractor = service.getSearchExtractor(handler)
            extractor.fetchPage()
            extractor.initialPage.items.filterIsInstance<org.schabi.newpipe.extractor.stream.StreamInfoItem>().mapNotNull { item ->
                val id = runCatching { service.streamLHFactory.getId(item.url) }.getOrNull() ?: return@mapNotNull null
                YtmSong(id, item.name, listOfNotNull(item.uploaderName?.takeIf(String::isNotBlank)), null, item.duration.coerceAtLeast(0L).toInt(),
                    bestThumbnail(item.thumbnails.map { it.url to it.width }))
            }
        }
    }

    override suspend fun searchPlaylists(query: String): List<Record> {
        val fromInnerTube = safeOrEmpty {
            innerTube.search(query, InnerTubeClient.FILTER_PLAYLISTS)
                .findAll("musicResponsiveListItemRenderer")
                .mapNotNull { InnerTubeParser.parseCollectionRow(it, albumsOnly = false) }
        }
        if (fromInnerTube.isNotEmpty()) return fromInnerTube
        return searchCollections(query, YoutubeSearchQueryHandlerFactory.MUSIC_PLAYLISTS)
    }

    override suspend fun searchAlbums(query: String): List<Record> {
        val fromInnerTube = safeOrEmpty {
            innerTube.search(query, InnerTubeClient.FILTER_ALBUMS)
                .findAll("musicResponsiveListItemRenderer")
                .mapNotNull { InnerTubeParser.parseCollectionRow(it, albumsOnly = true) }
        }
        if (fromInnerTube.isNotEmpty()) return fromInnerTube
        return searchCollections(query, YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS)
    }

    override suspend fun searchArtists(query: String): List<Record> {
        val fromInnerTube = safeOrEmpty {
            innerTube.search(query, InnerTubeClient.FILTER_ARTISTS)
                .findAll("musicResponsiveListItemRenderer")
                .mapNotNull { InnerTubeParser.parseArtistRow(it) }
        }
        if (fromInnerTube.isNotEmpty()) return fromInnerTube
        return withContext(Dispatchers.IO) {
            val service = ServiceList.YouTube
            val extractor = service.getSearchExtractor(query, listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS), "")
            extractor.fetchPage()
            extractor.initialPage.items.filterIsInstance<ChannelInfoItem>().mapNotNull { item ->
                val id = runCatching { service.channelLHFactory.getId(item.url) }.getOrNull()
                    ?.substringAfterLast('/')?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                Record(id, "", item.name, "", ArtKey.Night,
                    bestThumbnail(item.thumbnails.map { it.url to it.width }))
            }
        }
    }

    override suspend fun artistPage(browseId: String): RemoteArtistPage? = artistPage(browseId, cookie = null)

    override suspend fun artistPage(browseId: String, cookie: String?): RemoteArtistPage? = try {
        val cleanId = if (browseId.startsWith("MPLAUC")) browseId.removePrefix("MPLA") else browseId
        val res = innerTube.browse(cleanId, cookie = cookie)
        var page = InnerTubeParser.parseArtistPage(cleanId, res)
        if (page.songs.isEmpty() && cookie != null) {
            val anon = runCatching { innerTube.browse(cleanId, cookie = null) }.getOrNull()
            if (anon != null) {
                val anonPage = InnerTubeParser.parseArtistPage(cleanId, anon)
                if (anonPage.songs.isNotEmpty() || (page.name.isBlank() && anonPage.name.isNotBlank())) {
                    page = anonPage.copy(
                        name = anonPage.name.ifBlank { page.name },
                        artworkUrl = anonPage.artworkUrl ?: page.artworkUrl,
                        description = anonPage.description.ifBlank { page.description },
                        albums = anonPage.albums.ifEmpty { page.albums },
                        relatedArtists = anonPage.relatedArtists.ifEmpty { page.relatedArtists }
                    )
                }
            }
        }
        // If the artist overview shelf didn't inline songs, follow the "Songs" shelf browseId or fall back to search.
        if (page.songs.isEmpty()) {
            val songsShelfId = res.findAll("musicShelfRenderer")
                .firstNotNullOfOrNull { it.str("bottomEndpoint", "browseEndpoint", "browseId") }
            val shelfSongs = if (!songsShelfId.isNullOrBlank()) {
                runCatching {
                    val shelfRes = innerTube.browse(songsShelfId, cookie = cookie)
                    InnerTubeParser.parseCollectionPage(songsShelfId, shelfRes).entries.map(TrackEntry::track)
                }.getOrDefault(emptyList())
            } else emptyList()
            val fallbackSongs = if (shelfSongs.isNotEmpty()) shelfSongs else if (page.name.isNotBlank()) {
                safeOrEmpty { search(page.name) }
                    .filter { s -> s.artists.any { sameMusicCredit(it, page.name) } }
                    .ifEmpty { safeOrEmpty { search(page.name) }.take(10) }
                    .take(15)
                    .map { s ->
                        val rec = Record(s.albumId ?: "ytm-album:${s.videoId}", s.album.orEmpty(),
                            s.artists.joinToString(", ").ifBlank { page.name }, "", ArtKey.Night, s.thumbnail)
                        Track(YTM_PREFIX + s.videoId, s.title, rec, s.seconds,
                            s.artists.ifEmpty { listOf(page.name) }, artwork = ArtKey.Night.takeIf { s.thumbnail != null })
                    }
            } else emptyList()
            if (fallbackSongs.isNotEmpty()) page = page.copy(songs = fallbackSongs)
        }
        if (page.name.isNotBlank() || page.songs.isNotEmpty() || page.albums.isNotEmpty()) page else null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    override suspend fun homeFeed(params: String?, cookie: String?): RemoteHomeFeed {
        val feed = fetchHomeFeed(params, cookie)
        return if (feed.shelves.isEmpty() && cookie != null) fetchHomeFeed(params, cookie = null) else feed
    }

    override suspend fun podcastsFeed(cookie: String?): RemoteHomeFeed {
        val feed = fetchBrowseFeed("FEmusic_podcasts", cookie)
        return if (feed.shelves.isEmpty() && cookie != null) fetchBrowseFeed("FEmusic_podcasts", cookie = null) else feed
    }

    private suspend fun fetchBrowseFeed(browseId: String, cookie: String?): RemoteHomeFeed {
        val pages = mutableListOf<kotlinx.serialization.json.JsonObject>()
        val first = try {
            innerTube.browse(browseId, cookie = cookie)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return RemoteHomeFeed()
        }
        pages += first
        val nextToken = InnerTubeParser.continuationToken(first)
        if (nextToken != null) {
            try {
                pages += innerTube.browseContinuation(nextToken, cookie = cookie)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        return InnerTubeParser.parseHomeFeed(pages)
    }

    override suspend fun searchPodcasts(query: String): List<Record> = runCatching {
        val res = innerTube.search(query, InnerTubeClient.FILTER_PODCASTS)
        val rows = res.findAll("musicResponsiveListItemRenderer").mapNotNull { InnerTubeParser.parsePodcastRow(it) }
        val cards = res.findAll("musicTwoRowItemRenderer").mapNotNull { InnerTubeParser.parseTwoRow(it) }
            .filter { it.second.id.startsWith("MPSPP") || it.second.genre.equals("Podcast", true) }
            .map { it.second }
        (rows + cards).distinctBy(Record::id)
    }.getOrDefault(emptyList())

    override suspend fun episodeContext(videoId: String): EpisodeContext? = withContext(Dispatchers.IO) {
        if (!SAFE_VIDEO_ID.matches(videoId)) return@withContext null
        runCatching {
            val info = org.schabi.newpipe.extractor.stream.StreamInfo.getInfo(
                org.schabi.newpipe.extractor.ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId"
            )
            val description = info.description?.content.orEmpty()
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(6_000)
                .takeIf(String::isNotBlank)

            val chapters = info.streamSegments.orEmpty().take(50).mapNotNull { seg ->
                val title = seg.title?.trim().orEmpty()
                if (title.isBlank()) return@mapNotNull null
                val s = seg.startTimeSeconds
                val time = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
                else "%d:%02d".format(s / 60, s % 60)
                "$time $title"
            }

            val subtitles = info.subtitles.orEmpty()
            val chosenSub = subtitles
                .filter { it.content.startsWith("https://") }
                .sortedWith(compareBy<org.schabi.newpipe.extractor.stream.SubtitlesStream> { it.isAutoGenerated })
                .firstOrNull()
            val transcript = chosenSub?.content?.let { subUrl ->
                runCatching {
                    val parsedUrl = subUrl.toHttpUrlOrNull() ?: return@runCatching null
                    val host = parsedUrl.host.lowercase(java.util.Locale.ROOT)
                    val allowedHost = parsedUrl.scheme == "https" && (
                        host == "youtube.com" || host.endsWith(".youtube.com") ||
                            host == "googlevideo.com" || host.endsWith(".googlevideo.com")
                        )
                    if (!allowedHost) return@runCatching null
                    val req = okhttp3.Request.Builder().url(parsedUrl).build()
                    AUTH_HTTP.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) return@use null
                        val source = res.body.source()
                        val maxBytes = 2L * 1024L * 1024L
                        source.request(maxBytes)
                        val bytes = source.buffer.readByteArray(minOf(source.buffer.size, maxBytes))
                        cleanSubtitleText(bytes.toString(Charsets.UTF_8))
                    }
                }.getOrNull()
            }

            if (description == null && chapters.isEmpty() && transcript == null) null
            else EpisodeContext(description = description, chapters = chapters, transcript = transcript)
        }.getOrNull()
    }

    private fun cleanSubtitleText(raw: String): String? {
        val cleaned = raw
            .replace(Regex("(?m)^WEBVTT.*$"), " ")
            .replace(Regex("(?m)^\\d{2}:\\d{2}:\\d{2}\\.\\d{3}\\s*-->.*$"), " ")
            .replace(Regex("(?m)^\\d{2}:\\d{2}\\.\\d{3}\\s*-->.*$"), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&quot;", "\"")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(90_000)
        return cleaned.takeIf { it.length >= 40 }
    }

    override suspend fun accountProfile(cookie: String?): AccountProfile? = runCatching {
        if (cookie == null || !hasYtmSession(cookie)) return@runCatching null
        val res = innerTube.accountMenu(cookie)
        InnerTubeParser.parseAccountProfile(res)
    }.getOrNull()

    override suspend fun moodsAndGenres(): List<RemoteMoodGenre> = runCatching {
        val res = innerTube.browse("FEmusic_moods_and_genres")
        InnerTubeParser.parseMoodsAndGenres(res)
    }.getOrDefault(emptyList())

    override suspend fun genreTracks(title: String, params: String?): List<Track> = runCatching {
        if (params.isNullOrBlank()) return@runCatching emptyList()
        val res = innerTube.browse("FEmusic_moods_and_genres_category", params = params)
        val parsed = InnerTubeParser.parseHomeFeed(listOf(res))
        val directSongs = parsed.shelves.flatMap { shelf ->
            shelf.items.filterIsInstance<RemoteHomeItem.Song>().map { it.track }
        }
        val firstPlaylistId = parsed.shelves.flatMap { it.items }
            .filterIsInstance<RemoteHomeItem.Playlist>()
            .firstOrNull()?.record?.id
            ?: parsed.mixes.firstOrNull()?.id
        val fromPlaylist = if (directSongs.size < 10 && firstPlaylistId != null) {
            when (val pl = playlist(firstPlaylistId, null)) {
                is CatalogResult.Success -> pl.items.firstOrNull()?.entries?.map { it.track }.orEmpty()
                else -> emptyList()
            }
        } else emptyList()
        (directSongs + fromPlaylist).distinctBy(Track::id).take(20)
    }.getOrDefault(emptyList())

    override suspend fun accountPodcasts(cookie: String?): List<Record> = runCatching {
        if (cookie == null || !hasYtmSession(cookie)) return@runCatching emptyList()
        innerTube.browse("FEmusic_library_podcasts", cookie = cookie)
            .findAll("musicTwoRowItemRenderer")
            .mapNotNull { InnerTubeParser.parseTwoRow(it) }
            .filter { (it.first == "playlist" || it.first == "album") && it.second.id != "LM" && it.second.id != "SE" }
            .map { it.second }
            .distinctBy(Record::id)
    }.getOrDefault(emptyList())

    private suspend fun fetchHomeFeed(params: String?, cookie: String?): RemoteHomeFeed {
        val pages = mutableListOf<kotlinx.serialization.json.JsonObject>()
        val first = try {
            innerTube.browse("FEmusic_home", params = params, cookie = cookie)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return RemoteHomeFeed()
        }
        pages += first
        val nextToken = InnerTubeParser.continuationToken(first)
        if (nextToken != null) {
            try {
                pages += innerTube.browseContinuation(nextToken, cookie = cookie)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        return InnerTubeParser.parseHomeFeed(pages)
    }

    override suspend fun accountHistory(cookie: String?): List<YtmSong> = runCatching {
        if (cookie == null || !hasYtmSession(cookie)) return@runCatching emptyList()
        innerTube.browse("FEmusic_history", cookie = cookie)
            .findAll("musicResponsiveListItemRenderer")
            .mapNotNull { InnerTubeParser.parseSong(it) }
    }.getOrDefault(emptyList())

    override suspend fun accountPlaylists(cookie: String?): List<Record> = runCatching {
        if (cookie == null || !hasYtmSession(cookie)) return@runCatching emptyList()
        innerTube.browse("FEmusic_liked_playlists", cookie = cookie)
            .findAll("musicTwoRowItemRenderer")
            .mapNotNull { InnerTubeParser.parseTwoRow(it) }
            .filter { it.first == "playlist" && it.second.id != "LM" && it.second.id != "SE" }
            .map { it.second }
    }.getOrDefault(emptyList())

    override suspend fun accountAlbums(cookie: String?): List<Record> = runCatching {
        if (cookie == null || !hasYtmSession(cookie)) return@runCatching emptyList()
        innerTube.browse("FEmusic_liked_albums", cookie = cookie)
            .findAll("musicTwoRowItemRenderer")
            .mapNotNull { InnerTubeParser.parseTwoRow(it) }
            .filter { it.first == "album" }
            .map { it.second }
    }.getOrDefault(emptyList())

    override suspend fun accountArtists(cookie: String?): List<Record> = runCatching {
        if (cookie == null || !hasYtmSession(cookie)) return@runCatching emptyList()
        fun parseArtists(res: kotlinx.serialization.json.JsonObject): List<Record> {
            val rows = res.findAll("musicResponsiveListItemRenderer").mapNotNull { InnerTubeParser.parseArtistRow(it) }
            val cards = res.findAll("musicTwoRowItemRenderer").mapNotNull { InnerTubeParser.parseTwoRow(it) }
                .filter { it.first == "artist" }.map { it.second }
            return (rows + cards).distinctBy(Record::id)
        }
        parseArtists(innerTube.browse("FEmusic_library_corpus_artists", cookie = cookie))
            .ifEmpty { parseArtists(innerTube.browse("FEmusic_library_subscriptions", cookie = cookie)) }
    }.getOrDefault(emptyList())

    override suspend fun accountLikedSongs(cookie: String?): List<YtmSong> = try {
        if (cookie == null || !hasYtmSession(cookie)) emptyList()
        else innerTube.browse("FEmusic_liked_videos", cookie = cookie)
            .findAll("musicResponsiveListItemRenderer")
            .mapNotNull { InnerTubeParser.parseSong(it) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    override suspend fun searchSuggestions(input: String, cookie: String?): List<String> = try {
        innerTube.searchSuggestions(input, cookie)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    override suspend fun ytmLyrics(videoId: String, cookie: String?): String? = try {
        if (!SAFE_VIDEO_ID.matches(videoId)) null
        else {
            val watch = InnerTubeParser.parseWatchPlaylist(innerTube.next(videoId = videoId, cookie = cookie))
            val browseId = watch.lyricsBrowseId ?: return null
            InnerTubeParser.parseYtmLyrics(innerTube.browse(browseId, cookie = cookie))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    override suspend fun rateSong(videoId: String, liked: Boolean, cookie: String): Boolean =
        if (!SAFE_VIDEO_ID.matches(videoId)) false
        else innerTube.rateSong(videoId, liked, cookie)

    override suspend fun setSubscription(channelId: String, subscribe: Boolean, cookie: String): Boolean =
        innerTube.setSubscription(channelId, subscribe, cookie)

    override suspend fun createRemotePlaylist(title: String, videoIds: List<String>, cookie: String): String? =
        innerTube.createRemotePlaylist(title, videoIds.filter { SAFE_VIDEO_ID.matches(it) }, cookie)

    override suspend fun relatedTracks(videoId: String, cookie: String?): List<YtmSong> = try {
        innerTube.next(videoId = videoId, cookie = cookie)
            .findAll("playlistPanelVideoRenderer")
            .mapNotNull { InnerTubeParser.parsePanelVideo(it) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    override suspend fun artistChannelMeta(channelId: String): Pair<String?, String?> = withContext(Dispatchers.IO) {
        runCatching {
            val service = ServiceList.YouTube
            val extractor = service.getChannelExtractor(service.channelLHFactory.fromId(channelId))
            extractor.fetchPage()
            val art = bestThumbnail(extractor.banners.map { it.url to it.width })
                ?: bestThumbnail(extractor.avatars.map { it.url to it.width })
            val bio = extractor.description?.trim()?.takeIf(String::isNotBlank)
            art to bio
        }.getOrDefault(null to null)
    }

    override suspend fun artistArtwork(channelId: String): String? = artistChannelMeta(channelId).first

    private suspend fun searchCollections(query: String, filter: String): List<Record> = withContext(Dispatchers.IO) {
        val service = ServiceList.YouTube
        val extractor = service.getSearchExtractor(query, listOf(filter), "")
        extractor.fetchPage()
        extractor.initialPage.items.filterIsInstance<PlaylistInfoItem>().mapNotNull { item ->
            val id = runCatching { service.playlistLHFactory.getId(item.url) }.getOrNull() ?: return@mapNotNull null
            Record(id, item.name, item.uploaderName.orEmpty(), "", ArtKey.Night,
                bestThumbnail(item.thumbnails.map { it.url to it.width }))
        }
    }

    // Page objects live only in the anonymous catalog adapter. The UI receives an opaque local cursor.
    private val SAFE_COLLECTION_ID = Regex("^[A-Za-z0-9_.-]{2,128}$")
    private data class PlaylistPage(val playlistId: String, val record: Record, val page: Page, val offset: Int)
    private val playlistPages = mutableMapOf<CatalogCursor, PlaylistPage>()

    override suspend fun playlist(id: String, cursor: CatalogCursor?): CatalogResult<RemotePlaylist> =
        playlist(id, cursor, cookie = null)

    override suspend fun playlist(id: String, cursor: CatalogCursor?, cookie: String?): CatalogResult<RemotePlaylist> {
        if (!SAFE_COLLECTION_ID.matches(id)) return CatalogResult.Empty
        // Dynamic YouTube Music mixes/radios (RDAMVM*, RDEM*, RDTMAK*, etc.) use `next`, not `browse("VLRD...")`.
        if (cursor == null && id.startsWith("RD") && !id.startsWith("RDCLAK")) {
            val watch = try {
                InnerTubeParser.parseWatchPlaylist(innerTube.next(playlistId = id, cookie = cookie))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (watch != null && watch.tracks.isNotEmpty()) {
                val firstTrack = watch.tracks.first()
                val rec = Record(id, firstTrack.title, firstTrack.artistLabel, "", ArtKey.Night, firstTrack.record.artworkUrl)
                val entries = watch.tracks.mapIndexed { idx, t -> TrackEntry("$id:$idx", t) }
                return CatalogResult.Success(listOf(RemotePlaylist(rec, entries)), null)
            }
        }
        if (cursor == null && (id == "LM" || id == "SE" || id.startsWith("MPREb_") || id.startsWith("MPSPP") || id.startsWith("OLAK") || id.startsWith("PL") || id.startsWith("RD") || id.startsWith("VL") || id.startsWith("FEmusic_"))) {
            val isDirectBrowse = id.startsWith("MPREb_") || id.startsWith("MPSPP") || id.startsWith("FEmusic_")
            val browseId = if (isDirectBrowse || id.startsWith("VL")) id else "VL$id"
            suspend fun fetchViaInnerTube(authCookie: String?): CatalogResult<RemotePlaylist>? = try {
                val res = innerTube.browse(browseId, cookie = authCookie)
                val first = InnerTubeParser.parseCollectionPage(id, res, offset = 0)
                if (first.entries.isNotEmpty()) {
                    val combined = first.entries.toMutableList()
                    var nextToken = InnerTubeParser.continuationToken(res)
                    var hops = 0
                    while (combined.size < 25 && nextToken != null && hops < 4) {
                        val contRes = runCatching { innerTube.browseContinuation(nextToken, cookie = authCookie) }.getOrNull() ?: break
                        val contParsed = InnerTubeParser.parseCollectionPage(id, contRes, offset = combined.size)
                        if (contParsed.entries.isEmpty()) {
                            nextToken = null
                            break
                        }
                        val before = combined.size
                        val existingIds = combined.mapTo(HashSet()) { it.track.id }
                        contParsed.entries.forEach { entry ->
                            if (existingIds.add(entry.track.id)) combined += entry
                        }
                        nextToken = InnerTubeParser.continuationToken(contRes)
                        if (combined.size == before) break
                        hops++
                    }
                    val token = nextToken?.let { CatalogCursor("it:${combined.size}:$it") }
                    CatalogResult.Success(listOf(first.copy(entries = combined)), token)
                } else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (isDirectBrowse && authCookie == null) throw e else null
            } catch (_: Exception) {
                null
            }
            val fromInnerTube = fetchViaInnerTube(cookie)
                ?: if (cookie != null) fetchViaInnerTube(null) else null
            if (fromInnerTube != null) return fromInnerTube
            if (isDirectBrowse) return CatalogResult.Empty
        }
        if (cursor != null && cursor.token.startsWith("it:")) {
            val rest = cursor.token.removePrefix("it:")
            val startOffset = rest.substringBefore(':').toIntOrNull() ?: 0
            var curToken: String? = rest.substringAfter(':', rest)
            return try {
                var baseRecord: Record? = null
                val combined = mutableListOf<TrackEntry>()
                val existingIds = HashSet<String>()
                var hops = 0
                while (combined.size < 25 && curToken != null && hops < 4) {
                    val res = innerTube.browseContinuation(curToken, cookie = cookie)
                    val parsed = InnerTubeParser.parseCollectionPage(id, res, offset = startOffset + combined.size)
                    if (baseRecord == null) baseRecord = parsed.record
                    if (parsed.entries.isEmpty()) {
                        curToken = null
                        break
                    }
                    val before = combined.size
                    parsed.entries.forEach { entry ->
                        if (existingIds.add(entry.track.id)) combined += entry
                    }
                    curToken = InnerTubeParser.continuationToken(res)
                    if (combined.size == before) break
                    hops++
                }
                val next = curToken
                    ?.takeIf { combined.isNotEmpty() }
                    ?.let { CatalogCursor("it:${startOffset + combined.size}:$it") }
                val rec = baseRecord ?: Record(id, "", "", "", ArtKey.Night, null)
                if (combined.isEmpty()) CatalogResult.Empty else CatalogResult.Success(listOf(RemotePlaylist(rec, combined)), next)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                throw e
            } catch (_: Exception) {
                CatalogResult.Empty
            }
        }
        return withContext(Dispatchers.IO) {
            val service = ServiceList.YouTube
            val previous = cursor?.let { synchronized(playlistPages) { playlistPages[it] } }
            if (cursor != null && previous?.playlistId != id) return@withContext CatalogResult.NotConfigured
            val extractor = service.getPlaylistExtractor(service.playlistLHFactory.fromId(id))
            val record = previous?.record ?: run {
                extractor.fetchPage()
                val title = runCatching { extractor.name }.getOrDefault("")
                val credit = runCatching { extractor.uploaderName }.getOrNull().orEmpty()
                val artwork = runCatching { bestThumbnail(extractor.thumbnails.map { it.url to it.width }) }.getOrNull()
                Record(id, title, credit, "", ArtKey.Night, artwork)
            }
            val page = if (previous == null) extractor.initialPage else extractor.getPage(previous.page)
            val offset = previous?.offset ?: 0
            val entries = page.items.mapIndexedNotNull { index, item: StreamInfoItem ->
                val videoId = runCatching { service.streamLHFactory.getId(item.url) }.getOrNull() ?: return@mapIndexedNotNull null
                val url = bestThumbnail(item.thumbnails.map { it.url to it.width })
                val artists = listOfNotNull(item.uploaderName?.takeIf(String::isNotBlank))
                val track = Track(YTM_PREFIX + videoId, item.name, record.copy(artworkUrl = url),
                    item.duration.coerceAtLeast(0L).toInt(), artists, artwork = ArtKey.Night.takeIf { url != null })
                TrackEntry("$id:${offset + index}", track)
            }
            val next = page.nextPage?.takeIf(Page::isValid)?.let {
                val nextOffset = offset + page.items.size
                val key = CatalogCursor("$id:$nextOffset")
                synchronized(playlistPages) {
                    if (playlistPages.size >= 64) playlistPages.remove(playlistPages.keys.first())
                    playlistPages[key] = PlaylistPage(id, record, it, nextOffset)
                }
                key
            }
            CatalogResult.Success(listOf(RemotePlaylist(record, entries)), next)
        }
    }

    private val visionOs = VisionOsClient(AUTH_HTTP)

    // Prism's ladder: visionOS direct first (no deciphering, signed in when there is a session), NewPipe (always
    // anonymous) when it gives no audio or fails.
    override suspend fun audioFormats(videoId: String, cookie: String?): List<YtmFormat> = withContext(Dispatchers.IO) {
        if (!SAFE_VIDEO_ID.matches(videoId)) return@withContext emptyList()
        val direct = try {
            visionOsAudio(visionOs.player(videoId, cookie))
        } catch (_: Exception) {
            emptyList()
        }
        direct.filterNot { it.isProtected() }.ifEmpty { newPipeFormats(videoId) }
    }

    private fun isAllowedVideoHost(rawUrl: String): Boolean {
        val parsed = rawUrl.toHttpUrlOrNull() ?: return false
        if (parsed.scheme != "https") return false
        val host = parsed.host.lowercase(java.util.Locale.ROOT)
        return host == "googlevideo.com" || host.endsWith(".googlevideo.com")
    }

    override suspend fun videoStreams(videoId: String, cookie: String?): YtmVideoStreams? = withContext(Dispatchers.IO) {
        if (!SAFE_VIDEO_ID.matches(videoId)) return@withContext null
        runCatching {
            val info = org.schabi.newpipe.extractor.stream.StreamInfo.getInfo(
                org.schabi.newpipe.extractor.ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId"
            )
            val progressive = org.schabi.newpipe.extractor.stream.DeliveryMethod.PROGRESSIVE_HTTP
            // Prefer adaptive 720p-1080p MP4 video-only + best audio for crisp quality and hardware decoding.
            val bestVideoOnly = info.videoOnlyStreams.orEmpty()
                .filter {
                    it.isUrl && it.deliveryMethod == progressive &&
                        isAllowedVideoHost(it.content) &&
                        it.format?.mimeType?.contains("mp4", ignoreCase = true) == true
                }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> {
                        val h = it.resolution.filter(Char::isDigit).toIntOrNull() ?: 0
                        if (h in 480..1080) h else h / 2
                    }
                )
                .firstOrNull()
            val bestAudio = info.audioStreams.orEmpty()
                .filter { it.isUrl && it.deliveryMethod == progressive && isAllowedVideoHost(it.content) }
                .maxByOrNull { it.averageBitrate }
            if (bestVideoOnly != null && bestAudio != null) {
                return@runCatching YtmVideoStreams(videoUrl = bestVideoOnly.content, audioUrl = bestAudio.content)
            }
            // Fallback to muxed progressive MP4 stream (contains both video and audio).
            val muxed = info.videoStreams.orEmpty()
                .filter { it.isUrl && it.deliveryMethod == progressive && isAllowedVideoHost(it.content) }
                .maxByOrNull { it.resolution.filter(Char::isDigit).toIntOrNull() ?: 0 }
            muxed?.let { YtmVideoStreams(videoUrl = it.content, audioUrl = null) }
        }.getOrNull()
    }

    private fun newPipeFormats(videoId: String): List<YtmFormat> {
        if (!SAFE_VIDEO_ID.matches(videoId)) return emptyList()
        val info = org.schabi.newpipe.extractor.stream.StreamInfo.getInfo(
            org.schabi.newpipe.extractor.ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId"
        )
        return info.audioStreams.map { stream ->
            YtmFormat(
                url = stream.content,
                mimeType = stream.format?.mimeType.orEmpty(),
                bitrate = stream.averageBitrate,
                // NewPipe exposes no DRM family; anything that is not a plain progressive URL is treated as protected.
                drm = !stream.isUrl || stream.deliveryMethod != org.schabi.newpipe.extractor.stream.DeliveryMethod.PROGRESSIVE_HTTP
            )
        }
    }
}

private val SAFE_VIDEO_ID = Regex("^[A-Za-z0-9_-]{6,32}$")

private val HTTP = okhttp3.OkHttpClient.Builder()
    .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
    .build()

// Dedicated client for authenticated YouTube/InnerTube calls: blocks redirects so Cookie headers never leak cross-host.
private val AUTH_HTTP = HTTP.newBuilder()
    .followRedirects(false)
    .followSslRedirects(false)
    .build()

// NewPipe Downloader over OkHttp 5.5.0. Requests and responses are never logged.
private class OkHttpDownloader : org.schabi.newpipe.extractor.downloader.Downloader() {
    private val client = HTTP

    override fun execute(request: org.schabi.newpipe.extractor.downloader.Request): org.schabi.newpipe.extractor.downloader.Response {
        val data = request.dataToSend()
        val body = data?.toRequestBody()
        val builder = okhttp3.Request.Builder().url(request.url()).method(request.httpMethod(), body)
        request.headers().forEach { (name, values) -> values.forEach { builder.addHeader(name, it) } }
        if (request.headers().keys.none { it.equals("User-Agent", ignoreCase = true) }) builder.header("User-Agent", USER_AGENT)
        client.newCall(builder.build()).execute().use { response ->
            if (response.code == 429) throw org.schabi.newpipe.extractor.exceptions.ReCaptchaException("reCaptcha", request.url())
            return org.schabi.newpipe.extractor.downloader.Response(
                response.code, response.message, response.headers.toMultimap(), response.body.string(), response.request.url.toString()
            )
        }
    }

    private companion object {
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
    }
}
