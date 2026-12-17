package com.wave.music

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.UUID

enum class PlaybackPhase { Idle, Preparing, Buffering, Playing, Paused, Ended, Failed }

/** Depth of the in-memory "Histórico" tab; persistent listening history lives in Room. */
internal const val TRANSIENT_HISTORY_LIMIT = 100

enum class RepeatMode { Off, All, One }
data class Playback(
    val queue: List<Track>,
    val index: Int = 0,
    val phase: PlaybackPhase = PlaybackPhase.Idle,
    val shuffled: Boolean = false,
    val repeat: RepeatMode = RepeatMode.Off,
    val history: List<Track> = emptyList(),
    val entryIds: List<String> = queue.indices.map { "queue:$it" },
    /** Changes only when a new queue/selection starts; entryIds alone can repeat across selections. */
    val queueGeneration: Long = 0L
) {
    val playing get() = phase == PlaybackPhase.Playing
    val hasStarted get() = queue.isNotEmpty() && phase != PlaybackPhase.Idle && phase != PlaybackPhase.Ended
    val track get() = queue[index]
    val entryId get() = entryIds[index]

    fun moveUpcoming(from: Int, to: Int): Playback {
        if (from <= index || to <= index || from !in queue.indices || to !in queue.indices) return this
        return copy(
            queue = queue.toMutableList().apply { add(to, removeAt(from)) },
            entryIds = entryIds.toMutableList().apply { add(to, removeAt(from)) }
        )
    }

    fun clearUpcoming(): Playback = copy(queue = queue.take(index + 1), entryIds = entryIds.take(index + 1))

    fun advance(automatic: Boolean): Playback = when {
        queue.isEmpty() -> this
        automatic && repeat == RepeatMode.One -> this
        index < queue.lastIndex -> copy(
            index = index + 1,
            history = (listOf(track) + history).take(TRANSIENT_HISTORY_LIMIT)
        )
        repeat == RepeatMode.All || !automatic -> copy(
            index = 0,
            history = (listOf(track) + history).take(TRANSIENT_HISTORY_LIMIT)
        )
        else -> copy(
            phase = PlaybackPhase.Ended,
            history = (listOf(track) + history).take(TRANSIENT_HISTORY_LIMIT)
        )
    }
}

interface PlaybackController {
    val playback: StateFlow<Playback>
    val progress: StateFlow<Float>
    fun foreground(active: Boolean)
    fun play(tracks: List<Track>, track: Track? = null)
    fun playEntries(entries: List<TrackEntry>, entryId: String? = null)
    fun playQueued(entryId: String)
    fun toggle()
    fun next()
    fun previous()
    fun seek(fraction: Float)
    fun shuffle()
    fun repeat()
    fun move(from: Int, to: Int)
    fun clearUpcoming()
    fun enqueue(track: Track)
    fun remove(index: Int)
}

