// SPDX-License-Identifier: GPL-3.0-or-later
// Session detection derived from Prism by Yigder (https://github.com/Yigder/Prism) at 38b926d082, GPL-3.0:
//   app/src/main/java/com/prism/music/ui/screens/LoginScreen.kt (checkCookies: SAPISID / __Secure-3PAPISID)
// Adapted for Resonance (DEC-RAES-015/017): gated by BuildConfig.YTM_PILOT (currently enabled in release too; pending Felipe's
// distribution decision), the session lives only in an encrypted file in noBackupFilesDir.
// Cookie values are never logged, shown or written anywhere else.
package com.resonance.music

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
}

/** Holds the YouTube Music session; [cookie] is null on the anonymous path (the default). */
class YouTubeMusicSession(
    private val store: SessionStore,
    private val clearWebCookies: () -> Unit = {},
    private val serverLogout: (String) -> Unit = ::requestServerLogout
) {
    @Volatile
    private var cached: String? = runCatching { store.read() }.getOrNull()?.takeIf(::hasYtmSession)
    private val _signedIn = MutableStateFlow(cached != null)
    val signedIn = _signedIn.asStateFlow()

    fun cookie(): String? = cached

    /** Keeps [cookieHeader] only when it is a signed-in session; returns whether it was kept. */
    fun signIn(cookieHeader: String?): Boolean {
        if (cookieHeader == null || !hasYtmSession(cookieHeader)) return false
        if (runCatching { store.write(cookieHeader) }.isFailure) return false
        cached = cookieHeader
        _signedIn.value = true
        return true
    }

    /** Best-effort server-side logout on a background thread, then wipes the local session. */
    fun signOut() {
        cached?.let { cookie -> Thread { runCatching { serverLogout(cookie) } }.apply { isDaemon = true }.start() }
        store.clear()
        clearWebCookies()
        cached = null
        _signedIn.value = false
    }
}

/**
 * AES-GCM with a non-exportable Android Keystore key. The file lives in noBackupFilesDir, which Android excludes
 * from cloud backup and from device-to-device transfer.
 */
class KeystoreSessionStore(dir: File) : SessionStore {
    private val file = File(dir, "ytm-session.bin")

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

    private companion object {
        const val ALIAS = "resonance-ytm-session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV = 12
        const val GCM_TAG_BYTES = 16
    }
}
