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
import kotlinx.coroutines.withContext
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException

const val YTM_PREFIX = "ytm:"

data class YtmSong(
    val videoId: String, val title: String, val artists: List<String>, val album: String?, val seconds: Int,
    val thumbnail: String? = null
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
    suspend fun searchAlbums(query: String): List<Record> = emptyList()
    suspend fun playlist(id: String, cursor: CatalogCursor?): CatalogResult<RemotePlaylist> = CatalogResult.NotConfigured
    // [cookie] is the signed-in session (V16-11) or null for the anonymous path.
    suspend fun audioFormats(videoId: String, cookie: String? = null): List<YtmFormat>
}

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
        val songs = backend.search(query)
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

    override suspend fun searchPlaylists(query: String): CatalogResult<Record> = catalogCall {
        val records = backend.searchPlaylists(query).distinctBy(Record::id)
        if (records.isEmpty()) CatalogResult.Empty else CatalogResult.Success(records, null)
    }

    override suspend fun playlist(id: String, cursor: CatalogCursor?): CatalogResult<RemotePlaylist> =
        catalogCall { backend.playlist(id, cursor) }

    private suspend fun <T> catalogCall(load: suspend () -> CatalogResult<T>): CatalogResult<T> = try {
        load()
    } catch (e: CancellationException) {
        throw e
    } catch (_: IOException) {
        CatalogResult.Offline
    } catch (e: Exception) {
        CatalogResult.Failure(e.javaClass.simpleName)
    }

    // Highest-bitrate unprotected audio URL, or null (the engine then marks the track as failed).
    suspend fun streamUrl(track: Track): String? {
        if (!track.id.startsWith(YTM_PREFIX)) return null
        val formats = try {
            backend.audioFormats(track.id.removePrefix(YTM_PREFIX), session()?.takeIf(::hasYtmSession))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        return formats.filterNot { it.isProtected() }.maxByOrNull { it.bitrate }?.url
    }

    private fun toTrack(song: YtmSong): Track {
        val artist = song.artists.joinToString(", ")
        val record = Record("ytm-album:${song.videoId}", song.album.orEmpty(), artist, "", ArtKey.Night, song.thumbnail)
        return Track(YTM_PREFIX + song.videoId, song.title, record, song.seconds, song.artists,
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

    override suspend fun search(query: String): List<YtmSong> = withContext(Dispatchers.IO) {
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

    override suspend fun searchPlaylists(query: String) =
        searchCollections(query, YoutubeSearchQueryHandlerFactory.MUSIC_PLAYLISTS)

    override suspend fun searchAlbums(query: String) =
        searchCollections(query, YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS)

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
    private data class PlaylistPage(val playlistId: String, val record: Record, val page: Page, val offset: Int)
    private val playlistPages = mutableMapOf<CatalogCursor, PlaylistPage>()

    override suspend fun playlist(id: String, cursor: CatalogCursor?): CatalogResult<RemotePlaylist> = withContext(Dispatchers.IO) {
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

    private val visionOs = VisionOsClient(HTTP)

    // Prism's ladder: visionOS direct first (no deciphering, signed in when there is a session), NewPipe (always
    // anonymous) when it gives no audio or fails.
    override suspend fun audioFormats(videoId: String, cookie: String?): List<YtmFormat> = withContext(Dispatchers.IO) {
        val direct = try {
            visionOsAudio(visionOs.player(videoId, cookie))
        } catch (_: Exception) {
            emptyList()
        }
        direct.filterNot { it.isProtected() }.ifEmpty { newPipeFormats(videoId) }
    }

    private fun newPipeFormats(videoId: String): List<YtmFormat> {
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

private val HTTP = okhttp3.OkHttpClient.Builder()
    .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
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