internal class SimulatedPlaybackEngine(
    private val scope: CoroutineScope,
    private val catalog: CatalogRepository,
    private val nowMs: () -> Long = SystemClock::elapsedRealtime,
    private val publishProgress: () -> Boolean = PlaybackProbe::updateProgress,
    startEmpty: Boolean = false
) : PlaybackController {
    // Starts at the last release's first track, whatever the catalog size.
    private val initialStart = catalog.tracks.indexOfFirst { it.record == catalog.records.lastOrNull() }.coerceAtLeast(0)
    private val initialQueue = if (startEmpty) emptyList()
        else (catalog.tracks.drop(initialStart) + catalog.tracks.take(initialStart)).filter { it.available }
    private val _playback = MutableStateFlow(Playback(initialQueue))
    // Entry order before shuffling, restored when shuffle is turned off.
    private var originalOrder = _playback.value.entryIds
    private var nextQueueGeneration = 0L
    override val playback = _playback.asStateFlow()
    private val _progress = MutableStateFlow(0f)
    override val progress = _progress.asStateFlow()
    private var clock: Job? = null
    private var elapsedMs = 0L
    private var lastTick = nowMs()

    override fun foreground(active: Boolean) {
        clock?.cancel()
        clock = null
        if (!active) return
        lastTick = nowMs()
        clock = scope.launch {
            while (true) {
                delay(120)
                val now = nowMs()
                if (_playback.value.playing) {
                    elapsedMs += now - lastTick
                    val duration = simulatedDurationMs()
                    if (elapsedMs >= duration) {
                        _playback.update { it.advance(automatic = true) }
                        elapsedMs = if (_playback.value.playing) (elapsedMs - duration).coerceAtMost(simulatedDurationMs()) else duration
                    }
                    if (publishProgress()) publishPosition()
                }
                lastTick = now
            }
        }
    }

    override fun play(tracks: List<Track>, track: Track?) {
        val entries = tracks.mapIndexed { index, value -> TrackEntry("play:$index", value) }
        val chosen = entries.firstOrNull { it.track == track }
        if (track == null || chosen != null) playEntries(entries, chosen?.id)
    }

    fun restorePaused(tracks: List<Track>, index: Int, fraction: Float) {
        val playable = tracks.filter { it.available }
        if (playable.isEmpty()) return
        val safeIdx = index.coerceIn(0, playable.lastIndex)
        val entries = playable.mapIndexed { i, value -> TrackEntry("restore:$i", value) }
        originalOrder = entries.map { it.id }
        _playback.value = _playback.value.copy(
            queue = playable,
            entryIds = entries.map { it.id },
            index = safeIdx,
            phase = PlaybackPhase.Paused,
            queueGeneration = ++nextQueueGeneration
        )
        seek(fraction.coerceIn(0f, 0.99f))
    }

    override fun playEntries(entries: List<TrackEntry>, entryId: String?) {
        val playable = entries.filter { it.track.available }
        val selected = if (entryId == null) playable.firstOrNull() else playable.find { it.id == entryId }
        if (selected == null) return
        val current = _playback.value
        originalOrder = playable.map { it.id }
        val queue = if (current.shuffled) listOf(selected) + playable.filter { it.id != selected.id }.shuffled() else playable
        _playback.value = current.copy(
            queue = queue.map { it.track }, entryIds = queue.map { it.id },
            index = queue.indexOf(selected), phase = PlaybackPhase.Playing,
            queueGeneration = ++nextQueueGeneration
        )
        seek(0f)
    }

    override fun playQueued(entryId: String) {
        val index = _playback.value.entryIds.indexOf(entryId)
        if (index < 0) return
        _playback.update { it.copy(index = index, phase = PlaybackPhase.Playing, queueGeneration = ++nextQueueGeneration) }
        seek(0f)
    }

    override fun toggle() {
        if (_playback.value.queue.isEmpty()) return
        if (_progress.value >= 1f) seek(0f)
        lastTick = nowMs()
        _playback.update { it.copy(phase = if (it.playing) PlaybackPhase.Paused else PlaybackPhase.Playing) }
    }

    override fun next() {
        _playback.update {
            val advanced = it.advance(automatic = false)
            if (it.phase == PlaybackPhase.Ended || it.phase == PlaybackPhase.Failed) {
                advanced.copy(phase = PlaybackPhase.Playing)
            } else advanced
        }
        seek(0f)
    }

    override fun previous() {
        if (elapsedMs < 3000) _playback.update {
            val prev = it.copy(index = (it.index - 1).coerceAtLeast(0))
            if (it.phase == PlaybackPhase.Ended || it.phase == PlaybackPhase.Failed) {
                prev.copy(phase = PlaybackPhase.Playing)
            } else prev
        }
        seek(0f)
    }

    override fun seek(fraction: Float) {
        elapsedMs = (fraction.coerceIn(0f, 1f) * simulatedDurationMs()).toLong()
        lastTick = nowMs()
        publishPosition()
    }

    private fun simulatedDurationMs() = (_playback.value.queue.getOrNull(_playback.value.index)?.seconds?.takeIf { it > 0 } ?: 180) * 1000L

    private fun publishPosition() {
        _progress.value = (elapsedMs / simulatedDurationMs().toFloat()).coerceIn(0f, 1f)
    }

    override fun shuffle() = _playback.update {
        if (it.queue.isEmpty()) return@update it
        val upcoming = (it.index + 1)..it.queue.lastIndex
        val ordered = if (it.shuffled) {
            // Unshuffle only the suffix. A map keeps this O(n) for long queues; the first
            // occurrence wins, matching the old indexOf for duplicate/new entry ids.
            val originalIndex = HashMap<String, Int>(originalOrder.size)
            originalOrder.forEachIndexed { index, id -> if (!originalIndex.containsKey(id)) originalIndex[id] = index }
            upcoming.sortedBy { index -> originalIndex[it.entryIds[index]] ?: -1 }
        } else upcoming.shuffled()
        val order = (0..it.index).toList() + ordered
        it.copy(queue = order.map(it.queue::get), entryIds = order.map(it.entryIds::get), shuffled = !it.shuffled)
    }

    override fun repeat() = _playback.update { it.copy(repeat = RepeatMode.entries[(it.repeat.ordinal + 1) % 3]) }
    override fun move(from: Int, to: Int) = _playback.update { it.moveUpcoming(from, to) }
    override fun clearUpcoming() = _playback.update(Playback::clearUpcoming)

    override fun enqueue(track: Track) {
        if (!track.available) return
        val id = UUID.randomUUID().toString()
        originalOrder = originalOrder + id
        _playback.update { it.copy(queue = it.queue + track, entryIds = it.entryIds + id) }
    }
    override fun remove(index: Int) = _playback.update {
        if (index <= it.index || index !in it.queue.indices) it
        else it.copy(
            queue = it.queue.toMutableList().apply { removeAt(index) },
            entryIds = it.entryIds.toMutableList().apply { removeAt(index) }
        )
    }

    // Hooks for TransportPlaybackEngine, which reuses this queue and replaces the simulated clock.
    internal fun complete() = _playback.update { it.advance(automatic = true) }
    internal fun fail() = _playback.update { it.copy(phase = PlaybackPhase.Failed) }
    internal fun syncPlaying(playing: Boolean) = _playback.update {
        if (it.queue.isEmpty() || it.phase == PlaybackPhase.Failed || it.phase == PlaybackPhase.Ended || it.phase == PlaybackPhase.Idle) it
        else {
            val next = if (playing) PlaybackPhase.Playing else PlaybackPhase.Paused
            if (it.phase == next) it else it.copy(phase = next)
        }
    }
}

