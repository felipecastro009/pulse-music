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
import androidx.media3.datasource.DefaultHttpDataSource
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
    override val positionMs get() = player.currentPosition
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
                applyEffectsNow()
                publishAudioFormat()
            }
        }

        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            publishAudioFormat()
        }

        override fun onPlayerError(error: PlaybackException) = onFailed()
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
        lastLoadedOffline = uri.startsWith("file://", ignoreCase = true)
        ensureServiceBound()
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
    fun switchToVideo(videoUrl: String, audioUrl: String?, track: Track?): Boolean {
        if (!isAllowedPlaybackUri(videoUrl)) return false
        if (audioUrl != null && !isAllowedPlaybackUri(audioUrl)) return false
        ensureServiceBound()
        val pos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        val dsFactory = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(false)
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

    fun switchToAudioOnly() {
        val pos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        player.clearVideoSurface()
        val audioUri = lastAudioUri ?: return
        if (!isAllowedPlaybackUri(audioUri)) return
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
    override fun seekTo(ms: Long) = player.seekTo(ms)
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
