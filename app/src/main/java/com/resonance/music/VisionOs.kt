// SPDX-License-Identifier: GPL-3.0-or-later
// Derived from Prism by Yigder (https://github.com/Yigder/Prism) at 38b926d082, GPL-3.0:
//   app/src/main/java/com/prism/music/data/innertube/Json.kt (at, str, obj, arr)
//   app/src/main/java/com/prism/music/data/innertube/InnerTube.kt (visionOsPost, visionVisitor, visionOsPlayer)
//   app/src/main/java/com/prism/music/data/stream/StreamResolver.kt (isProtected, parsePlayer's format filter)
// Adapted for Resonance (DEC-RAES-016/017): debug only behind BuildConfig.YTM_PILOT; anonymous unless a session
// exists (V16-11), in which case the player call carries Cookie and SAPISIDHASH.
package com.resonance.music

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

internal fun JsonElement?.at(vararg path: Any): JsonElement? {
    var cur: JsonElement? = this
    for (p in path) {
        cur = when {
            cur is JsonObject && p is String -> cur[p]
            cur is JsonArray && p is Int -> cur.getOrNull(if (p < 0) cur.size + p else p)
            else -> null
        } ?: return null
    }
    return cur
}

internal fun JsonElement?.str(vararg path: Any): String? =
    (at(*path) as? JsonPrimitive)?.takeIf { it.isString || it.content != "null" }?.content

internal fun JsonElement?.obj(vararg path: Any): JsonObject? = at(*path) as? JsonObject
internal fun JsonElement?.arr(vararg path: Any): JsonArray? = at(*path) as? JsonArray

/** A format YouTube has copy-protected: it is never picked nor decrypted (mandatory filter, DEC-RAES-016). */
internal fun isProtected(format: JsonObject): Boolean = format.arr("drmFamilies")?.isNotEmpty() == true

/**
 * Audio formats with a direct URL from a player response (visionOS or ANDROID_VR). Formats with a cipher are skipped
 * (native clients return direct URLs without JS signature solving). DRM formats are kept with drm = true so the
 * provider filter drops them.
 */
internal fun visionOsAudio(res: JsonObject): List<YtmFormat> {
    if (res.str("playabilityStatus", "status") != "OK") return emptyList()
    return res.arr("streamingData", "adaptiveFormats").orEmpty().mapNotNull { element ->
        val o = element as? JsonObject ?: return@mapNotNull null
        val mime = o.str("mimeType") ?: return@mapNotNull null
        val url = o.str("url") ?: return@mapNotNull null
        if (!mime.startsWith("audio/")) return@mapNotNull null
        val bitrate = (o.str("averageBitrate") ?: o.str("bitrate"))?.toIntOrNull() ?: 0
        YtmFormat(url, mime.substringBefore(";").trim(), bitrate, isProtected(o))
    }
}

/**
 * Extracts best 16:9 MP4 video-only + best audio adaptive streams (or muxed MP4 fallback) from a native player
 * response, enforcing [isAllowedHost] and skipping DRM-protected formats.
 */
internal fun visionOsVideoStreams(res: JsonObject, isAllowedHost: (String) -> Boolean): YtmVideoStreams? {
    if (res.str("playabilityStatus", "status") != "OK") return null
    val adaptive = res.arr("streamingData", "adaptiveFormats").orEmpty().mapNotNull { it as? JsonObject }
    val bestVideoOnly = adaptive
        .filter { o ->
            val mime = o.str("mimeType").orEmpty()
            val url = o.str("url").orEmpty()
            !isProtected(o) && mime.startsWith("video/mp4", ignoreCase = true) && isAllowedHost(url)
        }
        .maxByOrNull { o ->
            val h = o.str("height")?.toIntOrNull() ?: 0
            val score = if (h in 480..1080) h else h / 2
            val avcBonus = if (o.str("mimeType").orEmpty().contains("avc1", ignoreCase = true)) 100_000_000L else 0L
            avcBonus + score * 10_000L + ((o.str("averageBitrate") ?: o.str("bitrate"))?.toLongOrNull() ?: 0L) / 1000L
        }
    val bestAudio = adaptive
        .filter { o ->
            val mime = o.str("mimeType").orEmpty()
            val url = o.str("url").orEmpty()
            !isProtected(o) && mime.startsWith("audio/", ignoreCase = true) && isAllowedHost(url)
        }
        .maxByOrNull { o ->
            val mp4Bonus = if (o.str("mimeType").orEmpty().startsWith("audio/mp4", ignoreCase = true)) 1_000_000 else 0
            mp4Bonus + ((o.str("averageBitrate") ?: o.str("bitrate"))?.toIntOrNull() ?: 0)
        }
    if (bestVideoOnly != null && bestAudio != null) {
        val vUrl = bestVideoOnly.str("url")
        val aUrl = bestAudio.str("url")
        if (vUrl != null && aUrl != null) return YtmVideoStreams(videoUrl = vUrl, audioUrl = aUrl)
    }
    val muxed = res.arr("streamingData", "formats").orEmpty()
        .mapNotNull { it as? JsonObject }
        .filter { o ->
            val mime = o.str("mimeType").orEmpty()
            val url = o.str("url").orEmpty()
            !isProtected(o) && mime.startsWith("video/", ignoreCase = true) && isAllowedHost(url)
        }
        .maxByOrNull { o -> o.str("height")?.toIntOrNull() ?: 0 }
    return muxed?.str("url")?.let { YtmVideoStreams(videoUrl = it, audioUrl = null) }
}