/** Audio output driven by [TransportPlaybackEngine]; Media3 in debug, a fake in JVM tests. */
interface AudioTransport {
    var onEnded: () -> Unit
    var onFailed: () -> Unit
    var onPlayingChanged: (Boolean) -> Unit
        get() = {}
        set(_) {}
    val positionMs: Long
    val durationMs: Long
    /** Position to resume from after a failure: the pending seek target if a seek had not completed, else [positionMs]. */
    val resumePositionMs: Long get() = positionMs
    /** HTTP status behind the last [onFailed] when a remote stream was rejected (e.g. 403/410), else 0. */
    val failureHttpStatus: Int get() = 0
    fun load(uri: String)
    fun load(uri: String, track: Track?) = load(uri)
    /** Video+audio streams currently loaded, or null while an audio-only stream is loaded. */
    val videoStreams: YtmVideoStreams? get() = null
    /** Rebuilds the merged video+audio source at [positionMs]; false when the URLs are not playable. */
    fun loadVideo(streams: YtmVideoStreams, track: Track?, positionMs: Long, playWhenReady: Boolean): Boolean = false
    fun play()
    fun pause()
    fun seekTo(ms: Long)
    fun setSpeed(speed: Float) {}
    fun setVolume(volume: Float) {}
    fun release()
}

