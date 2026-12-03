// SPDX-License-Identifier: GPL-3.0-or-later
// Derived from Prism (https://github.com/Yigder/Prism) at 38b926d082, GPL-3.0:
//   app/src/main/java/com/prism/music/data/innertube/Json.kt (at, str, obj, arr)
//   app/src/main/java/com/prism/music/data/innertube/InnerTube.kt (visionOsPost, visionVisitor, visionOsPlayer)
//   app/src/main/java/com/prism/music/data/stream/StreamResolver.kt (isProtected, parsePlayer's format filter)
// Adapted for Resonance (DEC-RAES-016/017): anonymous only, debug only behind BuildConfig.YTM_PILOT.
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

/** Anonymous visionOS InnerTube client: no Cookie nor Authorization, only a visitor id. Blocking. */
internal class VisionOsClient(private val http: OkHttpClient) {
    @Volatile
    private var visitor: String? = null

    private fun post(endpoint: String, body: JsonObject, visitor: String?): JsonObject {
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
                    put("hl", HL)
                    put("gl", GL)
                    put("utcOffsetMinutes", 0)
                    if (visitor != null) put("visitorData", visitor)
                }
            }
            body.forEach { (k, v) -> put(k, v) }
        }
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .header("User-Agent", "com.google.visionos.youtube/$VERSION(RealityDevice14,1; U; CPU visionOS 25_6_0 like Mac OS X; $GL)")
            .header("X-Goog-Api-Format-Version", "2")
            .header("X-YouTube-Client-Name", "101")
            .header("X-YouTube-Client-Version", VERSION)
            .apply { if (visitor != null) header("X-Goog-Visitor-Id", visitor) }
            .build()
        http.newCall(req).execute().use { resp ->
            val text = resp.body.string()
            if (!resp.isSuccessful) throw IOException("YouTube returned HTTP ${resp.code}")
            return Json.parseToJsonElement(text).jsonObject
        }
    }

    private fun visitor(): String =
        visitor ?: (post("visitor_id", JsonObject(emptyMap()), null).str("responseContext", "visitorData")
            ?: throw IOException("No visitor id")).also { visitor = it }

    /** Player response for [videoId]; a bot check gets one fresh visitor id and one more try. */
    fun player(videoId: String): JsonObject {
        val body = buildJsonObject {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val res = post("player", body, visitor())
        val botCheck = res.str("playabilityStatus", "status") == "LOGIN_REQUIRED" &&
            res.str("playabilityStatus", "reason")?.contains("bot", ignoreCase = true) == true
        if (!botCheck) return res
        visitor = null
        return post("player", body, visitor())
    }

    private companion object {
        const val VERSION = "1.02"
        const val HL = "pt"
        const val GL = "BR"
    }
}
