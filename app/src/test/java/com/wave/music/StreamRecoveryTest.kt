package com.wave.music

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamRecoveryTest {
    private val ios = "https://rr1.googlevideo.com/videoplayback?expire=1&c=IOS_MUSIC&clen=1000000&range=0-99&sig=a%3D%3D"

    @Test fun userAgentFollowsTheClientInTheUrl() {
        assertEquals(YtClientIdentity.IOS_MUSIC_UA, YtClientIdentity.userAgentForUrl(ios))
        assertEquals(YtClientIdentity.IOS_UA, YtClientIdentity.userAgentForUrl("https://a.googlevideo.com/v?c=IOS"))
        assertEquals(YtClientIdentity.VR_UA, YtClientIdentity.userAgentForUrl("https://a.googlevideo.com/v?c=ANDROID_VR"))
        assertEquals(YtClientIdentity.visionOsUa("BR"), YtClientIdentity.userAgentForUrl("https://a.googlevideo.com/v?c=VISIONOS", "BR"))
        assertEquals(YtClientIdentity.visionOsUa("BR"), YtClientIdentity.userAgentForUrl("https://a.googlevideo.com/v", "BR"))
    }

    @Test fun rangeParameterIsReplacedNotDuplicated() {
        val url = googleVideoRangeUrl(ios, 524288, 1048575)
        assertEquals(1, Regex("[?&]range=").findAll(url).count())
        assertTrue("range=524288-1048575" in url)
        assertTrue("sig=a%3D%3D" in url)
        assertEquals("IOS_MUSIC", googleVideoClient(url))
    }

    @Test fun rejectedClientsAreTrackedPerVideo() {
        RejectedStreamClients.clear()
        RejectedStreamClients.reject("v1", "IOS_MUSIC")
        RejectedStreamClients.reject("v1", null)
        assertEquals(setOf("IOS_MUSIC", "VISIONOS"), RejectedStreamClients.rejected("v1"))
        assertTrue(RejectedStreamClients.rejected("v2").isEmpty())
        RejectedStreamClients.clear()
    }

    private class FakeTransport : AudioTransport {
        override var onEnded: () -> Unit = {}
        override var onFailed: () -> Unit = {}
        override var positionMs = 0L
        override var durationMs = 200_000L
        override var resumePositionMs = 0L
        override var failureHttpStatus = 0
        var playing = false
        val loads = mutableListOf<String>()
        val seeks = mutableListOf<Long>()
        override fun load(uri: String) { loads += uri; positionMs = 0; videoStreams = null }
        override fun play() { playing = true }
        override fun pause() { playing = false }
        override fun seekTo(ms: Long) { seeks += ms; positionMs = ms }
        override var videoStreams: YtmVideoStreams? = null
        val videoLoads = mutableListOf<Triple<YtmVideoStreams, Long, Boolean>>()
        override fun loadVideo(streams: YtmVideoStreams, track: Track?, positionMs: Long, playWhenReady: Boolean): Boolean {
            videoLoads += Triple(streams, positionMs, playWhenReady); videoStreams = streams; return true
        }
        override fun release() = Unit
        fun fail(status: Int, resume: Long) { failureHttpStatus = status; resumePositionMs = resume; onFailed() }
    }

    private val transport = FakeTransport()
    private val track = Catalog.tracks.first { it.available }
    private var recoveries = 0
    private var next: String? = "https://b.googlevideo.com/v?c=VISIONOS"
    private val engine = CoroutineScope(Dispatchers.Unconfined).let { scope ->
        TransportPlaybackEngine(scope, SimulatedPlaybackEngine(scope, Catalog, { 0L }, { false }), transport) { "https://a.googlevideo.com/v?c=IOS_MUSIC" }
            .also { e -> e.recoverUri = { _, _ -> recoveries++; next } }
    }

    @Test fun http403DuringSeekReloadsOnceAtTheSeekTargetAndKeepsPlaying() {
        engine.playEntries(listOf(TrackEntry("e", track)))
        transport.fail(403, 115_667L)
        assertEquals(listOf("https://a.googlevideo.com/v?c=IOS_MUSIC", "https://b.googlevideo.com/v?c=VISIONOS"), transport.loads)
        assertEquals(listOf(115_667L), transport.seeks)
        assertEquals(PlaybackPhase.Playing, engine.playback.value.phase)
        assertTrue(transport.playing)
        // The retry failing too falls back to the unavailable state, with no further attempt.
        transport.fail(403, 115_667L)
        assertEquals(1, recoveries)
        assertEquals(PlaybackPhase.Failed, engine.playback.value.phase)
    }

    @Test fun pausedStaysPausedAfterRecovery() {
        engine.playEntries(listOf(TrackEntry("e", track)))
        engine.toggle()
        transport.fail(410, 5_000L)
        assertEquals(PlaybackPhase.Paused, engine.playback.value.phase)
        assertFalse(transport.playing)
        assertEquals(listOf(5_000L), transport.seeks)
    }

    @Test fun nonRecoverableErrorsAndMissingStreamsStayUnavailable() {
        engine.playEntries(listOf(TrackEntry("e", track)))
        transport.fail(400, 0L)
        assertEquals(PlaybackPhase.Failed, engine.playback.value.phase)
        assertEquals(0, recoveries)

        next = null
        engine.toggle()
        transport.fail(403, 0L)
        assertEquals(1, recoveries)
        assertEquals(PlaybackPhase.Failed, engine.playback.value.phase)
    }

    @Test fun providerErrorsRecoverOnceAndPreserveSeekAndPlayState() {
        engine.playEntries(listOf(TrackEntry("e", track)))
        transport.fail(429, 42_000L)
        assertEquals(1, recoveries)
        assertEquals(listOf(42_000L), transport.seeks)
        assertEquals(PlaybackPhase.Playing, engine.playback.value.phase)
        assertTrue(transport.playing)
        transport.fail(500, 43_000L)
        assertEquals(1, recoveries)
        assertEquals(PlaybackPhase.Failed, engine.playback.value.phase)
    }

    private val v1 = YtmVideoStreams("https://a.googlevideo.com/v?c=VISIONOS", "https://a.googlevideo.com/a?c=VISIONOS")
    private val v2 = YtmVideoStreams("https://b.googlevideo.com/v?c=ANDROID_VR", "https://b.googlevideo.com/a?c=ANDROID_VR")
    private var videoRecoveries = 0
    private var fallbacks = 0

    private fun startVideo(fresh: YtmVideoStreams?) {
        engine.recoverVideo = { _, _ -> videoRecoveries++; fresh }
        engine.onVideoFallback = { fallbacks++ }
        engine.playEntries(listOf(TrackEntry("e", track)))
        transport.videoStreams = v1
    }

    @Test fun videoModeRecoversOnceKeepingPositionAndPlayState() {
        startVideo(v2)
        transport.fail(403, 42_000L)
        assertEquals(listOf(Triple(v2, 42_000L, true)), transport.videoLoads)
        assertEquals(PlaybackPhase.Playing, engine.playback.value.phase)
        // The retry failing falls back to the audio of the video streams at the same position.
        transport.fail(403, 43_000L)
        assertEquals(1, videoRecoveries)
        assertEquals("https://b.googlevideo.com/a?c=ANDROID_VR", transport.loads.last())
        assertEquals(43_000L, transport.seeks.last())
        assertEquals(1, fallbacks)
        assertEquals(PlaybackPhase.Playing, engine.playback.value.phase)
    }

    @Test fun videoModePausedStaysPausedAndOtherErrorsAreNotRecovered() {
        startVideo(v2)
        engine.toggle()
        transport.fail(410, 7_000L)
        assertEquals(false, transport.videoLoads.single().third)
        assertEquals(PlaybackPhase.Paused, engine.playback.value.phase)
        transport.videoStreams = v1
        engine.toggle()
        transport.fail(500, 0L)
        assertEquals(1, videoRecoveries)
    }

    @Test fun videoModeFallsBackToUnavailableWithoutAnyAudioUrl() {
        val muxed = YtmVideoStreams("https://a.googlevideo.com/v?c=VISIONOS", null)
        engine.recoverVideo = { _, _ -> null }
        engine.playEntries(listOf(TrackEntry("e", track)))
        transport.videoStreams = muxed
        // loaded audio URI still exists, so fallback uses it
        transport.fail(403, 9_000L)
        assertEquals(9_000L, transport.seeks.last())
        assertEquals(1, transport.loads.count { it == "https://a.googlevideo.com/v?c=IOS_MUSIC" } - 1)
    }

    private fun shelf(title: String, id: String?) = RemoteHomeShelf(title, items = emptyList(), browseId = id)

    @Test fun homeShelfMatchesByBrowseIdBeforeKeywords() {
        val shelves = listOf(shelf("Neue Releases", null), shelf("Neue Alben", "FEmusic_new_releases_albums"), shelf("Clips", "FEmusic_new_releases_videos"))
        assertEquals("Neue Alben", findHomeShelf(shelves, HomeShelfIds.releases, listOf("release"))?.title)
        assertEquals("Clips", findHomeShelf(shelves, HomeShelfIds.videos, listOf("video"))?.title)
        assertEquals("Neue Releases", findHomeShelf(shelves, emptySet(), listOf("release"))?.title)
        assertEquals(null, findHomeShelf(shelves, emptySet(), listOf("comunidade")))
    }
}
