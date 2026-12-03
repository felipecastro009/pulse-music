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