/**
 * Client identities of the native InnerTube ladder. googlevideo URLs carry the issuing client in the `c=` query
 * parameter and must be fetched with that client's User-Agent, so every UA lives here (used by [VisionOsClient]
 * and by `ChunkedYouTubeDataSource`).
 */
internal object YtClientIdentity {
    const val VISIONOS_VERSION = "1.02"
    const val IOS_VERSION = "20.10.4"
    const val IOS_UA = "com.google.ios.youtube/$IOS_VERSION (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
    const val IOS_MUSIC_VERSION = "7.27"
    const val IOS_MUSIC_UA = "com.google.ios.youtubemusic/$IOS_MUSIC_VERSION (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
    const val VR_VERSION = "1.65.10"
    const val VR_UA = "com.google.android.apps.youtube.vr.oculus/$VR_VERSION (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    fun visionOsUa(gl: String): String =
        "com.google.visionos.youtube/$VISIONOS_VERSION(RealityDevice14,1; U; CPU visionOS 25_6_0 like Mac OS X; $gl)"

    /** User-Agent matching the `c=` client of a googlevideo URL; unknown or missing clients get the visionOS one. */
    fun userAgentForUrl(url: String, gl: String = currentGl()): String = when (googleVideoClient(url)) {
        "IOS_MUSIC" -> IOS_MUSIC_UA
        "IOS" -> IOS_UA
        "ANDROID_VR" -> VR_UA
        else -> visionOsUa(gl)
    }

    fun currentHl(): String = java.util.Locale.getDefault().language.lowercase(java.util.Locale.ROOT)
        .takeIf { it.matches(Regex("[a-z]{2,3}")) } ?: "pt"
    fun currentGl(): String = java.util.Locale.getDefault().country.uppercase(java.util.Locale.ROOT)
        .takeIf { it.matches(Regex("[A-Z]{2}")) } ?: "BR"
}

/** The `c=` (issuing client) query parameter of a googlevideo URL, e.g. IOS_MUSIC, IOS, ANDROID_VR, VISIONOS. */
internal fun googleVideoClient(url: String): String? = url.toHttpUrlOrNull()?.queryParameter("c")

/** [url] with exactly one `range=start-endInclusive` query parameter (any existing one is replaced). */
internal fun googleVideoRangeUrl(url: String, start: Long, endInclusive: Long): String {
    val parsed = url.toHttpUrlOrNull() ?: return url + (if ('?' in url) '&' else '?') + "range=$start-$endInclusive"
    return parsed.newBuilder().removeAllQueryParameters("range").addQueryParameter("range", "$start-$endInclusive").build().toString()
}

/** Offset of the seek-safety probe: ~75% into the stream when `clen` is known (late ranges are what PO-token 403s hit). */
internal fun probeRangeStart(url: String): Long {
    val clen = url.toHttpUrlOrNull()?.queryParameter("clen")?.toLongOrNull() ?: return 524_288L
    return if (clen > 16L) (clen / 4L * 3L).coerceAtMost(clen - 8L) else 0L
}

/**
 * Clients a video's player response must not come from, because a stream from them already failed with HTTP 403/410
 * (V19 seek fix). [VisionOsClient.player] skips stages whose client is listed; bounded, in memory only.
 */
internal object RejectedStreamClients {
    private val byVideo = object : LinkedHashMap<String, Set<String>>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Set<String>>?) = size > 64
    }

    @Synchronized fun reject(videoId: String, client: String?) {
        byVideo[videoId] = byVideo[videoId].orEmpty() + (client ?: "VISIONOS")
    }

    @Synchronized fun rejected(videoId: String): Set<String> = byVideo[videoId].orEmpty()
    @Synchronized fun clear() = byVideo.clear()
}

