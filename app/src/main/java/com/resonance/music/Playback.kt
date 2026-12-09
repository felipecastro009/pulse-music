package com.resonance.music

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

enum class RepeatMode { Off, All, One }
data class Playback(
    val queue: List<Track>,
    val index: Int = 0,
    val phase: PlaybackPhase = PlaybackPhase.Idle,
    val shuffled: Boolean = false,
    val repeat: RepeatMode = RepeatMode.Off,
    val history: List<Track> = emptyList(),
    val entryIds: List<String> = queue.indices.map { "queue:$it" }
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
        index < queue.lastIndex -> copy(index = index + 1, history = listOf(track) + history)
        repeat == RepeatMode.All || !automatic -> copy(index = 0, history = listOf(track) + history)
        else -> copy(phase = PlaybackPhase.Ended, history = listOf(track) + history)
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

    override fun playEntries(entries: List<TrackEntry>, entryId: String?) {
        val playable = entries.filter { it.track.available }
        val selected = if (entryId == null) playable.firstOrNull() else playable.find { it.id == entryId }
        if (selected == null) return
        val current = _playback.value
        originalOrder = playable.map { it.id }
        val queue = if (current.shuffled) listOf(selected) + playable.filter { it.id != selected.id }.shuffled() else playable
        _playback.value = current.copy(
            queue = queue.map { it.track }, entryIds = queue.map { it.id },
            index = queue.indexOf(selected), phase = PlaybackPhase.Playing
        )
        seek(0f)
    }

    override fun playQueued(entryId: String) {
        val index = _playback.value.entryIds.indexOf(entryId)
        if (index < 0) return
        _playback.update { it.copy(index = index, phase = PlaybackPhase.Playing) }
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
            if (it.phase == PlaybackPhase.Ended) advanced.copy(phase = PlaybackPhase.Playing) else advanced
        }
        seek(0f)
    }

    override fun previous() {
        if (elapsedMs < 3000) _playback.update { it.copy(index = (it.index - 1).coerceAtLeast(0)) }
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
        val ordered = if (it.shuffled) upcoming.sortedBy { index -> originalOrder.indexOf(it.entryIds[index]) }
            else upcoming.shuffled()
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
}

/** Audio output driven by [TransportPlaybackEngine]; Media3 in debug, a fake in JVM tests. */
interface AudioTransport {
    var onEnded: () -> Unit
    var onFailed: () -> Unit
    val positionMs: Long
    val durationMs: Long
    fun load(uri: String)
    fun load(uri: String, track: Track?) = load(uri)
    fun play()
    fun pause()
    fun seekTo(ms: Long)
    fun setSpeed(speed: Float) {}
    fun setVolume(volume: Float) {}
    fun release()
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
    private var fadeInPending: Boolean = false
    private var fadeInStartedAtMs: Long = 0L
    @Volatile
    var crossfadeSeconds: Int = 0
        set(value) {
            field = value.coerceIn(0, 12)
            if (field == 0) {
                fadeInPending = false
                transport.setVolume(1f)
            }
        }

    init {
        transport.onEnded = {
            fadeInPending = crossfadeSeconds > 0
            queue.complete()
            restart()
        }
        transport.onFailed = {
            fadeInPending = false
            transport.setVolume(1f)
            queue.fail()
            apply()
        }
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
        fadeInPending = false
        transport.setVolume(1f)
        _progress.value = 0f
        queue.play(tracks, track)
        restart()
    }

    override fun playEntries(entries: List<TrackEntry>, entryId: String?) {
        fadeInPending = false
        transport.setVolume(1f)
        _progress.value = 0f
        queue.playEntries(entries, entryId)
        restart()
    }

    override fun playQueued(entryId: String) {
        fadeInPending = false
        transport.setVolume(1f)
        _progress.value = 0f
        queue.playQueued(entryId)
        restart()
    }

    override fun next() {
        fadeInPending = false
        transport.setVolume(1f)
        _progress.value = 0f
        queue.next()
        restart()
    }

    override fun previous() {
        fadeInPending = false
        transport.setVolume(1f)
        // The queue's own 3 s rule reads its simulated position, so it gets the real one first.
        queue.seek(if (transport.positionMs < 3000) 0f else 1f)
        _progress.value = 0f
        queue.previous()
        restart()
    }

    override fun toggle() {
        if (_progress.value >= 1f) transport.seekTo(0)
        val retry = queue.playback.value.phase == PlaybackPhase.Failed
        queue.toggle()
        if (retry) restart() else apply()
    }

    override fun seek(fraction: Float) {
        fadeInPending = false
        transport.setVolume(1f)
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
        val current = queue.playback.value
        if (current.queue.isEmpty() || current.phase == PlaybackPhase.Ended) return apply()
        transport.pause()
        resolving = scope.launch {
            val uri = uriFor(current.track)
            if (uri != null && uri == loaded) transport.seekTo(0) else {
                loaded = uri
                if (uri == null) queue.fail() else transport.load(uri, current.track)
            }
            apply()
        }
    }

    private fun apply() {
        val phase = queue.playback.value.phase
        if (phase == PlaybackPhase.Playing) {
            if (fadeInPending && crossfadeSeconds > 0) {
                fadeInStartedAtMs = SystemClock.elapsedRealtime()
                transport.setVolume(0.15f)
            } else {
                transport.setVolume(1f)
            }
            transport.play()
        } else {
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
        if (cfSec <= 0) return
        val cfMs = cfSec * 1000L
        if (fadeInPending) {
            val fadeInDuration = minOf(cfMs / 2L, 1800L).coerceAtLeast(400L)
            val elapsed = (SystemClock.elapsedRealtime() - fadeInStartedAtMs).coerceAtLeast(0L)
            if (elapsed >= fadeInDuration) {
                fadeInPending = false
                transport.setVolume(1f)
            } else {
                val vol = 0.15f + 0.85f * (elapsed.toFloat() / fadeInDuration.toFloat())
                transport.setVolume(vol.coerceIn(0.15f, 1f))
                return
            }
        }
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
