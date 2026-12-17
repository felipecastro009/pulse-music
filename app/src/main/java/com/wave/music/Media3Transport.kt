package com.wave.music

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
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.io.IOException

internal fun retryAfterMs(headerFields: Map<String, List<String>>?): Long? {
    val raw = headerFields?.entries?.firstOrNull { it.key.equals("Retry-After", ignoreCase = true) }
        ?.value?.firstOrNull()?.trim() ?: return null
    raw.toLongOrNull()?.let { seconds -> return (seconds.coerceAtLeast(0L) * 1_000L) }
    return runCatching {
        val target = java.time.ZonedDateTime.parse(raw, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
            .toInstant().toEpochMilli()
        (target - System.currentTimeMillis()).coerceAtLeast(0L)
    }.getOrNull()
}

internal data class ParsedContentRange(val start: Long?, val end: Long?, val total: Long?)

internal fun parseContentRange(value: String?): ParsedContentRange? {
    val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val body = raw.removePrefix("bytes").trim()
    val slash = body.lastIndexOf('/')
    if (slash <= 0) return null
    val total = body.substring(slash + 1).trim().toLongOrNull()
    val range = body.substring(0, slash).trim()
    if (range == "*") return ParsedContentRange(null, null, total)
    val dash = range.indexOf('-')
    if (dash <= 0) return ParsedContentRange(null, null, total)
    val start = range.substring(0, dash).trim().toLongOrNull()
    val end = range.substring(dash + 1).trim().toLongOrNull()
    return ParsedContentRange(start, end, total)
}

/** Media3 output for [TransportPlaybackEngine] (DEC-RAES-015, debug only). Must be created on the main thread. */
@OptIn(UnstableApi::class)
internal class Media3Transport(context: Context) : AudioTransport {
    private val appContext = context.applicationContext
    private val player = PlaybackServiceBridge.player(appContext)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    override var onEnded: () -> Unit = {}
    override var onFailed: () -> Unit = {}
    override var onPlayingChanged: (Boolean) -> Unit = {}
    override val positionMs get() = player.currentPosition
    // Seek target the user asked for until the player reaches READY at it; a failed seek keeps that position, not the stale one.
    @Volatile private var pendingSeekMs: Long? = null
    override val resumePositionMs get() = pendingSeekMs ?: player.currentPosition.coerceAtLeast(0L)
    override var failureHttpStatus: Int = 0
        private set
    override var failureWasRangeRequest: Boolean = false
        private set
    override var failureRetryAfterMs: Long? = null
        private set
    override var failureOperationId: Long = 0L
        private set
    override var onRecoveryRequested: ((Int) -> Unit)? = null
    override var onEndedOperation: ((Long) -> Unit)? = null
    @Volatile private var currentOperationId: Long = 0L
    @Volatile private var currentLoadedUri: String? = null
    override val durationMs get() = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L

    private val effects = AudioEffectsController()
    var onAudioFormatChanged: ((AudioStreamInfo?) -> Unit)? = null
    private var currentEqPreset: EqualizerPreset = EqualizerPreset.Off
    private var currentNormalize: Boolean = false
    private var currentLoudnessDb: Float? = null
    private var baseVolume: Float = 1f
    private var lastLoadedOffline: Boolean = false
    private var expectedPlayWhenReady: Boolean = false
    private val stallReviver = NetworkStallReviver(
        context = appContext,
        player = player,
        evictMediaConnectionPools = { ChunkedYouTubeDataSource.evictConnectionPool() },
        isOfflineUri = { lastLoadedOffline },
        onRecoveryRequested = { status -> onRecoveryRequested?.invoke(status) }
    )

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_ENDED) {
                onEndedOperation?.invoke(currentOperationId) ?: onEnded()
            }
            if (state == Player.STATE_READY) {
                pendingSeekMs?.let { target ->
                    if (seekTargetReached(player.currentPosition, target)) pendingSeekMs = null
                }
                applyEffectsNow()
                publishAudioFormat()
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (playWhenReady == expectedPlayWhenReady) return
            expectedPlayWhenReady = playWhenReady
            val state = player.playbackState
            if (state == Player.STATE_IDLE || state == Player.STATE_ENDED) return
            onPlayingChanged(playWhenReady)
        }

        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            publishAudioFormat()
        }

        override fun onPlayerError(error: PlaybackException) {
            android.util.Log.e("WavePlayer", "PlaybackException: ${error.errorCodeName} (${error.cause?.javaClass?.simpleName})")
            failureHttpStatus = generateSequence<Throwable>(error) { it.cause }
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode ?: 0
            val invalidResponse = generateSequence<Throwable>(error) { it.cause }
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()
            failureRetryAfterMs = invalidResponse?.let { retryAfterMs(it.headerFields) }
            failureWasRangeRequest = failureHttpStatus == 400 && currentLoadedUri?.let { raw ->
                val host = runCatching { Uri.parse(raw).host }.getOrNull()?.lowercase(java.util.Locale.ROOT)
                host == "googlevideo.com" || host?.endsWith(".googlevideo.com") == true
            } == true
            failureOperationId = currentOperationId
            debugLog { "onPlayerError code=${error.errorCodeName} httpStatus=$failureHttpStatus" }
            if (stallReviver.onPlaybackError(failureHttpStatus)) return
            onFailed()
        }
    }

    @OptIn(UnstableApi::class)
    private fun applyEffectsNow() {
        effects.apply(player.audioSessionId, currentEqPreset, currentNormalize, currentLoudnessDb)
        applyEffectiveVolume()
    }

    private fun applyEffectiveVolume() {
        val norm = effects.volumeFactorForLoudness(currentNormalize, currentLoudnessDb)
        player.volume = (baseVolume * norm).coerceIn(0f, 1f)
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
        val bitDepth = when (fmt.pcmEncoding) {
            C.ENCODING_PCM_8BIT -> 8
            C.ENCODING_PCM_16BIT -> 16
            C.ENCODING_PCM_24BIT -> 24
            C.ENCODING_PCM_32BIT -> 32
            C.ENCODING_PCM_FLOAT -> 32
            else -> 0
        }
        onAudioFormatChanged?.invoke(
            AudioStreamInfo(
                codec = codec,
                bitrateKbps = kbps,
                isOffline = lastLoadedOffline,
                sampleRateHz = fmt.sampleRate.coerceAtLeast(0),
                bitDepth = bitDepth
            )
        )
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
        stallReviver.start()
        ensureServiceBound()
    }

    private fun ensureServiceBound() {
        if (controllerFuture != null) return
        runCatching {
            val token = SessionToken(appContext, ComponentName(appContext, WavePlaybackService::class.java))
            controllerFuture = MediaController.Builder(appContext, token).buildAsync()
        }
    }

    override fun load(uri: String) = load(uri, null, 0L)

    private fun isAllowedPlaybackUri(raw: String): Boolean {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme == "https") return !uri.host.isNullOrBlank()
        if (scheme == "content") return LocalAudioScanner.isAllowedLocalMediaUri(raw)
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

    override fun load(uri: String, track: Track?) = load(uri, track, 0L)

    override fun load(uri: String, track: Track?, operationId: Long) {
        if (!isAllowedPlaybackUri(uri)) {
            failureOperationId = operationId
            onFailed()
            return
        }
        pendingSeekMs = null
        failureHttpStatus = 0
        failureWasRangeRequest = false
        failureRetryAfterMs = null
        failureOperationId = 0L
        currentOperationId = operationId
        currentLoadedUri = uri
        lastLoadedOffline = uri.startsWith("file://", ignoreCase = true)
        currentLoudnessDb = track?.id?.removePrefix(YTM_PREFIX)?.let { TrackLoudnessCache.get(it) }
        stallReviver.onMediaLoaded()
        ensureServiceBound()
        player.setAudioAttributes(playbackAudioAttributes(track?.isPodcast == true), true)
        applyEffectiveVolume()
        val item = MediaItem.Builder()
            .setUri(uri)
            .setMediaMetadata(buildMetadata(track))
            .build()
        player.setMediaItem(item)
        player.prepare()
    }

    override fun play() {
        expectedPlayWhenReady = true
        ensureServiceBound()
        player.play()
    }

    override fun pause() {
        expectedPlayWhenReady = false
        player.pause()
    }
    override fun seekTo(ms: Long) {
        pendingSeekMs = ms.coerceAtLeast(0L)
        player.seekTo(ms)
    }
    override fun setSpeed(speed: Float) { player.setPlaybackSpeed(speed.coerceIn(0.5f, 3f)) }
    override fun setVolume(volume: Float) {
        baseVolume = volume.coerceIn(0f, 1f)
        applyEffectiveVolume()
    }

    override fun release() {
        stallReviver.release()
        player.removeListener(listener)
        PlaybackServiceBridge.onSkipNext = null
        PlaybackServiceBridge.onSkipPrevious = null
        PlaybackServiceBridge.onSetPlaying = null
        effects.release()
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
    private var emptyChunks = 0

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
        baseSpec = dataSpec
        currentPos = dataSpec.position
        emptyChunks = 0
        val unset = C.LENGTH_UNSET.toLong()
        val clen = dataSpec.uri.getQueryParameter("clen")?.toLongOrNull()
        requestedEnd = when {
            dataSpec.length != unset && clen != null -> minOf(dataSpec.position + dataSpec.length, clen)
            dataSpec.length != unset -> dataSpec.position + dataSpec.length
            clen != null -> clen
            else -> unset
        }
        if (!openNextChunk()) return 0L
        // The first chunk's Content-Range may reveal the document size when `clen` was absent.
        return if (requestedEnd != unset) (requestedEnd - dataSpec.position).coerceAtLeast(0L) else unset
    }

    private fun openNextChunk(): Boolean {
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
            // A generic 416 is not proof of end of input. It is EOF only when the response itself
            // confirms the document size and the requested position is at/past that size.
            if (e.responseCode == 416) {
                val range = parseContentRange(
                    e.headerFields.entries.firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
                        ?.value?.firstOrNull()
                )
                val total = range?.total
                if (total != null && currentPos >= total) {
                    requestedEnd = total
                    return false
                }
            }
            throw e
        } catch (t: Throwable) {
            httpOpen = false
            runCatching { httpSource.close() }
            throw t
        }
        httpOpen = true
        val headers = httpSource.responseHeaders
        val contentRange = parseContentRange(
            headers.entries.firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }?.value?.firstOrNull()
        )
        if (contentRange?.start != null && contentRange.start != currentPos) {
            closeHttpOnly()
            throw IOException("Range response starts at ${contentRange.start}, expected $currentPos")
        }
        if (contentRange?.start == null && currentPos > 0L) {
            closeHttpOnly()
            throw IOException("Range request was ignored at position $currentPos")
        }
        val total = contentRange?.total
        if (total != null) {
            requestedEnd = if (requestedEnd == unset) total else minOf(requestedEnd, total)
        } else if (requestedEnd == unset && currentPos == 0L && opened != unset && opened < chunkLen) {
            // A full (non-range) response at position zero is legitimate; its length is the
            // document size. A short body at a non-zero position was rejected above.
            requestedEnd = opened
        }
        chunkRemaining = if (opened != unset) minOf(opened, chunkLen) else chunkLen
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
            val read = try {
                httpSource.read(buffer, offset, length)
            } catch (t: Throwable) {
                closeHttpOnly()
                throw t
            }
            if (read == C.RESULT_END_OF_INPUT) {
                closeHttpOnly()
                if (requestedEnd != C.LENGTH_UNSET.toLong() && currentPos >= requestedEnd) {
                    return C.RESULT_END_OF_INPUT
                }
                emptyChunks++
                if (emptyChunks > MAX_EMPTY_CHUNKS) {
                    throw IOException("Empty range response at $currentPos")
                }
                if (!openNextChunk()) return C.RESULT_END_OF_INPUT
                continue
            }
            if (read > 0) emptyChunks = 0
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
        emptyChunks = 0
        requestedEnd = C.LENGTH_UNSET.toLong()
        chunked = false
    }

    internal companion object {
        const val CHUNK_SIZE = 512L * 1024L
        private const val MAX_EMPTY_CHUNKS = 2

        // No factory-level User-Agent: it would override the per-request one chosen from the URL's client.
        // Same Dns as the InnerTube client so the connection family matches the `ip=` the URL was issued for.
        private val YOUTUBE_HTTP_CLIENT: okhttp3.OkHttpClient =
            okhttp3.OkHttpClient.Builder().dns(Ipv4FirstDns).followSslRedirects(false).debugConnectionListener().qaAudit().build()

        val YOUTUBE_HTTP_FACTORY: HttpDataSource.Factory = OkHttpDataSource.Factory(YOUTUBE_HTTP_CLIENT)

        fun evictConnectionPool() {
            runCatching { YOUTUBE_HTTP_CLIENT.connectionPool.evictAll() }
        }
    }
}
