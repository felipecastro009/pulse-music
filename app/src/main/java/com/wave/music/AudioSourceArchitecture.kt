package com.wave.music

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

internal enum class AudioFileFormat(val label: String, val lossless: Boolean) {
    FLAC("FLAC", true),
    WAV("WAV", true),
    ALAC("ALAC", true),
    AAC("AAC", false),
    OPUS("OPUS", false),
    MP3("MP3", false),
    VORBIS("VORBIS", false),
    MP4("MP4", false),
    UNKNOWN("AUDIO", false);

    companion object {
        fun fromMimeAndName(mime: String?, displayName: String?): AudioFileFormat {
            val lowerMime = mime.orEmpty().lowercase(Locale.ROOT)
            val extension = displayName.orEmpty().substringAfterLast('.', "").lowercase(Locale.ROOT)
            return when {
                "flac" in lowerMime || extension == "flac" -> FLAC
                "wav" in lowerMime || "wave" in lowerMime || extension == "wav" -> WAV
                "alac" in lowerMime || extension == "alac" -> ALAC
                "opus" in lowerMime || extension == "opus" -> OPUS
                "vorbis" in lowerMime || "ogg" in lowerMime || extension in setOf("ogg", "oga") -> VORBIS
                "mpeg" in lowerMime || "mp3" in lowerMime || extension == "mp3" -> MP3
                "mp4" in lowerMime || "m4a" in lowerMime || extension in setOf("m4a", "mp4") -> AAC
                else -> UNKNOWN
            }
        }
    }
}

internal data class AudioSourceCapabilities(
    val streaming: Boolean,
    val downloadAllowed: Boolean,
    val formats: Set<AudioFileFormat>,
    val supportsLossless: Boolean,
    val supportsHiRes: Boolean = false,
    val supportsIsrc: Boolean = false,
    val supportsId: Boolean = false,
    val supportsMetadata: Boolean = true,
    val seekable: Boolean = true,
    val authRequired: Boolean = false
)

internal data class AudioSourceRequest(
    val track: Track,
    val qualityPreference: PlaybackQualityPreference,
    val youtubeQuality: AudioQuality,
    val allowNetwork: Boolean,
    val onWifi: Boolean,
    val allowFallback: Boolean,
    val losslessOnlyOnWifi: Boolean,
    val excludeUri: String? = null,
    /** True only for a real track start; prefetch, transport recovery and URL rotation must be false. */
    val allowPaidNetworkCall: Boolean = false
)

internal data class ResolvedAudioSource(
    val trackId: String,
    val uri: String,
    val provider: AudioSourceId,
    val format: AudioFileFormat? = null,
    val mimeType: String? = null,
    val codec: String? = null,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val expiresAtMs: Long? = null,
    val isLocal: Boolean = false,
    val downloadAllowed: Boolean = true,
    val seekable: Boolean = true,
    val matchKind: String? = null,
    val recordingId: String? = null,
    val catalogProvider: String = "youtube_music"
)

internal interface AudioSource {
    val id: AudioSourceId
    val capabilities: AudioSourceCapabilities
    val requiresNetwork: Boolean
    val costsCredits: Boolean get() = false
    suspend fun resolve(request: AudioSourceRequest): ResolvedAudioSource?
}

internal class AudioSourceRegistry(private val sources: List<AudioSource>) {
    private val byId = sources.associateBy { it.id }

    fun all(): List<AudioSource> = sources
    fun source(id: AudioSourceId): AudioSource? = byId[id]

    /** Registry order for UI; configured order is applied by the resolver. */
    fun orderedVisible(): List<AudioSource> = sources
}

internal data class AudioSourceResolveContext(
    val settings: AudioSourceSettings,
    val offlineOnly: Boolean,
    val onWifi: Boolean,
    val youtubeQuality: AudioQuality,
    val cacheScope: String,
    /** Paid sources may only be considered when the caller is resolving real playback. */
    val allowPaidSources: Boolean = false,
    /** Even on real playback, recovery/rotation must not create a new paid network resolution. */
    val allowPaidNetworkCalls: Boolean = false
)

internal data class AudioSourceCacheStats(
    val hits: Long,
    val misses: Long,
    val size: Int
)

internal data class AudioSourceCacheLookup(val hit: Boolean, val value: ResolvedAudioSource?)

internal class AudioSourceCache(private val maxEntries: Int = 64) {
    private data class Entry(val value: ResolvedAudioSource?, val expiresAtMs: Long)

    private val entries = object : LinkedHashMap<String, Entry>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean = size > maxEntries
    }
    private var hits = 0L
    private var misses = 0L

    @Synchronized
    fun lookup(key: String, nowMs: Long): AudioSourceCacheLookup {
        val entry = entries[key]
        if (entry == null || entry.expiresAtMs <= nowMs) {
            if (entry != null) entries.remove(key)
            misses++
            return AudioSourceCacheLookup(false, null)
        }
        hits++
        return AudioSourceCacheLookup(true, entry.value)
    }

    @Synchronized
    fun put(key: String, value: ResolvedAudioSource?, expiresAtMs: Long) {
        entries[key] = Entry(value, expiresAtMs)
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    @Synchronized
    fun stats(): AudioSourceCacheStats = AudioSourceCacheStats(hits, misses, entries.size)
}

