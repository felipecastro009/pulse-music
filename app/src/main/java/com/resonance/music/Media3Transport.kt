package com.resonance.music

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpUtil
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

/** Media3 output for [TransportPlaybackEngine] (DEC-RAES-015, debug only). Must be created on the main thread. */
internal class Media3Transport(context: Context) : AudioTransport {
    private val appContext = context.applicationContext
    private val player = PlaybackServiceBridge.player(appContext)
    val videoPlayer: ExoPlayer get() = player
    private var lastAudioUri: String? = null
    private var lastTrack: Track? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    override var onEnded: () -> Unit = {}
    override var onFailed: () -> Unit = {}
    override var onPlayingChanged: (Boolean) -> Unit = {}
    override val positionMs get() = player.currentPosition
    // Seek target the user asked for until the player reaches READY at it; a failed seek keeps that position, not the stale one.
    @Volatile private var pendingSeekMs: Long? = null
    override val resumePositionMs get() = pendingSeekMs ?: player.currentPosition.coerceAtLeast(0L)
    override var videoStreams: YtmVideoStreams? = null
        private set
    override var failureHttpStatus: Int = 0
        private set
    override val durationMs get() = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L

    private val effects = AudioEffectsController()
    var onAudioFormatChanged: ((AudioStreamInfo?) -> Unit)? = null
    private var currentEqPreset: EqualizerPreset = EqualizerPreset.Off
    private var currentNormalize: Boolean = false
    private var lastLoadedOffline: Boolean = false

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_ENDED) onEnded()
            if (state == Player.STATE_READY) {
                pendingSeekMs = null
                applyEffectsNow()
                publishAudioFormat()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val state = player.playbackState
            if (state == Player.STATE_IDLE || state == Player.STATE_ENDED) return
            if (!isPlaying && player.playWhenReady && state == Player.STATE_BUFFERING) return
            onPlayingChanged(isPlaying)
        }

        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            publishAudioFormat()
        }

        override fun onPlayerError(error: PlaybackException) {
            android.util.Log.e("PulsePlayer", "PlaybackException: ${error.errorCodeName} (${error.cause?.javaClass?.simpleName})")
            failureHttpStatus = generateSequence<Throwable>(error) { it.cause }
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode ?: 0
            debugLog { "onPlayerError code=${error.errorCodeName} httpStatus=$failureHttpStatus" }
            onFailed()
        }
    }

    @OptIn(UnstableApi::class)
    private fun applyEffectsNow() {
        effects.apply(player.audioSessionId, currentEqPreset, currentNormalize)
    }

    @OptIn(UnstableApi::class)
    private fun publishAudioFormat() {
        val fmt = player.audioFormat ?: return
        val mime = fmt.sampleMimeType.orEmpty().lowercase()
        val codec = when {
            "opus" in mime -> "OPUS"
            "mp4a" in mime || "aac" in mime -> "AAC"
            "vorbis" in mime -> "OGG"
            "flac" in mime -> "FLAC"
            "mpeg" in mime -> "MP3"
            else -> mime.substringAfter('/').uppercase().ifBlank { "AUDIO" }
        }
        val rawBitrate = when {
            fmt.averageBitrate > 0 -> fmt.averageBitrate
            fmt.bitrate > 0 -> fmt.bitrate
            else -> 0
        }
        val kbps = (rawBitrate / 1000).coerceAtLeast(0)
        onAudioFormatChanged?.invoke(AudioStreamInfo(codec = codec, bitrateKbps = kbps, isOffline = lastLoadedOffline))
    }

    @OptIn(UnstableApi::class)
    fun setSkipSilence(enabled: Boolean) {
        player.skipSilenceEnabled = enabled
    }

    fun setAudioEffects(preset: EqualizerPreset, normalizeLoudness: Boolean) {
        currentEqPreset = preset
        currentNormalize = normalizeLoudness
        applyEffectsNow()
    }

    init {
        player.addListener(listener)
        ensureServiceBound()
    }

    private fun ensureServiceBound() {
        if (controllerFuture != null) return
        runCatching {
            val token = SessionToken(appContext, ComponentName(appContext, SonaPlaybackService::class.java))
            controllerFuture = MediaController.Builder(appContext, token).buildAsync()
        }
    }

    override fun load(uri: String) = load(uri, null)

    private fun isAllowedPlaybackUri(raw: String): Boolean {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme == "https") return !uri.host.isNullOrBlank()
        if (scheme == "file") {
            val path = uri.path ?: return false
            val audioDir = java.io.File(appContext.filesDir, "audio").canonicalFile
            val candidate = java.io.File(path).canonicalFile
            return candidate.parentFile == audioDir && candidate.isFile
        }
        return false
    }

    private fun buildMetadata(track: Track?): MediaMetadata = MediaMetadata.Builder().apply {
        if (track != null) {
            setTitle(track.title)
            setArtist(track.artistLabel.ifBlank { track.record.artist })
            setAlbumTitle(track.record.name)
            if (track.isPodcast) setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
            track.record.artworkUrl?.takeIf(String::isNotBlank)?.let { raw ->
                val upgraded = preferredArtworkUrl(raw, 544)
                val parsed = runCatching { Uri.parse(upgraded) }.getOrNull()
                if (parsed?.scheme.equals("https", ignoreCase = true) && !parsed?.host.isNullOrBlank()) {
                    setArtworkUri(parsed)
                }
            }
        }
    }.build()

    override fun load(uri: String, track: Track?) {
        if (!isAllowedPlaybackUri(uri)) {
            onFailed()
            return
        }
        lastAudioUri = uri
        lastTrack = track
        videoStreams = null
        pendingSeekMs = null
        failureHttpStatus = 0
        lastLoadedOffline = uri.startsWith("file://", ignoreCase = true)
        ensureServiceBound()
        player.setAudioAttributes(playbackAudioAttributes(track?.isPodcast == true), true)
        val item = MediaItem.Builder()
            .setUri(uri)
            .setMediaMetadata(buildMetadata(track))
            .build()
        player.setMediaItem(item)
        player.prepare()
    }

    /**
     * Switches the single ExoPlayer to combined video+audio at the exact current timestamp
     * so audio and video share one hardware clock (perfect lip-sync).
     */
    @OptIn(UnstableApi::class)
    fun switchToVideo(
        videoUrl: String,
        audioUrl: String?,
        track: Track?,
        positionMs: Long? = null,
        playWhenReady: Boolean? = null
    ): Boolean {
        if (!isAllowedPlaybackUri(videoUrl)) return false
        if (audioUrl != null && !isAllowedPlaybackUri(audioUrl)) return false
        ensureServiceBound()
        val pos = positionMs?.coerceAtLeast(0L) ?: player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = playWhenReady ?: player.playWhenReady
        if (positionMs != null) pendingSeekMs = pos
        videoStreams = YtmVideoStreams(videoUrl, audioUrl)
        failureHttpStatus = 0
        val dsFactory = ChunkedYouTubeDataSource.Factory(appContext)
        val progFactory = ProgressiveMediaSource.Factory(dsFactory)
        val videoItem = MediaItem.Builder()
            .setUri(videoUrl)
            .setMediaMetadata(buildMetadata(track ?: lastTrack))
            .build()
        val videoSource = progFactory.createMediaSource(videoItem)
        val source = if (audioUrl != null) {
            val audioSource = progFactory.createMediaSource(MediaItem.fromUri(audioUrl))
            MergingMediaSource(videoSource, audioSource)
        } else {
            videoSource
        }
        player.setMediaSource(source, pos)
        player.prepare()
        player.playWhenReady = wasPlaying
        return true
    }

    override fun loadVideo(streams: YtmVideoStreams, track: Track?, positionMs: Long, playWhenReady: Boolean): Boolean =
        switchToVideo(streams.videoUrl, streams.audioUrl, track, positionMs, playWhenReady)

    fun switchToAudioOnly() {
        val pos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        player.clearVideoSurface()
        val audioUri = lastAudioUri ?: return
        if (!isAllowedPlaybackUri(audioUri)) return
        videoStreams = null
        val item = MediaItem.Builder()
            .setUri(audioUri)
            .setMediaMetadata(buildMetadata(lastTrack))
            .build()
        player.setMediaItem(item, pos)
        player.prepare()
        player.playWhenReady = wasPlaying
    }

    override fun play() {
        ensureServiceBound()
        player.play()
    }

    override fun pause() = player.pause()
    override fun seekTo(ms: Long) {
        pendingSeekMs = ms.coerceAtLeast(0L)
        player.seekTo(ms)
    }
    override fun setSpeed(speed: Float) { player.setPlaybackSpeed(speed.coerceIn(0.5f, 3f)) }
    override fun setVolume(volume: Float) { player.volume = volume.coerceIn(0f, 1f) }

    override fun release() {
        player.removeListener(listener)
        PlaybackServiceBridge.onSkipNext = null
        PlaybackServiceBridge.onSkipPrevious = null
        PlaybackServiceBridge.onSetPlaying = null
        player.pause()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }
}

