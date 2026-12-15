package com.resonance.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Privacy-preserving SponsorBlock client & skip coordinator.
 * Uses the 4-hex-char SHA-256 hash prefix API (`sponsor.ajay.app/api/skipSegments/{prefix}`)
 * so the exact videoId is never sent in plaintext to SponsorBlock.
 * Includes a 1.5s manual-seek cooldown so users can intentionally scrub back into a skipped segment.
 */
internal data class SponsorSegment(
    val category: String,
    val startMs: Long,
    val endMs: Long
)

internal object SponsorBlockClient {
    val DEFAULT_CATEGORIES = listOf(
        "sponsor",
        "music_offtopic",
        "intro",
        "outro",
        "selfpromo",
        "interaction",
        "filler"
    )

    private val http = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val cache = object : LinkedHashMap<String, List<SponsorSegment>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<SponsorSegment>>?) = size > 64
    }

    internal fun sha256Prefix4(videoId: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(videoId.toByteArray(Charsets.UTF_8))
        return buildString(4) {
            append(String.format("%02x", digest[0]))
            append(String.format("%02x", digest[1]))
        }
    }

    suspend fun fetchSegments(
        videoId: String,
        categories: List<String> = DEFAULT_CATEGORIES
    ): List<SponsorSegment> {
        val cleanId = videoId.removePrefix(YTM_PREFIX).trim()
        if (cleanId.length < 8) return emptyList()
        synchronized(cache) {
            cache[cleanId]?.let { return it }
        }
        return withContext(Dispatchers.IO) {
            val prefix = sha256Prefix4(cleanId)
            val catsJson = categories.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }
            val encodedCats = URLEncoder.encode(catsJson, "UTF-8")
            val url = "https://sponsor.ajay.app/api/skipSegments/$prefix?categories=$encodedCats&actionTypes=%5B%22skip%22%5D&service=YouTube"
            val result = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "PulseMusic/1.0")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (resp.code == 404 || !resp.isSuccessful) return@use emptyList<SponsorSegment>()
                    val body = resp.body.string()
                    if (body.length > 256 * 1024) return@use emptyList<SponsorSegment>()
                    parseResponse(body, cleanId)
                }
            }.getOrDefault(emptyList())
            synchronized(cache) { cache[cleanId] = result }
            result
        }
    }

    internal fun parseResponse(jsonBody: String, targetVideoId: String): List<SponsorSegment> {
        val out = ArrayList<SponsorSegment>()
        val root = runCatching { Json.parseToJsonElement(jsonBody) as? JsonArray }.getOrNull() ?: return emptyList()
        for (el in root) {
            val entry = el as? JsonObject ?: continue
            val vid = (entry["videoID"] as? JsonPrimitive)?.content ?: continue
            if (vid != targetVideoId) continue
            val segs = entry["segments"] as? JsonArray ?: continue
            for (segEl in segs) {
                val seg = segEl as? JsonObject ?: continue
                val cat = (seg["category"] as? JsonPrimitive)?.content.orEmpty()
                val arr = seg["segment"] as? JsonArray ?: continue
                if (arr.size < 2) continue
                val startSec = (arr[0] as? JsonPrimitive)?.doubleOrNull ?: continue
                val endSec = (arr[1] as? JsonPrimitive)?.doubleOrNull ?: continue
                val startMs = (startSec * 1000.0).toLong()
                val endMs = (endSec * 1000.0).toLong()
                if (startMs >= 0L && endMs > startMs + 300L) {
                    out += SponsorSegment(cat, startMs, endMs)
                }
            }
        }
        return out.sortedBy { it.startMs }
    }

    fun clearCache() = synchronized(cache) { cache.clear() }
}

/**
 * Stateful skip-decision helper with 1.5s manual-seek cooldown and anti-loop guard.
 */
internal class SponsorSkipController {
    private var lastSkippedEndMs: Long = -1L
    private var userSeekCooldownUntilMs: Long = 0L

    fun onUserSeek(nowMs: Long = System.currentTimeMillis()) {
        lastSkippedEndMs = -1L
        userSeekCooldownUntilMs = nowMs + USER_SEEK_COOLDOWN_MS
    }

    fun onTrackChanged() {
        lastSkippedEndMs = -1L
        userSeekCooldownUntilMs = 0L
    }

    fun targetSkipEndMs(
        positionMs: Long,
        segments: List<SponsorSegment>,
        nowMs: Long = System.currentTimeMillis()
    ): Long? {
        if (segments.isEmpty() || nowMs < userSeekCooldownUntilMs) return null
        val active = segments.firstOrNull { positionMs in it.startMs until (it.endMs - MIN_SKIP_MS) } ?: return null
        if (active.endMs == lastSkippedEndMs) return null
        lastSkippedEndMs = active.endMs
        return active.endMs
    }

    private companion object {
        const val USER_SEEK_COOLDOWN_MS = 1_500L
        const val MIN_SKIP_MS = 250L
    }
}
