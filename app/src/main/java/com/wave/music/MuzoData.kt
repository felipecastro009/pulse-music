package com.wave.music

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal enum class MuzoFailureReason { InvalidInput, InvalidKey, PlanRequired, QuotaExhausted, RateLimited, ConsentRequired, Unavailable, Network, Unknown }

internal data class MuzoUsage(
    val usedToday: Int = 0,
    val dailyLimit: Int = 0,
    val remainingToday: Int = 0
)

internal data class MuzoAccountState(
    val configured: Boolean = false,
    val connected: Boolean = false,
    val testing: Boolean = false,
    /** Explicit permission for the next eligible paid stream lookup; never implied by the key or source switch. */
    val creditConsent: Boolean = false,
    val usage: MuzoUsage? = null,
    val failure: MuzoFailureReason? = null
)

internal sealed interface MuzoResult<out T> {
    data class Success<T>(val value: T) : MuzoResult<T>
    data class Failure(val reason: MuzoFailureReason, val retryAfterMs: Long? = null) : MuzoResult<Nothing>
}

internal data class MuzoStreamSelection(
    val url: String,
    val urls: List<String>,
    val format: AudioFileFormat,
    val mimeType: String,
    val codec: String,
    val declaredQuality: String?,
    val allowedHosts: Set<String>
)

internal class MuzoApiException(val reason: MuzoFailureReason, val retryAfterMs: Long? = null) : Exception(reason.name)

internal data class MuzoHttpResponse(val code: Int, val body: String, val retryAfterMs: Long? = null, val error: Throwable? = null)

internal interface MuzoTransport {
    suspend fun get(url: String, headers: Map<String, String>): MuzoHttpResponse
}

/** Separately owned HTTP client for the Muzo API. No Google cookies, no redirects, no logging of headers. */
internal class OkHttpMuzoTransport : MuzoTransport {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .cookieJar(CookieJar.NO_COOKIES)
        .build()