internal fun fadeInDurationMs(crossfadeSeconds: Int): Long {
    val cfMs = crossfadeSeconds.coerceIn(0, 12) * 1_000L
    return minOf(cfMs / 2L, 1_800L).coerceAtLeast(400L)
}

internal fun fadeInGain(elapsedMs: Long, durationMs: Long): Float {
    if (durationMs <= 0L) return 1f
    return (0.15f + 0.85f * (elapsedMs.toFloat() / durationMs.toFloat())).coerceIn(0.15f, 1f)
}

/** Real playback: queue rules come from [SimulatedPlaybackEngine], position and end of track from [transport]. */
internal class TransportPlaybackEngine(
    private val scope: CoroutineScope,
    private val queue: SimulatedPlaybackEngine,
    private val transport: AudioTransport,
    private val uriFor: suspend (Track) -> String?
) : PlaybackController by queue {
    private val _progress = MutableStateFlow(0f)
    override val progress = _progress.asStateFlow()
    private var loaded: String? = null
    private var clock: Job? = null
    private var resolving: Job? = null
    private var prefetchJob: Job? = null
    private data class PrefetchEntry(val uri: String, val expiresAtMs: Long, val identity: String)
    private val prefetchedUris = object : LinkedHashMap<String, PrefetchEntry>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PrefetchEntry>?) = size > 8
    }
    // Set by the app to resolve a queued track without publishing the active track's metadata.
    var prefetchUriFor: (suspend (Track) -> String?)? = null
    // Quality/session identity; a cached URL from another identity is never reused.
    var prefetchIdentity: () -> String = { "" }
    // Optional media deadline so the prefetched entry never outlives the stream URL itself.
    var prefetchExpiryFor: (Track) -> Long? = { null }
    // Local-first/offline policy is checked at use time, not only when the URL was resolved.
    var canReusePrefetched: (Track) -> Boolean = { true }
    fun invalidatePrefetch() {
        prefetchJob?.cancel()
        prefetchJob = null
        synchronized(prefetchedUris) { prefetchedUris.clear() }
    }
    // Set by the app to re-resolve a remote track's stream after the loaded one was rejected (HTTP 403/410):
    // receives the track and the failed URL and returns a fresh URL that avoids the client behind the failed one.
    var recoverUri: (suspend (Track, String) -> String?)? = null
    // Called whenever the active track actually loads a URI (including prefetched/recovered sources).
    var onCurrentUriLoaded: ((Track, String) -> Unit)? = null
    private var recoveryUsed = false
    // Video mode counterpart of [recoverUri]: receives the track and the failed streams, returns fresh video+audio streams.
    var recoverVideo: (suspend (Track, YtmVideoStreams) -> YtmVideoStreams?)? = null
    // Called when video playback was abandoned for audio-only after a failed recovery.
    var onVideoFallback: (() -> Unit)? = null
    private var recoveredVideo: YtmVideoStreams? = null
    private var fadeInPending: Boolean = false
    private var fadeInStartedAtMs: Long = 0L
    private var fadeJob: Job? = null
    internal var fadeClock: () -> Long = SystemClock::elapsedRealtime
    @Volatile
    var crossfadeSeconds: Int = 0
        set(value) {
            field = value.coerceIn(0, 12)
            if (field == 0) cancelFade()
        }

    init {
        transport.onEnded = {
            fadeInPending = crossfadeSeconds > 0
            queue.complete()
            restart()
        }
        transport.onFailed = { if (!recoverStream()) failNow() }
        transport.onPlayingChanged = { playing ->
            if (resolving?.isActive != true) {
                queue.syncPlaying(playing)
                publishPosition()
            }
        }
    }

    /** Debug-log only: client names already rejected for the current track. */
    private fun rejectedClientsFor(): Set<String> =
        queue.playback.value.track.id.removePrefix(YTM_PREFIX).let(RejectedStreamClients::rejected)

    private fun failNow() {
        cancelFade()
        synchronized(prefetchedUris) { prefetchedUris.remove(queue.playback.value.track.id) }
        queue.fail()
        apply()
    }

    // One retry per track load: a rejected remote stream re-resolves once (including provider fallback),
    // reloads it, restores the requested position and keeps the play/pause state. Never loops.
    private fun recoverStream(): Boolean {
        val status = transport.failureHttpStatus
        transport.videoStreams?.let { return recoverVideoStream(it, status) }
        val recover = recoverUri ?: return false
        val failedUri = loaded
        debugLog { "recoverStream status=$status recoveryUsed=$recoveryUsed rejected=${rejectedClientsFor()} failedC=${failedUri?.let(::googleVideoClient)}" }
        val current = queue.playback.value
        if (!isRecoverableHttpStatus(status) || recoveryUsed) return false
        if (failedUri == null || !failedUri.startsWith("https://", ignoreCase = true)) return false
        if (current.queue.isEmpty() || current.phase == PlaybackPhase.Failed || current.phase == PlaybackPhase.Ended) return false
        recoveryUsed = true
        synchronized(prefetchedUris) { prefetchedUris.remove(current.track.id) }
        val resumeMs = transport.resumePositionMs
        resolving?.cancel()
        resolving = scope.launch {
            val uri = recover(current.track, failedUri)
            debugLog { "recoverStream recoveredC=${uri?.let(::googleVideoClient) ?: "null -> failNow"} rejectedNow=${rejectedClientsFor()}" }
            if (uri == null) failNow() else {
                loaded = uri
                onCurrentUriLoaded?.invoke(current.track, uri)
                transport.load(uri, current.track)
                if (resumeMs > 0L) transport.seekTo(resumeMs)
                apply()
            }
        }
        return true
    }

    private fun isRecoverableHttpStatus(status: Int): Boolean =
        status == 401 || status == 403 || status == 404 || status == 410 ||
            status == 429 || status in 500..599

    // Video mode: a 403/410 re-resolves both URLs once and rebuilds the merged source at the user's target. When that
    // retry fails too (or nothing could be resolved), playback drops to audio-only at the same position if an audio URL
    // exists, else the track becomes unavailable.
    private fun recoverVideoStream(failed: YtmVideoStreams, status: Int): Boolean {
        val current = queue.playback.value
        if (current.queue.isEmpty() || current.phase == PlaybackPhase.Failed || current.phase == PlaybackPhase.Ended) return false
        val retryFailed = recoveredVideo == failed
        val recover = recoverVideo
        debugLog { "recoverVideoStream status=$status recoveryUsed=$retryFailed rejected=${rejectedClientsFor()} failedC=${googleVideoClient(failed.videoUrl)}/${failed.audioUrl?.let(::googleVideoClient)}" }
        if (!retryFailed && (recover == null || (status != 403 && status != 410))) return false
        val resumeMs = transport.resumePositionMs
        val playing = current.phase == PlaybackPhase.Playing
        resolving?.cancel()
        resolving = scope.launch {
            val fresh = if (retryFailed || recover == null) null else recover(current.track, failed)
            debugLog { "recoverVideoStream recoveredC=${fresh?.let { googleVideoClient(it.videoUrl) } ?: "null -> failNow or audio fallback"} rejectedNow=${rejectedClientsFor()}" }
            if (fresh != null && transport.loadVideo(fresh, current.track, resumeMs, playing)) {
                recoveredVideo = fresh
                apply()
            } else {
                val audio = failed.audioUrl ?: loaded
                if (audio == null) failNow() else {
                    loaded = audio
                    transport.load(audio, current.track)
                    if (resumeMs > 0L) transport.seekTo(resumeMs)
                    onVideoFallback?.invoke()
                    apply()
                }
            }
        }
        return true
    }

    override fun foreground(active: Boolean) {
        clock?.cancel()
        clock = null
        if (active) clock = scope.launch {
            queue.playback.collectLatest { state ->
                while (state.playing) {
                    publishPosition()
                    delay(250)
                }
            }
        }
    }

    override fun play(tracks: List<Track>, track: Track?) {
        pendingRestore = null
        cancelFade()
        _progress.value = 0f
        queue.play(tracks, track)
        restart()
    }

    override fun playEntries(entries: List<TrackEntry>, entryId: String?) {
        pendingRestore = null
        cancelFade()
        _progress.value = 0f
        queue.playEntries(entries, entryId)
        restart()
    }

    override fun playQueued(entryId: String) {
        pendingRestore = null
        cancelFade()
        _progress.value = 0f
        queue.playQueued(entryId)
        restart()
    }

    override fun next() {
        pendingRestore = null
        cancelFade()
        _progress.value = 0f
        queue.next()
        restart()
    }

    override fun previous() {
        pendingRestore = null
        cancelFade()
        // The queue's own 3 s rule reads its simulated position, so it gets the real one first.
        queue.seek(if (transport.positionMs < 3000) 0f else 1f)
        _progress.value = 0f
        queue.previous()
        restart()
    }

    private data class PendingRestore(val entryId: String, val fraction: Float)

    private var pendingRestore: PendingRestore? = null

    fun restorePaused(tracks: List<Track>, index: Int, fraction: Float) {
        resolving?.cancel()
        loaded = null
        cancelFade()
        val clamped = fraction.coerceIn(0f, 0.99f)
        queue.restorePaused(tracks, index, clamped)
        pendingRestore = queue.playback.value.entryId.let { entryId ->
            clamped.takeIf { it > 0.005f }?.let { PendingRestore(entryId, it) }
        }
        _progress.value = clamped
    }

    override fun toggle() {
        if (_progress.value >= 1f) transport.seekTo(0)
        val needsLoad = loaded == null || queue.playback.value.phase == PlaybackPhase.Failed
        queue.toggle()
        if (needsLoad && queue.playback.value.playing) restart() else apply()
    }

    override fun seek(fraction: Float) {
        pendingRestore = null
        cancelFade()
        val clamped = fraction.coerceIn(0f, 1f)
        queue.seek(clamped)
        _progress.value = clamped
        val duration = transport.durationMs
        if (duration > 0) transport.seekTo((clamped * duration).toLong())
        else publishPosition()
    }

    // Loads the current track's URI (or rewinds it when it is already loaded) and applies the phase.
    // Entry ids repeat across queues (e.g. "play:0"), so the loaded URI is the identity.
    // Resolution may hit the network, so a newer restart cancels a pending one.
    private fun restart() {
        resolving?.cancel()
        prefetchJob?.cancel()
        fadeJob?.cancel()
        fadeJob = null
        recoveryUsed = false
        recoveredVideo = null
        val current = queue.playback.value
        if (current.queue.isEmpty() || current.phase == PlaybackPhase.Ended) return apply()
        if (pendingRestore?.entryId != current.entryId) pendingRestore = null
        val expectedEntry = current.entryId
        transport.pause()
        resolving = scope.launch {
            val identity = prefetchIdentity()
            val cachedUri = synchronized(prefetchedUris) {
                prefetchedUris[current.track.id]?.takeIf { entry ->
                    entry.expiresAtMs > System.currentTimeMillis() &&
                        entry.identity == identity &&
                        canReusePrefetched(current.track)
                }?.uri
            }
            val uri = cachedUri ?: uriFor(current.track)
            // Resolution may suspend; never let the restore target follow a newer entry.
            if (queue.playback.value.entryId != expectedEntry) return@launch
            val restore = pendingRestore?.takeIf { it.entryId == expectedEntry }
            if (uri != null && uri == loaded) transport.seekTo(0) else {
                loaded = uri
                if (uri == null) {
                    queue.fail()
                } else {
                    onCurrentUriLoaded?.invoke(current.track, uri)
                    transport.load(uri, current.track)
                }
            }
            if (restore != null && uri != null) {
                val estDurationMs = current.track.seconds.coerceAtLeast(1) * 1_000L
                transport.seekTo((restore.fraction * estDurationMs).toLong())
                pendingRestore = null
            }
            apply()
            if (uri != null) scheduleNextPrefetch(current)
        }
    }

    private fun scheduleNextPrefetch(current: Playback) {
        if (current.repeat == RepeatMode.One) return
        val nextTrack = current.queue.getOrNull(current.index + 1) ?: return
        if (nextTrack.id == current.track.id) return
        val identity = prefetchIdentity()
        val alreadyFresh = synchronized(prefetchedUris) {
            prefetchedUris[nextTrack.id]?.let { entry ->
                entry.expiresAtMs > System.currentTimeMillis() && entry.identity == identity
            } == true
        }
        if (alreadyFresh) return
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            delay(650)
            if (identity != prefetchIdentity()) return@launch
            val resolved = runCatching { (prefetchUriFor ?: uriFor)(nextTrack) }.getOrNull() ?: return@launch
            if (identity != prefetchIdentity()) return@launch
            val nowMs = System.currentTimeMillis()
            val mediaExpiry = prefetchExpiryFor(nextTrack)?.takeIf { it > nowMs }
            synchronized(prefetchedUris) {
                prefetchedUris[nextTrack.id] = PrefetchEntry(
                    resolved,
                    minOf(nowMs + PREFETCH_URI_TTL_MS, mediaExpiry ?: Long.MAX_VALUE),
                    identity
                )
            }
        }
    }

    private companion object {
        const val PREFETCH_URI_TTL_MS = 10L * 60L * 1_000L
    }

    private fun cancelFade() {
        fadeJob?.cancel()
        fadeJob = null
        fadeInPending = false
        transport.setVolume(1f)
    }

    private fun startFadeIn() {
        fadeJob?.cancel()
        fadeInStartedAtMs = fadeClock()
        transport.setVolume(0.15f)
        val durationMs = fadeInDurationMs(crossfadeSeconds)
        fadeJob = scope.launch {
            while (true) {
                delay(32)
                val elapsed = (fadeClock() - fadeInStartedAtMs).coerceAtLeast(0L)
                if (elapsed >= durationMs) {
                    transport.setVolume(1f)
                    fadeInPending = false
                    return@launch
                }
                transport.setVolume(fadeInGain(elapsed, durationMs))
            }
        }
    }

    private fun apply() {
        val phase = queue.playback.value.phase
        if (phase == PlaybackPhase.Playing) {
            if (fadeInPending && crossfadeSeconds > 0) {
                if (fadeJob?.isActive != true) startFadeIn()
            } else {
                fadeJob?.cancel()
                fadeJob = null
                fadeInPending = false
                transport.setVolume(1f)
            }
            transport.play()
        } else {
            // A pause or an error ends the transition; never leave the transport at the
            // fade-in floor until the UI returns.
            fadeJob?.cancel()
            fadeJob = null
            fadeInPending = false
            transport.setVolume(1f)
            transport.pause()
        }
        if (phase == PlaybackPhase.Ended) _progress.value = 1f else publishPosition()
    }

    private fun publishPosition() {
        if (queue.playback.value.phase == PlaybackPhase.Ended) return
        val duration = transport.durationMs
        val pos = transport.positionMs
        _progress.value = if (duration > 0) (pos / duration.toFloat()).coerceIn(0f, 1f) else 0f
        applyCrossfadeEnvelope(pos, duration)
    }

    private fun applyCrossfadeEnvelope(positionMs: Long, durationMs: Long) {
        val cfSec = crossfadeSeconds
        if (cfSec <= 0 || fadeInPending) return
        val cfMs = cfSec * 1_000L
        if (durationMs > cfMs * 2L && positionMs > 0L) {
            val remaining = durationMs - positionMs
            if (remaining in 1L..cfMs) {
                val vol = (remaining.toFloat() / cfMs.toFloat()).coerceIn(0.05f, 1f)
                transport.setVolume(vol)
            } else if (remaining > cfMs) {
                transport.setVolume(1f)
            }
        }
    }
}
