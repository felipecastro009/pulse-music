// SPDX-License-Identifier: GPL-3.0-or-later
// Session detection derived from Prism by Yigder (https://github.com/Yigder/Prism) at 38b926d082, GPL-3.0:
//   app/src/main/java/com/prism/music/ui/screens/LoginScreen.kt (checkCookies: SAPISID / __Secure-3PAPISID)
// Adapted for Wave (DEC-RAES-015/017): gated by BuildConfig.YTM_PILOT (currently enabled in release too; pending Felipe's
// distribution decision), the session lives only in an encrypted file in noBackupFilesDir.
// Cookie values are never logged, shown or written anywhere else.
package com.wave.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// Login flag (DEC-RAES-017): follows BuildConfig.YTM_PILOT, which the release build currently enables (pending decision).
internal var youTubeMusicLogin = BuildConfig.YTM_PILOT

private val SESSION_COOKIES = setOf("SAPISID", "__Secure-3PAPISID")

/** True when a Cookie header for music.youtube.com carries a signed-in session. Only names are inspected. */
internal fun hasYtmSession(cookieHeader: String?): Boolean =
    cookieHeader?.split(';')?.any { it.trim().substringBefore('=') in SESSION_COOKIES } == true

/** InnerTube Authorization header for a signed-in session, or null without SAPISID. */
internal fun sapisidHash(cookieHeader: String, origin: String, nowSeconds: Long): String? {
    val sapisid = cookieHeader.split(';').map(String::trim).firstNotNullOfOrNull { part ->
        part.substringAfter('=').takeIf { part.substringBefore('=') in SESSION_COOKIES && it.isNotEmpty() }
    } ?: return null
    val digest = MessageDigest.getInstance("SHA-1").digest("$nowSeconds $sapisid $origin".toByteArray())
    return "SAPISIDHASH ${nowSeconds}_" + digest.joinToString("") { "%02x".format(it) }
}

private val LOGOUT_HTTP = okhttp3.OkHttpClient.Builder()
    .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
    .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
    .callTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
    .followRedirects(false)
    .followSslRedirects(false)
    .qaAudit()
    .build()

/**
 * Asks YouTube to end the session behind [cookieHeader]. The stored header only carries youtube.com cookies, so it is
 * sent to that host alone and redirects are never followed (no cookie reaches another host). Blocking; failures ignored.
 */
internal fun requestServerLogout(cookieHeader: String) {
    runCatching {
        val request = okhttp3.Request.Builder()
            .url("https://www.youtube.com/logout")
            .header("Cookie", cookieHeader)
            .build()
        LOGOUT_HTTP.newCall(request).execute().close()
    }
}

/** Where the session cookie is kept; the app uses [KeystoreSessionStore], JVM tests use a fake. */
interface SessionStore {
    fun read(): String?
    fun write(cookie: String)
    fun clear()

    /** Non-secret, opaque cache scope for the current session. Not the cookie. */
    fun readScope(): String? = null
    fun writeScope(scope: String) {}
    fun clearScope() {}
}