    override suspend fun get(url: String, headers: Map<String, String>): MuzoHttpResponse = withContext(Dispatchers.IO) {
        val request = try {
            Request.Builder().url(url).apply { headers.forEach { (name, value) -> header(name, value) } }.get().build()
        } catch (e: Exception) {
            return@withContext MuzoHttpResponse(0, "", error = e)
        }
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val retryAfter = response.header("Retry-After")?.let(::parseRetryAfterMs)
                MuzoHttpResponse(response.code, body.take(400_000), retryAfter)
            }
        } catch (e: Exception) {
            MuzoHttpResponse(0, "", error = e)
        }
    }

    private fun parseRetryAfterMs(raw: String): Long? {
        raw.trim().toLongOrNull()?.let { return (it * 1_000L).coerceAtLeast(0L) }
        return runCatching {
            val date = java.time.ZonedDateTime.parse(raw, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
            (date.toInstant().toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(0L)
        }.getOrNull()
    }
}

internal class MuzoClient(
    private val baseUrl: HttpUrl = "https://data.kouzu.in".toHttpUrl(),
    private val transport: MuzoTransport = OkHttpMuzoTransport()
) {
    private val videoIdPattern = Regex("^[A-Za-z0-9_-]{11}$")
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchUsage(apiKey: String): MuzoResult<MuzoUsage> {
        val url = baseUrl.newBuilder().addPathSegments("api/v1/user/usage").build().toString()
        val response = transport.get(url, mapOf("X-API-Key" to apiKey))
        transportFailure(response)?.let { return it }
        if (response.code !in 200..299) return MuzoResult.Failure(failureReason(response.code))
        return try {
            val obj = json.parseToJsonElement(response.body).jsonObject
            if (obj.string("status") != "ok" && obj["error"] != null) {
                return MuzoResult.Failure(failureReason(response.code, obj))
            }
            MuzoResult.Success(
                MuzoUsage(
                    usedToday = obj.int("usageToday").coerceAtLeast(0),
                    dailyLimit = obj.int("dailyLimit").coerceAtLeast(0),
                    remainingToday = obj.int("remainingToday").coerceAtLeast(0)
                )
            )
        } catch (_: Exception) {
            MuzoResult.Failure(MuzoFailureReason.Unknown)
        }
    }

    suspend fun resolveStream(videoId: String, preferLossless: Boolean, allowFallback: Boolean): MuzoResult<MuzoStreamSelection> {
        if (!videoIdPattern.matches(videoId)) return MuzoResult.Failure(MuzoFailureReason.InvalidInput)
        val url = baseUrl.newBuilder().addPathSegments("api/v1/stream").addQueryParameter("id", videoId).build().toString()
        val response = transport.get(url, mapOf("Authorization" to "Bearer ${MuzoStreamAuth.currentKey().orEmpty()}"))
        transportFailure(response)?.let { return it }
        if (response.code !in 200..299) return MuzoResult.Failure(failureReason(response.code))
        return try {
            val obj = json.parseToJsonElement(response.body).jsonObject
            val lossless = obj.stringList("losslessUrl", "losslessUrls", "url", "urls")
            val m4a = obj.stringList("m4aUrl", "m4aUrls")
            val allowedHosts = buildSet {
                obj.stringList("cdnInstances").forEach { raw -> httpsHost(raw)?.let(::add) }
                (lossless + m4a).forEach { raw -> httpsHost(raw)?.let(::add) }
            }
            val chosen = when {
                preferLossless && lossless.isNotEmpty() -> lossless to AudioFileFormat.FLAC
                !preferLossless && m4a.isNotEmpty() -> m4a to AudioFileFormat.AAC
                lossless.isNotEmpty() -> lossless to AudioFileFormat.FLAC
                m4a.isNotEmpty() -> m4a to AudioFileFormat.AAC
                else -> emptyList<String>() to AudioFileFormat.UNKNOWN
            }
            val urls = chosen.first.filter(::isSafeHttpsUrl)
            if (urls.isEmpty() || !allowFallback && preferLossless && chosen.second != AudioFileFormat.FLAC) {
                MuzoResult.Failure(MuzoFailureReason.Unavailable)
            } else {
                val format = chosen.second
                MuzoResult.Success(
                    MuzoStreamSelection(
                        url = urls.first(),
                        urls = urls,
                        format = format,
                        mimeType = if (format == AudioFileFormat.FLAC) "audio/flac" else "audio/mp4",
                        codec = if (format == AudioFileFormat.FLAC) "FLAC" else "M4A",
                        declaredQuality = obj.string("quality"),
                        allowedHosts = allowedHosts
                    )
                )
            }
        } catch (_: Exception) {
            MuzoResult.Failure(MuzoFailureReason.Unknown)
        }
    }

    private fun transportFailure(response: MuzoHttpResponse): MuzoResult.Failure? = when {
        response.error != null || response.code == 0 -> MuzoResult.Failure(MuzoFailureReason.Network)
        response.code == 401 || response.code == 403 -> MuzoResult.Failure(MuzoFailureReason.InvalidKey)
        response.code == 402 -> MuzoResult.Failure(MuzoFailureReason.PlanRequired)
        response.code == 429 -> MuzoResult.Failure(MuzoFailureReason.RateLimited, response.retryAfterMs)
        response.code in 500..599 -> MuzoResult.Failure(MuzoFailureReason.Unavailable, response.retryAfterMs)
        else -> null
    }

    private fun failureReason(code: Int): MuzoFailureReason = when {
        code == 401 || code == 403 -> MuzoFailureReason.InvalidKey
        code == 402 -> MuzoFailureReason.PlanRequired
        code == 429 -> MuzoFailureReason.RateLimited
        code == 404 || code == 400 -> MuzoFailureReason.Unavailable
        code >= 500 -> MuzoFailureReason.Unavailable
        else -> MuzoFailureReason.Unknown
    }

    private fun failureReason(code: Int, obj: JsonObject): MuzoFailureReason =
        if (obj["upgrade"] != null) MuzoFailureReason.PlanRequired else failureReason(code)

    private fun JsonObject.string(key: String): String? =
        this[key]?.let { it as? JsonPrimitive }?.contentOrNull?.takeIf(String::isNotBlank)

    private fun JsonObject.int(key: String): Int =
        this[key]?.let { it as? JsonPrimitive }?.intOrNull ?: 0

    private fun JsonObject.stringList(vararg keys: String): List<String> {
        val out = ArrayList<String>()
        for (key in keys) {
            when (val value = this[key]) {
                is JsonPrimitive -> value.contentOrNull?.takeIf(String::isNotBlank)?.let(out::add)
                is JsonArray -> value.forEach { element ->
                    (element as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)?.let(out::add)
                }
                else -> Unit
            }
        }
        return out.distinct()
    }

    private fun httpsHost(raw: String): String? {
        val parsed = runCatching { raw.toHttpUrl() }.getOrNull() ?: return null
        return parsed.takeIf { it.isHttps }?.host?.lowercase()
    }

    private fun isSafeHttpsUrl(raw: String): Boolean = httpsHost(raw) != null
}

/** In-memory allowlist for the authenticated Muzo CDN. The API key is never placed in a URL or a cached object. */
internal object MuzoStreamAuth {
    @Volatile private var key: String? = null
    @Volatile private var allowedHosts: Set<String> = emptySet()

    fun setKey(value: String?) { key = value?.takeIf(String::isNotBlank) }
    fun currentKey(): String? = key
    fun rememberHosts(hosts: Set<String>) {
        val clean = hosts.mapNotNull { it.lowercase().takeIf(::isSafeHost) }.toSet()
        if (clean.isNotEmpty()) allowedHosts = allowedHosts + clean
    }
    fun isAllowedHost(host: String?, scheme: String?): Boolean {
        val clean = host?.lowercase() ?: return false
        return scheme.equals("https", ignoreCase = true) && clean in allowedHosts && isSafeHost(clean)
    }
    fun isAllowedHost(uri: android.net.Uri): Boolean = isAllowedHost(uri.host, uri.scheme)
    fun authorizationFor(uri: android.net.Uri): String? {
        if (!isAllowedHost(uri)) return null
        return key?.let { "Bearer $it" }
    }
    fun clear() {
        key = null
        allowedHosts = emptySet()
    }
    private fun isSafeHost(host: String): Boolean =
        host.isNotBlank() && host != "localhost" && !host.matches(Regex("^(127\\.|10\\.|192\\.168\\.|172\\.(1[6-9]|2[0-9]|3[01])\\.|0\\.|\\[?::1\\]?$)"))
}

/** Encrypted Muzo credential store. The file lives in noBackupFilesDir and never contains plaintext keys. */
internal interface MuzoCredentialStore {
    suspend fun read(): String?
    suspend fun readCreditConsent(key: String): Boolean
    suspend fun write(key: String, creditConsent: Boolean = false): Boolean
    suspend fun clear()
}

internal class AndroidMuzoCredentialStore(dir: File) : MuzoCredentialStore {
    private val file = File(dir, "muzo-key.bin")

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec) }.generateKey()
    }

    /** Encrypted payload is either the legacy raw key or "v2\n<key>\n<consent 0|1>". */
    private suspend fun readPayload(): String? = withContext(Dispatchers.IO) {
        if (!file.isFile) return@withContext null
        runCatching {
            val bytes = file.readBytes()
            if (bytes.size <= IV + TAG_BYTES) return@runCatching null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV))
            val clear = cipher.doFinal(bytes, IV, bytes.size - IV)
            try {
                String(clear)
            } finally {
                clear.fill(0)
            }
        }.getOrElse { file.delete(); null }
    }

    override suspend fun read(): String? {
        val payload = readPayload() ?: return null
        return if (payload.startsWith("v2\n")) {
            payload.split("\n").getOrNull(1)?.takeIf(::isValidKey)
        } else {
            payload.takeIf(::isValidKey)
        }
    }

    override suspend fun readCreditConsent(key: String): Boolean {
        val payload = readPayload() ?: return false
        if (!payload.startsWith("v2\n")) return false
        val parts = payload.split("\n")
        return parts.getOrNull(1) == key && parts.getOrNull(2) == "1"
    }

    override suspend fun write(key: String, creditConsent: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (!isValidKey(key)) return@runCatching false
            val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
            val raw = "v2\n$key\n${if (creditConsent) "1" else "0"}".toByteArray()
            val payload = try {
                cipher.iv + cipher.doFinal(raw)
            } finally {
                raw.fill(0)
            }
            val temp = File(file.parentFile, "${file.name}.tmp")
            try {
                temp.writeBytes(payload)
                if (!temp.renameTo(file)) file.writeBytes(payload)
            } finally {
                temp.delete()
            }
            true
        }.getOrDefault(false)
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) { file.delete() }
    }

    internal companion object {
        private const val ALIAS = "wave-muzo-api-key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV = 12
        private const val TAG_BYTES = 16
        private val SAFE_KEY = Regex("^[\\x21-\\x7E]{8,256}$")
        fun isValidKey(value: String): Boolean = SAFE_KEY.matches(value)
    }
}

