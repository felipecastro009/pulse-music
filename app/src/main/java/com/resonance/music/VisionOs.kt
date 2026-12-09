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
 * Audio formats with a direct URL from a visionOS player response. Formats with a cipher are skipped (the visionOS
 * client needs no signature solving; NewPipe covers the rest). DRM formats are kept with drm = true so the provider
 * filter drops them.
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

/** visionOS InnerTube client: anonymous (visitor id only) unless a session cookie is given. Blocking. */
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
            .header("User-Agent", "com.google.visionos.youtube/$VERSION(RealityDevice14,1; U; CPU visionOS 25_6_0 like Mac OS X; $gl)")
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

    private fun visitor(): String = synchronized(this) {
        visitor ?: (post("visitor_id", JsonObject(emptyMap()), null).str("responseContext", "visitorData")
            ?: throw IOException("No visitor id")).also { visitor = it }
    }

    /** Player response for [videoId]; retries cleanly on bot-check or auth LOGIN_REQUIRED. */
    fun player(videoId: String, cookie: String? = null): JsonObject {
        val body = buildJsonObject {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val res = post("player", body, visitor(), cookie)
        val status = res.str("playabilityStatus", "status")
        if (status == "OK") return res
        if (cookie != null && status == "LOGIN_REQUIRED") {
            val anon = runCatching { post("player", body, visitor(), null) }.getOrNull()
            if (anon?.str("playabilityStatus", "status") == "OK") return anon
        }
        val botCheck = status == "LOGIN_REQUIRED" &&
            res.str("playabilityStatus", "reason")?.contains("bot", ignoreCase = true) == true
        if (!botCheck) return res
        synchronized(this) { visitor = null }
        return post("player", body, visitor(), cookie)
    }

    private companion object {
        const val ORIGIN = "https://www.youtube.com"
        const val VERSION = "1.02"
        fun currentHl(): String = java.util.Locale.getDefault().language.lowercase(java.util.Locale.ROOT)
            .takeIf { it.matches(Regex("[a-z]{2,3}")) } ?: "pt"
        fun currentGl(): String = java.util.Locale.getDefault().country.uppercase(java.util.Locale.ROOT)
            .takeIf { it.matches(Regex("[A-Z]{2}")) } ?: "BR"
    }
}