/** Holds the YouTube Music session; [cookie] is null on the anonymous path (the default). */
class YouTubeMusicSession(
    private val store: SessionStore,
    private val clearWebCookies: () -> Unit = {},
    private val serverLogout: (String) -> Unit = ::requestServerLogout,
    private val newScope: () -> String = {
        java.util.UUID.randomUUID().toString().replace("-", "")
    },
    deferLoad: Boolean = false
) {
    private val lock = Any()
    @Volatile private var loaded = false
    @Volatile private var cached: String? = null
    private val _signedIn = MutableStateFlow(false)
    val signedIn = _signedIn.asStateFlow()

    // Cache ownership follows a session, not the cookie bytes. A random scope survives a restart
    // while the same session is stored; sign-in and sign-out rotate it before remote UI reads it.
    private val _cacheScope = MutableStateFlow(ANONYMOUS_CACHE_SCOPE)
    val cacheScopeFlow: StateFlow<String> = _cacheScope.asStateFlow()
    val cacheScope: String get() = _cacheScope.value

    init {
        if (!deferLoad) hydrateFromStore()
    }

    /** Called before the scope flow changes, so owners can clear remote state before UI observes it. */
    @Volatile
    var onScopeChanged: (() -> Unit)? = null

    private fun readPersisted(): Pair<String?, String> {
        val cookie = runCatching { store.read() }.getOrNull()?.takeIf(::hasYtmSession)
        if (cookie == null) return null to ANONYMOUS_CACHE_SCOPE
        val scope = runCatching { store.readScope() }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: newScope().also { runCatching { store.writeScope(it) } }
        return cookie to scope
    }

    private fun hydrateFromStore() {
        val (cookie, scope) = readPersisted()
        synchronized(lock) {
            if (loaded) return
            applyPersisted(cookie, scope)
        }
    }

    private fun applyPersisted(cookie: String?, scope: String) {
        cached = cookie
        _signedIn.value = cookie != null
        _cacheScope.value = if (cookie != null) scope else ANONYMOUS_CACHE_SCOPE
        loaded = true
    }

    /**
     * App startup uses this to keep the Keystore read off the main thread. Until it resolves the
     * session is anonymous (never a stored-logout decision); no private request uses a wrong cookie.
     */
    suspend fun loadDeferred() {
        if (loaded) return
        val (cookie, scope) = withContext(Dispatchers.IO) { readPersisted() }
        synchronized(lock) {
            if (loaded) return
            applyPersisted(cookie, scope)
        }
    }

    fun cookie(): String? = cached

    /** Keeps [cookieHeader] only when it is a signed-in session; returns whether it was kept. */
    fun signIn(cookieHeader: String?): Boolean {
        if (cookieHeader == null || !hasYtmSession(cookieHeader)) return false
        if (runCatching { store.write(cookieHeader) }.isFailure) return false
        cached = cookieHeader
        val scope = newScope()
        runCatching { store.writeScope(scope) }
        onScopeChanged?.invoke()
        synchronized(lock) {
            _cacheScope.value = scope
            _signedIn.value = true
            loaded = true
        }
        return true
    }

    /** Best-effort server-side logout on a background thread, then wipes the local session. */
    fun signOut() {
        cached?.let { cookie -> Thread { runCatching { serverLogout(cookie) } }.apply { isDaemon = true }.start() }
        store.clear()
        store.clearScope()
        clearWebCookies()
        cached = null
        onScopeChanged?.invoke()
        synchronized(lock) {
            _cacheScope.value = ANONYMOUS_CACHE_SCOPE
            _signedIn.value = false
            loaded = true
        }
    }

    private companion object {
        const val ANONYMOUS_CACHE_SCOPE = "anonymous"
    }
}

/**
 * AES-GCM with a non-exportable Android Keystore key. The file lives in noBackupFilesDir, which Android excludes
 * from cloud backup and from device-to-device transfer.
 */
class KeystoreSessionStore(dir: File) : SessionStore {
    private val file = File(dir, "ytm-session.bin")
    private val scopeFile = File(dir, "ytm-cache-scope")

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = android.security.keystore.KeyGenParameterSpec.Builder(
            ALIAS, android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
        ).setKeySize(256)
            .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec) }.generateKey()
    }

    @Synchronized
    override fun read(): String? {
        if (!file.exists()) return null
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size <= IV + GCM_TAG_BYTES) {
                file.delete()
                return null
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV))
            val clear = cipher.doFinal(bytes, IV, bytes.size - IV)
            try {
                String(clear)
            } finally {
                clear.fill(0)
            }
        }.getOrElse {
            file.delete()
            null
        }
    }

    @Synchronized
    override fun write(cookie: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val raw = cookie.toByteArray()
        val payload = try {
            cipher.iv + cipher.doFinal(raw)
        } finally {
            raw.fill(0)
        }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        try {
            tmp.writeBytes(payload)
            if (!tmp.renameTo(file)) {
                file.writeBytes(payload)
            }
        } finally {
            tmp.delete()
        }
    }

    @Synchronized
    override fun clear() {
        file.delete()
    }

    @Synchronized
    override fun readScope(): String? = runCatching {
        scopeFile.takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    @Synchronized
    override fun writeScope(scope: String) {
        runCatching { scopeFile.writeText(scope) }
    }

    @Synchronized
    override fun clearScope() {
        scopeFile.delete()
    }

    private companion object {
        const val ALIAS = "wave-ytm-session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV = 12
        const val GCM_TAG_BYTES = 16
    }
}