internal class AudioSourceHealth(private val baseCooldownMs: Long = 30_000L, private val maxCooldownMs: Long = 5 * 60_000L) {
    private data class Failure(val count: Int, val untilMs: Long)
    private val failures = ConcurrentHashMap<AudioSourceId, Failure>()

    fun isAvailable(id: AudioSourceId, nowMs: Long): Boolean =
        (failures[id]?.untilMs ?: 0L) <= nowMs

    fun recordSuccess(id: AudioSourceId) {
        failures.remove(id)
    }

    fun recordFailure(id: AudioSourceId, nowMs: Long, retryAfterMs: Long? = null) {
        val previous = failures[id]
        val count = (previous?.count ?: 0) + 1
        val exponential = (baseCooldownMs shl (count - 1).coerceAtMost(4)).coerceAtMost(maxCooldownMs)
        val delay = maxOf(exponential, retryAfterMs ?: 0L).coerceAtMost(maxCooldownMs)
        failures[id] = Failure(count, nowMs + delay)
    }

    fun clear() = failures.clear()
}

internal enum class AudioQualityClass { HiRes, Lossless, High, Standard, Unknown }

internal object AudioQualityVerifier {
    fun classify(source: ResolvedAudioSource): AudioQualityClass {
        val format = source.format
        val lossless = source.codec?.uppercase(Locale.ROOT) in setOf("FLAC", "ALAC", "WAV", "PCM") ||
            format?.lossless == true
        if (lossless) {
            return if (source.sampleRateHz > 48_000 || source.bitDepth > 16) {
                AudioQualityClass.HiRes
            } else {
                AudioQualityClass.Lossless
            }
        }
        return when {
            source.bitrateKbps >= 160 || format == AudioFileFormat.AAC || format == AudioFileFormat.OPUS -> AudioQualityClass.High
            source.bitrateKbps > 0 || format != null -> AudioQualityClass.Standard
            else -> AudioQualityClass.Unknown
        }
    }

    fun classify(info: AudioStreamInfo): AudioQualityClass {
        val codec = info.codec.uppercase(Locale.ROOT)
        val format = info.format?.uppercase(Locale.ROOT)
        val lossless = codec in setOf("FLAC", "ALAC", "WAV", "PCM") ||
            format in setOf("FLAC", "ALAC", "WAV", "PCM")
        if (lossless) {
            return if (info.sampleRateHz > 48_000 || info.bitDepth > 16) {
                AudioQualityClass.HiRes
            } else {
                AudioQualityClass.Lossless
            }
        }
        return when {
            info.bitrateKbps >= 160 || codec in setOf("AAC", "OPUS") -> AudioQualityClass.High
            info.bitrateKbps > 0 || info.codec.isNotBlank() -> AudioQualityClass.Standard
            else -> AudioQualityClass.Unknown
        }
    }

    fun acceptable(source: ResolvedAudioSource, preference: PlaybackQualityPreference, allowFallback: Boolean): Boolean {
        if (preference != PlaybackQualityPreference.Lossless) return true
        return classify(source).let { it == AudioQualityClass.Lossless || it == AudioQualityClass.HiRes } || allowFallback
    }

    fun valid(source: ResolvedAudioSource): Boolean {
        if (source.uri.isBlank() || source.trackId.isBlank()) return false
        return when (source.provider) {
            AudioSourceId.YouTubeMusic -> source.uri.startsWith("https://", ignoreCase = true)
            AudioSourceId.Downloads -> source.uri.startsWith("file://", ignoreCase = true)
            AudioSourceId.LocalFiles -> source.uri.startsWith("content://", ignoreCase = true) ||
                source.uri.startsWith("file://", ignoreCase = true)
            else -> source.uri.startsWith("https://", ignoreCase = true)
        }
    }
}

/**
 * Resolves the effective audio source. It owns ordering, fallback, cache, single-flight and health;
 * UI/playback code only receives a [ResolvedAudioSource].
 */