internal class MuzoDataManager(
    private val store: MuzoCredentialStore,
    private val client: MuzoClient = MuzoClient(),
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    private val _state = MutableStateFlow(MuzoAccountState())
    val state = _state.asStateFlow()
    @Volatile private var key: String? = null
    private val generation = java.util.concurrent.atomic.AtomicLong(0)
    private data class CachedStream(val selection: MuzoStreamSelection, val expiresAtMs: Long, var nextIndex: Int = 0)
    private val streamCache = object : LinkedHashMap<String, CachedStream>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedStream>?): Boolean = size > 16
    }

    /** Reads the encrypted key/consent only; it never performs a network request. */
    suspend fun initialize() {
        val stored = runCatching { store.read() }.getOrNull()
        val consent = stored?.let { runCatching { store.readCreditConsent(it) }.getOrDefault(false) } == true
        key = stored
        generation.incrementAndGet()
        MuzoStreamAuth.setKey(stored)
        synchronized(streamCache) { streamCache.clear() }
        _state.value = MuzoAccountState(
            configured = stored != null,
            connected = stored != null,
            creditConsent = stored != null && consent
        )
    }

    fun isConfigured(): Boolean = !key.isNullOrBlank()
    fun isConnected(): Boolean = _state.value.connected
    fun isCreditConsentGranted(): Boolean = _state.value.creditConsent
    fun currentKeyForDisplay(): String? = key

    /** Non-secret identity for resolver caches; includes credential/consent generation. */
    fun cacheTag(): String = "muzo:${if (isConfigured()) 1 else 0}${if (isConnected()) 1 else 0}" +
        "${if (isCreditConsentGranted()) 1 else 0}:${generation.get()}"

    suspend fun validateAndSave(candidate: String): MuzoResult<MuzoUsage> {
        val clean = candidate.trim()
        if (!AndroidMuzoCredentialStore.isValidKey(clean)) {
            _state.update { it.copy(failure = MuzoFailureReason.InvalidInput) }
            return MuzoResult.Failure(MuzoFailureReason.InvalidInput)
        }
        _state.update { it.copy(testing = true, failure = null) }
        return when (val result = client.fetchUsage(clean)) {
            is MuzoResult.Success -> {
                // Replacing the credential revokes any prior spending permission. Re-saving
                // the same key keeps an explicit consent only; a new key always starts off.
                val sameKey = clean == key
                val keepConsent = sameKey && _state.value.creditConsent
                val saved = store.write(clean, keepConsent)
                if (!saved) {
                    _state.update { it.copy(testing = false, failure = MuzoFailureReason.Unknown) }
                    MuzoResult.Failure(MuzoFailureReason.Unknown)
                } else {
                    key = clean
                    generation.incrementAndGet()
                    MuzoStreamAuth.setKey(clean)
                    synchronized(streamCache) { streamCache.clear() }
                    _state.value = MuzoAccountState(
                        configured = true,
                        connected = true,
                        creditConsent = keepConsent,
                        usage = result.value
                    )
                    result
                }
            }
            is MuzoResult.Failure -> {
                _state.update { it.copy(testing = false, failure = result.reason) }
                result
            }
        }
    }

    suspend fun refreshUsage(): MuzoResult<MuzoUsage> {
        val current = key ?: return MuzoResult.Failure(MuzoFailureReason.InvalidKey)
        _state.update { it.copy(testing = true, failure = null) }
        return when (val result = client.fetchUsage(current)) {
            is MuzoResult.Success -> {
                _state.update { it.copy(testing = false, connected = true, usage = result.value, failure = null) }
                result
            }
            is MuzoResult.Failure -> {
                if (result.reason == MuzoFailureReason.InvalidKey) {
                    generation.incrementAndGet()
                    synchronized(streamCache) { streamCache.clear() }
                }
                _state.update {
                    it.copy(testing = false, failure = result.reason, connected = if (result.reason == MuzoFailureReason.InvalidKey) false else it.connected)
                }
                result
            }
        }
    }

    suspend fun testConnection(): MuzoResult<MuzoUsage> = refreshUsage()

    suspend fun setCreditConsent(granted: Boolean): Boolean {
        val apiKey = key ?: return false
        if (!_state.value.connected) return false
        if (_state.value.creditConsent == granted) return true
        val saved = runCatching { store.write(apiKey, granted) }.getOrDefault(false)
        if (!saved) {
            _state.update { it.copy(failure = MuzoFailureReason.Unknown) }
            return false
        }
        generation.incrementAndGet()
        _state.update { it.copy(creditConsent = granted) }
        return true
    }

    suspend fun disconnect() {
        runCatching { store.clear() }
        key = null
        generation.incrementAndGet()
        MuzoStreamAuth.clear()
        synchronized(streamCache) { streamCache.clear() }
        _state.value = MuzoAccountState()
    }

    /**
     * @param allowNetwork false is used by prefetch and transport recovery; it may only rotate
     * an already-resolved cached URL and can never send a paid API request.
     */
    suspend fun resolveStream(
        trackId: String,
        preferLossless: Boolean,
        allowFallback: Boolean,
        excludeUri: String?,
        allowNetwork: Boolean = false
    ): MuzoResult<MuzoStreamSelection> {
        val apiKey = key ?: return MuzoResult.Failure(MuzoFailureReason.InvalidKey)
        if (!_state.value.connected) return MuzoResult.Failure(MuzoFailureReason.Unavailable)
        if (!_state.value.creditConsent) return MuzoResult.Failure(MuzoFailureReason.ConsentRequired)
        val videoId = trackId.removePrefix(YTM_PREFIX)
        val cacheKey = "$videoId|${if (preferLossless) "lossless" else "m4a"}|${if (allowFallback) "fallback" else "strict"}"
        val startGeneration = generation.get()
        val nowMs = now()
        synchronized(streamCache) {
            val cached = streamCache[cacheKey]
            if (cached != null && cached.expiresAtMs > nowMs) {
                if (generation.get() != startGeneration) return MuzoResult.Failure(MuzoFailureReason.ConsentRequired)
                if (excludeUri == null) {
                    MuzoStreamAuth.setKey(apiKey)
                    return MuzoResult.Success(cached.selection)
                }
                val remaining = cached.selection.urls.filter { it != excludeUri }
                if (remaining.isEmpty()) return MuzoResult.Failure(MuzoFailureReason.Unavailable)
                val rotated = cached.selection.copy(url = remaining.first(), urls = remaining)
                streamCache[cacheKey] = cached.copy(selection = rotated)
                return MuzoResult.Success(rotated)
            }
        }
        if (!allowNetwork) return MuzoResult.Failure(MuzoFailureReason.Unavailable)
        MuzoStreamAuth.setKey(apiKey)
        return when (val result = client.resolveStream(videoId, preferLossless, allowFallback)) {
            is MuzoResult.Success -> {
                if (generation.get() != startGeneration || key != apiKey || !_state.value.connected || !_state.value.creditConsent) {
                    return MuzoResult.Failure(MuzoFailureReason.ConsentRequired)
                }
                MuzoStreamAuth.setKey(apiKey)
                MuzoStreamAuth.rememberHosts(result.value.allowedHosts)
                synchronized(streamCache) {
                    streamCache[cacheKey] = CachedStream(result.value, nowMs + STREAM_CACHE_MS)
                }
                result
            }
            is MuzoResult.Failure -> {
                if (result.reason == MuzoFailureReason.InvalidKey) {
                    generation.incrementAndGet()
                    synchronized(streamCache) { streamCache.clear() }
                    _state.update { it.copy(connected = false, failure = result.reason) }
                }
                result
            }
        }
    }

    private companion object {
        const val STREAM_CACHE_MS = 30L * 60L * 1_000L
    }
}