/** Native InnerTube player client: tries visionOS first (signed-in or anonymous), then ANDROID_VR as fallback. */
internal class VisionOsClient(private val http: OkHttpClient) {
    @Volatile
    private var visitor: String? = null

    private fun post(endpoint: String, body: JsonObject, visitor: String?, cookie: String? = null): JsonObject {
        val auth = cookie?.let { sapisidHash(it, ORIGIN, System.currentTimeMillis() / 1000) }
        val payload = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "VISIONOS")
                    put("clientVersion", VERSION)
                    put("clientScreen", "WATCH")
                    put("platform", "MOBILE")
                    put("deviceMake", "Apple")
                    put("deviceModel", "RealityDevice14,1")
                    put("osName", "visionOS")
                    put("osVersion", "25.6.0.23O471")
                    put("hl", currentHl())
                    put("gl", currentGl())
                    put("utcOffsetMinutes", 0)
                    if (visitor != null) put("visitorData", visitor)
                }
            }
            body.forEach { (k, v) -> put(k, v) }
        }
        val gl = currentGl()
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .header("User-Agent", YtClientIdentity.visionOsUa(gl))
            .header("X-Goog-Api-Format-Version", "2")
            .header("X-YouTube-Client-Name", "101")
            .header("X-YouTube-Client-Version", VERSION)
            .apply { if (visitor != null) header("X-Goog-Visitor-Id", visitor) }
            .apply {
                if (cookie != null && auth != null) {
                    header("Cookie", cookie)
                    header("Authorization", auth)
                    header("Origin", ORIGIN)
                    header("X-Origin", ORIGIN)
                    header("X-Goog-AuthUser", "0")
                }
            }
            .build()
        http.newCall(req).execute().use { resp ->
            val text = resp.body.string()
            if (!resp.isSuccessful) throw IOException("YouTube returned HTTP ${resp.code}")
            return Json.parseToJsonElement(text).jsonObject
        }
    }

    private fun postIos(videoId: String, visitor: String?): JsonObject {
        val payload = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "IOS")
                    put("clientVersion", IOS_VERSION)
                    put("deviceMake", "Apple")
                    put("deviceModel", "iPhone16,2")
                    put("osName", "iPhone")
                    put("osVersion", "18.3.2.22D82")
                    put("hl", currentHl())
                    put("gl", currentGl())
                    put("utcOffsetMinutes", 0)
                    if (visitor != null) put("visitorData", visitor)
                }
            }
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .header("User-Agent", IOS_UA)
            .header("X-Goog-Api-Format-Version", "2")
            .header("X-YouTube-Client-Name", "5")
            .header("X-YouTube-Client-Version", IOS_VERSION)
            .apply { if (visitor != null) header("X-Goog-Visitor-Id", visitor) }
            .build()
        http.newCall(req).execute().use { resp ->
            val text = resp.body.string()
            if (!resp.isSuccessful) throw IOException("YouTube iOS returned HTTP ${resp.code}")
            return Json.parseToJsonElement(text).jsonObject
        }
    }

    private fun postAndroidVr(videoId: String, visitor: String?): JsonObject {
        val payload = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "ANDROID_VR")
                    put("clientVersion", VR_VERSION)
                    put("deviceMake", "Oculus")
                    put("deviceModel", "Quest 3")
                    put("osName", "Android")
                    put("osVersion", "12L")
                    put("androidSdkVersion", 32)
                    put("hl", currentHl())
                    put("gl", currentGl())
                    put("utcOffsetMinutes", 0)
                    if (visitor != null) put("visitorData", visitor)
                }
            }
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .header("User-Agent", VR_UA)
            .header("X-Goog-Api-Format-Version", "2")
            .header("X-YouTube-Client-Name", "28")
            .header("X-YouTube-Client-Version", VR_VERSION)
            .apply { if (visitor != null) header("X-Goog-Visitor-Id", visitor) }
            .build()
        http.newCall(req).execute().use { resp ->
            val text = resp.body.string()
            if (!resp.isSuccessful) throw IOException("YouTube VR returned HTTP ${resp.code}")
            return Json.parseToJsonElement(text).jsonObject
        }
    }

    private fun hasDirectStreams(res: JsonObject): Boolean {
        if (res.str("playabilityStatus", "status") != "OK") return false
        val adaptive = res.arr("streamingData", "adaptiveFormats").orEmpty()
        val muxed = res.arr("streamingData", "formats").orEmpty()
        return (adaptive + muxed).any { el ->
            val o = el as? JsonObject ?: return@any false
            !isProtected(o) && o.str("url") != null
        }
    }

    private fun visitor(): String = synchronized(this) {
        visitor ?: (post("visitor_id", JsonObject(emptyMap()), null).str("responseContext", "visitorData")
            ?: throw IOException("No visitor id")).also { visitor = it }
    }

    private fun postIosMusic(videoId: String, visitor: String?, cookie: String): JsonObject {
        val auth = sapisidHash(cookie, MUSIC_ORIGIN, System.currentTimeMillis() / 1000)
        val payload = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "IOS_MUSIC")
                    put("clientVersion", IOS_MUSIC_VERSION)
                    put("deviceMake", "Apple")
                    put("deviceModel", "iPhone16,2")
                    put("osName", "iPhone")
                    put("osVersion", "18.3.2.22D82")
                    put("hl", currentHl())
                    put("gl", currentGl())
                    put("utcOffsetMinutes", 0)
                    if (visitor != null) put("visitorData", visitor)
                }
            }
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val req = Request.Builder()
            .url("$MUSIC_ORIGIN/youtubei/v1/player?prettyPrint=false")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .header("User-Agent", IOS_MUSIC_UA)
            .header("X-Goog-Api-Format-Version", "2")
            .header("X-YouTube-Client-Name", "26")
            .header("X-YouTube-Client-Version", IOS_MUSIC_VERSION)
            .apply { if (visitor != null) header("X-Goog-Visitor-Id", visitor) }
            .apply {
                if (auth != null) {
                    header("Cookie", cookie)
                    header("Authorization", auth)
                    header("Origin", MUSIC_ORIGIN)
                    header("X-Origin", MUSIC_ORIGIN)
                    header("X-Goog-AuthUser", "0")
                }
            }
            .build()
        http.newCall(req).execute().use { resp ->
            val text = resp.body.string()
            if (!resp.isSuccessful) throw IOException("YouTube Music iOS returned HTTP ${resp.code}")
            return Json.parseToJsonElement(text).jsonObject
        }
    }

    private fun bestPremiumAudioUrl(res: JsonObject): Pair<Int, String>? {
        if (res.str("playabilityStatus", "status") != "OK") return null
        val best = res.arr("streamingData", "adaptiveFormats").orEmpty()
            .mapNotNull { it as? JsonObject }
            .filter { o ->
                val mime = o.str("mimeType").orEmpty()
                val br = (o.str("averageBitrate") ?: o.str("bitrate"))?.toIntOrNull() ?: 0
                !isProtected(o) && mime.startsWith("audio/") && br >= 200_000 && o.str("url") != null
            }
            .maxByOrNull { (it.str("averageBitrate") ?: it.str("bitrate"))?.toIntOrNull() ?: 0 }
            ?: return null
        val url = best.str("url") ?: return null
        val br = (best.str("averageBitrate") ?: best.str("bitrate"))?.toIntOrNull() ?: 0
        return br to url
    }

    private fun audioSummary(res: JsonObject?): String {
        if (res == null) return "null"
        val st = res.str("playabilityStatus", "status")
        val fmts = res.arr("streamingData", "adaptiveFormats").orEmpty()
            .mapNotNull { it as? JsonObject }
            .filter { it.str("mimeType").orEmpty().startsWith("audio/") && it.str("url") != null && !isProtected(it) }
            .map { "${it.str("itag")}:${((it.str("averageBitrate") ?: it.str("bitrate"))?.toIntOrNull() ?: 0) / 1000}k" }
        return "status=$st fmts=$fmts"
    }

    /**
     * Proves a late-offset 8-byte range request succeeds (no GVS PO-token HTTP 403 on seek) before committing to a
     * Premium stream; the probe sits at ~75% of `clen` so streams that only serve the start are rejected up front.
     */
    private fun probeRangeOk(rawUrl: String, userAgent: String): Int = runCatching {
        val start = probeRangeStart(rawUrl)
        val req = Request.Builder()
            .url(googleVideoRangeUrl(rawUrl, start, start + 7L))
            .header("User-Agent", userAgent)
            .build()
        http.newCall(req).execute().use { resp -> resp.code }
    }.getOrDefault(-1)

    /**
     * Player response for [videoId]:
     * 1. When signed in, tries authenticated IOS_MUSIC (music.youtube.com) then authenticated VISIONOS to unlock
     *    Premium 256 kbps (itag 141 AAC / 774 Opus), verifying mid-track seek safety with an 8-byte probe.
     * 2. Otherwise uses anonymous visionOS with visitorData (zero PO-token 403s on seek),
     *    with signed-in fallback for age-restricted/private videos, then ANDROID_VR / iOS.
     */
    fun player(videoId: String, cookie: String? = null): JsonObject {
        val body = buildJsonObject {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val v = runCatching { visitor() }.getOrNull()
        val rejected = RejectedStreamClients.rejected(videoId)

        // After a 403/410 on this video, the signed-in Premium stages are skipped: the ladder restarts at anonymous visionOS.
        var authedVision: JsonObject? = null
        if (cookie != null && rejected.isEmpty()) {
            val iosMusic = runCatching { postIosMusic(videoId, v, cookie) }.getOrNull()
            val iosMusicPrem = iosMusic?.let(::bestPremiumAudioUrl)
            if (iosMusic != null && iosMusicPrem != null) {
                val code = probeRangeOk(iosMusicPrem.second, IOS_MUSIC_UA)
                debugLog { "IOS_MUSIC $videoId ${audioSummary(iosMusic)} probe=$code" }
                if (code == 200 || code == 206) return iosMusic
            } else {
                debugLog { "IOS_MUSIC $videoId ${audioSummary(iosMusic)}" }
            }
        }
        if (cookie != null && ("VISIONOS" !in rejected)) {
            authedVision = runCatching { post("player", body, v, cookie) }.getOrNull()
            val visionPrem = authedVision?.let(::bestPremiumAudioUrl)
            if (authedVision != null && visionPrem != null && rejected.isEmpty()) {
                val code = probeRangeOk(visionPrem.second, YtClientIdentity.visionOsUa(currentGl()))
                debugLog { "VISIONOS_AUTH $videoId ${audioSummary(authedVision)} probe=$code" }
                if (code == 200 || code == 206) return authedVision
            } else {
                debugLog { "VISIONOS_AUTH $videoId ${audioSummary(authedVision)}" }
            }
        }

        // Standard seek-safe anonymous visionOS path.
        var res = if ("VISIONOS" in rejected) null else runCatching { post("player", body, v, null) }.getOrNull()
        if (res != null && hasDirectStreams(res)) return res

        // Refresh visitor once if bot-checked on anonymous visionOS.
        if (res?.str("playabilityStatus", "status") == "LOGIN_REQUIRED") {
            synchronized(this) { visitor = null }
            val freshV = runCatching { visitor() }.getOrNull()
            val retry = runCatching { post("player", body, freshV, null) }.getOrNull()
            if (retry != null && hasDirectStreams(retry)) return retry
            if (retry != null) res = retry
        }

        // Signed-in visionOS fallback (e.g. age-restricted or account-only content).
        if (authedVision != null && "VISIONOS" !in rejected && hasDirectStreams(authedVision)) return authedVision

        // Native ANDROID_VR / iOS fallbacks.
        val vr = if ("ANDROID_VR" in rejected) null else runCatching { postAndroidVr(videoId, visitor) }.getOrNull()
        if (vr != null && hasDirectStreams(vr)) return vr

        val ios = if ("IOS" in rejected) null else runCatching { postIos(videoId, visitor) }.getOrNull()
        if (ios != null && hasDirectStreams(ios)) return ios
        return res ?: authedVision ?: vr ?: ios ?: throw IOException("Unable to load player response for $videoId")
    }

    private companion object {
        const val ORIGIN = "https://www.youtube.com"
        const val MUSIC_ORIGIN = "https://music.youtube.com"
        const val VERSION = YtClientIdentity.VISIONOS_VERSION
        const val IOS_VERSION = YtClientIdentity.IOS_VERSION
        const val IOS_UA = YtClientIdentity.IOS_UA
        const val IOS_MUSIC_VERSION = YtClientIdentity.IOS_MUSIC_VERSION
        const val IOS_MUSIC_UA = YtClientIdentity.IOS_MUSIC_UA
        const val VR_VERSION = YtClientIdentity.VR_VERSION
        const val VR_UA = YtClientIdentity.VR_UA
        fun currentHl(): String = YtClientIdentity.currentHl()
        fun currentGl(): String = YtClientIdentity.currentGl()
        fun debugLog(message: () -> String) {
            if (BuildConfig.DEBUG) android.util.Log.i("PulseAudio", message())
        }
    }
}