/**
 * Media3 [DataSource] that splits requests to `*.googlevideo.com` into 512 KB HTTP Range chunks
 * (returning HTTP 206 cleanly on native visionOS / ANDROID_VR streams without JS signature solving)
 * while delegating local `file://` and other URIs untouched to [DefaultDataSource].
 * Each chunk is fetched with the User-Agent of the client that issued the URL (`c=` query parameter).
 */
@UnstableApi
internal class ChunkedYouTubeDataSource(
    context: Context,
    private val httpFactory: HttpDataSource.Factory = YOUTUBE_HTTP_FACTORY
) : DataSource {
    private val appContext = context.applicationContext
    private val httpSource: HttpDataSource = httpFactory.createDataSource()
    private val fallbackSource: DefaultDataSource = DefaultDataSource(
        appContext,
        httpFactory.createDataSource().also { it.setRequestProperty("User-Agent", YtClientIdentity.visionOsUa(YtClientIdentity.currentGl())) }
    )

    private var chunked = false
    private var baseSpec: DataSpec? = null
    private var currentPos = 0L
    private var requestedEnd = C.LENGTH_UNSET.toLong()
    private var chunkRemaining = 0L
    private var httpOpen = false
    private var fallbackOpen = false
    private var openedAtMs = 0L

    class Factory(private val context: Context) : DataSource.Factory {
        override fun createDataSource(): DataSource = ChunkedYouTubeDataSource(context)
    }

    override fun addTransferListener(transferListener: TransferListener) {
        httpSource.addTransferListener(transferListener)
        fallbackSource.addTransferListener(transferListener)
    }

    private fun isYouTubeMediaHost(uri: Uri): Boolean {
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(java.util.Locale.ROOT) ?: return false
        return host == "googlevideo.com" || host.endsWith(".googlevideo.com")
    }

    override fun open(dataSpec: DataSpec): Long {
        close()
        if (!isYouTubeMediaHost(dataSpec.uri)) {
            chunked = false
            fallbackOpen = true
            return fallbackSource.open(dataSpec)
        }
        chunked = true
        openedAtMs = android.os.SystemClock.elapsedRealtime()
        baseSpec = dataSpec
        currentPos = dataSpec.position
        val unset = C.LENGTH_UNSET.toLong()
        val clen = dataSpec.uri.getQueryParameter("clen")?.toLongOrNull()
        requestedEnd = when {
            dataSpec.length != unset && clen != null -> minOf(dataSpec.position + dataSpec.length, clen)
            dataSpec.length != unset -> dataSpec.position + dataSpec.length
            clen != null -> clen
            else -> unset
        }
        if (!openNextChunk(initial = true)) return 0L
        // The first chunk's Content-Range may reveal the document size when `clen` was absent.
        return if (requestedEnd != unset) (requestedEnd - dataSpec.position).coerceAtLeast(0L) else unset
    }

    private fun openNextChunk(initial: Boolean = false): Boolean {
        val spec = baseSpec ?: return false
        val unset = C.LENGTH_UNSET.toLong()
        if (requestedEnd != unset && currentPos >= requestedEnd) return false
        val chunkLen = if (requestedEnd != unset) minOf(CHUNK_SIZE, requestedEnd - currentPos) else CHUNK_SIZE
        if (chunkLen <= 0L) return false
        val endByte = currentPos + chunkLen - 1L
        // Any `range` already in the URL is replaced, never duplicated.
        val rangedUri = Uri.parse(googleVideoRangeUrl(spec.uri.toString(), currentPos, endByte))
        val chunkSpec = spec.buildUpon()
            .setUri(rangedUri)
            .setPosition(0L)
            .setLength(C.LENGTH_UNSET.toLong())
            .build()
        httpSource.setRequestProperty("User-Agent", YtClientIdentity.userAgentForUrl(spec.uri.toString()))
        val opened = try {
            httpSource.open(chunkSpec)
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            httpOpen = false
            debugLog { "googlevideo 403-check status=${e.responseCode} initial=$initial elapsedSinceOpenMs=${android.os.SystemClock.elapsedRealtime() - openedAtMs}" }
            if (BuildConfig.DEBUG) {
                android.util.Log.w("PulseAudio", "googlevideo HTTP ${e.responseCode} c=${googleVideoClient(spec.uri.toString())} range=$currentPos-$endByte urlIp=${streamUrlIpFamily(spec.uri.toString())} conn=${Ipv4FirstDns.familyFor(spec.uri.host.orEmpty())}")
            }
            // 416 past the end of the media is end of input, but only for continuation chunks; an initial one is a real error.
            if (e.responseCode == 416 && !initial) return false
            throw e
        }
        httpOpen = true
        if (BuildConfig.DEBUG && initial) {
            val urlFamily = streamUrlIpFamily(spec.uri.toString())
            val connFamily = Ipv4FirstDns.familyFor(spec.uri.host.orEmpty())
            if (urlFamily != "none" && connFamily != "none" && urlFamily != connFamily) {
                android.util.Log.w("PulseAudio", "googlevideo family mismatch urlIp=$urlFamily conn=$connFamily")
            }
        }
        chunkRemaining = if (opened != unset) opened else chunkLen
        if (requestedEnd == unset) {
            val total = HttpUtil.getDocumentSize(httpSource.responseHeaders.entries.firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }?.value?.firstOrNull())
            if (total != unset) requestedEnd = total
            else if (opened != unset && opened < chunkLen) requestedEnd = currentPos + opened
        }
        return true
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (!chunked) return fallbackSource.read(buffer, offset, length)
        if (length == 0) return 0
        while (true) {
            if (chunkRemaining == 0L || !httpOpen) {
                closeHttpOnly()
                if (!openNextChunk()) return C.RESULT_END_OF_INPUT
            }
            val read = httpSource.read(buffer, offset, length)
            if (read == C.RESULT_END_OF_INPUT) {
                closeHttpOnly()
                if (requestedEnd != C.LENGTH_UNSET.toLong() && currentPos >= requestedEnd) {
                    return C.RESULT_END_OF_INPUT
                }
                if (!openNextChunk()) return C.RESULT_END_OF_INPUT
                continue
            }
            currentPos += read
            if (chunkRemaining != C.LENGTH_UNSET.toLong()) {
                chunkRemaining = (chunkRemaining - read).coerceAtLeast(0L)
            }
            return read
        }
    }

    override fun getUri(): Uri? = if (chunked) httpSource.uri ?: baseSpec?.uri else fallbackSource.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        if (chunked) httpSource.responseHeaders else fallbackSource.responseHeaders

    private fun closeHttpOnly() {
        if (httpOpen) {
            httpOpen = false
            runCatching { httpSource.close() }
        }
    }

    override fun close() {
        closeHttpOnly()
        if (fallbackOpen) {
            fallbackOpen = false
            runCatching { fallbackSource.close() }
        }
        baseSpec = null
        chunkRemaining = 0L
        requestedEnd = C.LENGTH_UNSET.toLong()
        chunked = false
    }

    private companion object {
        const val CHUNK_SIZE = 512L * 1024L

        // No factory-level User-Agent: it would override the per-request one chosen from the URL's client.
        // Same Dns as the InnerTube client so the connection family matches the `ip=` the URL was issued for.
        val YOUTUBE_HTTP_FACTORY: HttpDataSource.Factory = OkHttpDataSource.Factory(
            okhttp3.OkHttpClient.Builder().dns(Ipv4FirstDns).followSslRedirects(false).debugConnectionListener().build()
        )
    }
}