internal class AudioSourceResolver(
    private val registry: AudioSourceRegistry,
    private val cache: AudioSourceCache = AudioSourceCache(),
    private val health: AudioSourceHealth = AudioSourceHealth(),
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ResolvedAudioSource?>>()

    suspend fun resolve(
        track: Track,
        context: AudioSourceResolveContext,
        excludeUri: String? = null
    ): ResolvedAudioSource? {
        val nowMs = now()
        val key = cacheKey(track, context)
        if (excludeUri == null) {
            val cached = cache.lookup(key, nowMs)
            if (cached.hit) {
                val value = cached.value
                if (value == null || value.expiresAtMs == null || value.expiresAtMs > nowMs) return value
            }
        }
        val flightKey = if (excludeUri == null) key else "$key|e:${excludeUri.hashCode()}"
        val existing = inFlight[flightKey]
        if (existing != null) return existing.await()
        val deferred = CompletableDeferred<ResolvedAudioSource?>()
        val previous = inFlight.putIfAbsent(flightKey, deferred)
        if (previous != null) return previous.await()
        return try {
            val result = resolveUncached(track, context, excludeUri)
            val expiresAt = when {
                result == null -> nowMs + NEGATIVE_TTL_MS
                result.isLocal -> nowMs + LOCAL_TTL_MS
                else -> {
                    val urlExpiry = result.expiresAtMs?.minus(30_000L)
                    val cap = nowMs + REMOTE_TTL_MS
                    (urlExpiry?.takeIf { it > nowMs } ?: cap).coerceAtMost(cap)
                }
            }
            cache.put(key, result, expiresAt)
            deferred.complete(result)
            result
        } catch (e: Throwable) {
            deferred.completeExceptionally(e)
            throw e
        } finally {
            inFlight.remove(flightKey, deferred)
        }
    }

    fun invalidate() {
        cache.clear()
        health.clear()
    }

    fun cacheStats(): AudioSourceCacheStats = cache.stats()

    private suspend fun resolveUncached(
        track: Track,
        context: AudioSourceResolveContext,
        excludeUri: String?
    ): ResolvedAudioSource? {
        val settings = context.settings
        var order = settings.order.filter { it in settings.enabled && registry.source(it) != null }
        if (order.isEmpty()) {
            order = registry.all().filter { it.id in settings.enabled }.map { it.id }
        }
        if (settings.quality == PlaybackQualityPreference.Automatic && settings.prioritizeFastStart) {
            // Fast start only moves non-network sources ahead; the configured order among
            // network sources (including paid Muzo and free YouTube Music) is preserved.
            order = order.sortedBy { id -> if (registry.source(id)?.requiresNetwork == true) 1 else 0 }
        }
        // Manual priority is the contract for High and Lossless. Never silently reorder a
        // paid source ahead of a free source; only Automatic fast start may move local sources up.
        val allowLosslessStream = !(settings.losslessOnlyOnWifi && !context.onWifi)
        for (id in order) {
            val source = registry.source(id) ?: continue
            val losslessOnly = settings.quality == PlaybackQualityPreference.Lossless
            if (source.requiresNetwork && context.offlineOnly) continue
            if (losslessOnly && !settings.allowFallback && !source.capabilities.supportsLossless) continue
            if (losslessOnly && !settings.allowFallback && source.requiresNetwork && !allowLosslessStream) continue
            if (source.costsCredits && !context.allowPaidSources) continue
            val nowMs = now()
            if (!health.isAvailable(id, nowMs)) continue
            val request = AudioSourceRequest(
                track = track,
                qualityPreference = settings.quality,
                youtubeQuality = context.youtubeQuality,
                allowNetwork = !context.offlineOnly,
                onWifi = context.onWifi,
                allowFallback = settings.allowFallback,
                losslessOnlyOnWifi = settings.losslessOnlyOnWifi,
                excludeUri = excludeUri,
                allowPaidNetworkCall = context.allowPaidNetworkCalls
            )
            val result = try {
                source.resolve(request)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val retryAfter = (e as? SyncHttpException)?.retryAfterMs ?: (e as? MuzoApiException)?.retryAfterMs
                health.recordFailure(id, nowMs, retryAfter)
                if (!settings.allowFallback) return null
                continue
            } ?: continue
            if (result.trackId != track.id || result.provider != id) continue
            if (result.uri.isBlank() || result.uri == excludeUri) continue
            if (result.expiresAtMs != null && result.expiresAtMs <= now()) continue
            if (!AudioQualityVerifier.valid(result)) continue
            if (source.requiresNetwork && !allowLosslessStream) {
                val tier = AudioQualityVerifier.classify(result)
                if (tier == AudioQualityClass.Lossless || tier == AudioQualityClass.HiRes) continue
            }
            if (!AudioQualityVerifier.acceptable(result, settings.quality, settings.allowFallback)) continue
            health.recordSuccess(id)
            return result
        }
        return null
    }

    private fun cacheKey(track: Track, context: AudioSourceResolveContext): String =
        "${context.cacheScope}|${track.id}|${track.seconds}|${context.settings.cacheIdentity()}|" +
            "${context.offlineOnly}|${context.onWifi}|${context.allowPaidSources}|${context.allowPaidNetworkCalls}"

    private companion object {
        const val LOCAL_TTL_MS = 30L * 60L * 1_000L
        const val REMOTE_TTL_MS = 10L * 60L * 1_000L
        const val NEGATIVE_TTL_MS = 60L * 1_000L
    }
}
