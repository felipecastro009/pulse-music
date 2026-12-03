package com.resonance.music

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

// Fake transport only: no test reaches the network.
class YouTubeMusicProviderTest {
    private class FakeBackend(
        val songs: List<YtmSong> = emptyList(),
        val formats: List<YtmFormat> = emptyList(),
        val error: Exception? = null
    ) : YouTubeMusicBackend {
        val asked = mutableListOf<String>()
        val sessions = mutableListOf<String?>()
        override suspend fun search(query: String): List<YtmSong> { error?.let { throw it }; return songs }
        override suspend fun audioFormats(videoId: String, cookie: String?): List<YtmFormat> {
            asked += videoId; sessions += cookie; error?.let { throw it }; return formats
        }
    }

    // Synthetic placeholder, not a real cookie value.
    private val fakeSession = "SAPISID=placeholder"

    @Test fun streamUrlIsAnonymousWithoutSessionAndSignedInWithOne() = runBlocking {
        val track = Track("ytm:abc123", "Canção", Catalog.tracks.first().record, 201)
        val backend = FakeBackend(formats = listOf(YtmFormat("https://a/ok", "audio/mp4", 1, drm = false)))
        YouTubeMusicProvider(backend).streamUrl(track)
        YouTubeMusicProvider(backend) { "PREF=x" }.streamUrl(track)
        YouTubeMusicProvider(backend) { fakeSession }.streamUrl(track)
        assertEquals(listOf(null, null, fakeSession), backend.sessions)
    }

    private val song = YtmSong("abc123", "Canção", listOf("Artista"), "Álbum", 201)

    @Test fun searchMapsSongsToYtmTracks() = runBlocking {
        val result = YouTubeMusicProvider(FakeBackend(songs = listOf(song))).searchTracks("canção") as CatalogResult.Success
        val track = result.items.single()
        assertEquals("ytm:abc123", track.id)
        assertEquals("Canção", track.title)
        assertEquals("Artista", track.artistLabel)
        assertEquals(201, track.seconds)
    }

    // DEC-RAES-019: the official cover travels on the record; the generated art (ArtKey) stays as fallback and palette.
    @Test fun searchCarriesOfficialCoverAndKeepsGeneratedArt() = runBlocking {
        val withCover = song.copy(thumbnail = "https://img.invalid/cover")
        val tracks = (YouTubeMusicProvider(FakeBackend(songs = listOf(withCover, song))).searchTracks("x") as CatalogResult.Success).items
        assertEquals("https://img.invalid/cover", tracks[0].record.artworkUrl)
        assertNull(tracks[1].record.artworkUrl)
        assertEquals(ArtKey.Night, tracks[0].artwork)
    }

    @Test fun bestThumbnailPicksWidestWithoutResizing() {
        val thumbs = listOf("https://img.invalid/s" to 60, "https://img.invalid/l" to 544, "https://img.invalid/m" to 226)
        assertEquals("https://img.invalid/l", bestThumbnail(thumbs))
        assertEquals("https://img.invalid/u", bestThumbnail(listOf("https://img.invalid/u" to -1)))
        assertNull(bestThumbnail(emptyList()))
        assertNull(bestThumbnail(listOf("" to 544)))
    }

    @Test fun simulatedCatalogHasNoOfficialCover() {
        assertTrue(Catalog.records.all { it.artworkUrl == null })
        assertTrue(Catalog.tracks.all { it.record.artworkUrl == null })
        assertNull(youTubeMusicSource(enabled = false))
    }

    @Test fun searchFailuresBecomeFallbackStates() = runBlocking {
        assertEquals(CatalogResult.Empty, YouTubeMusicProvider(FakeBackend()).searchTracks("x"))
        assertEquals(CatalogResult.Offline, YouTubeMusicProvider(FakeBackend(error = IOException())).searchTracks("x"))
        assertTrue(YouTubeMusicProvider(FakeBackend(error = IllegalStateException())).searchTracks("x") is CatalogResult.Failure)
    }

    @Test fun streamUrlDiscardsProtectedFormatsAndPicksHighestBitrate() = runBlocking {
        val backend = FakeBackend(formats = listOf(
            YtmFormat("https://a/low", "audio/mp4", 48_000, drm = false),
            YtmFormat("https://a/drm", "audio/mp4", 256_000, drm = true),
            YtmFormat("https://a/high", "audio/webm", 160_000, drm = false)
        ))
        val provider = YouTubeMusicProvider(backend)
        val track = Track("ytm:abc123", "Canção", Catalog.tracks.first().record, 201)
        assertEquals("https://a/high", provider.streamUrl(track))
        assertEquals(listOf("abc123"), backend.asked)
    }

    @Test fun streamUrlIsNullWhenOnlyProtectedFailingOrNotYtm() = runBlocking {
        val track = Track("ytm:abc123", "Canção", Catalog.tracks.first().record, 201)
        assertNull(YouTubeMusicProvider(FakeBackend(formats = listOf(YtmFormat("https://a/drm", "audio/mp4", 1, drm = true)))).streamUrl(track))
        assertNull(YouTubeMusicProvider(FakeBackend(error = IOException())).streamUrl(track))
        val backend = FakeBackend(formats = listOf(YtmFormat("https://a/ok", "audio/mp4", 1, drm = false)))
        assertNull(YouTubeMusicProvider(backend).streamUrl(Catalog.tracks.first()))
        assertTrue(backend.asked.isEmpty())
    }

    @Test fun flagOffKeepsSimulatedCatalog() {
        assertNull(youTubeMusicSource(enabled = false) { error("backend must not be created") })
        assertEquals(BuildConfig.YTM_PILOT, youTubeMusicPilot)
    }

    @Test fun searchedTrackFeedsTheRealEngine() = runBlocking {
        val provider = YouTubeMusicProvider(FakeBackend(songs = listOf(song), formats = listOf(YtmFormat("https://a/ok", "audio/mp4", 1, drm = false))))
        val tracks = (provider.searchTracks("x") as CatalogResult.Success).items
        val loads = mutableListOf<String>()
        val transport = object : AudioTransport {
            override var onEnded: () -> Unit = {}
            override var onFailed: () -> Unit = {}
            override val positionMs = 0L
            override val durationMs = 0L
            override fun load(uri: String) { loads += uri }
            override fun play() {}
            override fun pause() {}
            override fun seekTo(ms: Long) {}
            override fun release() {}
        }
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val engine = TransportPlaybackEngine(scope, SimulatedPlaybackEngine(scope, Catalog, { 0L }, { false }), transport, provider::streamUrl)
        engine.play(tracks, tracks.first())
        assertEquals(listOf("https://a/ok"), loads)
        assertEquals(PlaybackPhase.Playing, engine.playback.value.phase)
    }
}
