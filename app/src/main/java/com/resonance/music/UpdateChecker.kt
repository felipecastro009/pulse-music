package com.resonance.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val name: String = ""
)

internal sealed interface UpdateCheckResult {
    data class UpdateAvailable(val tag: String, val url: String) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data object Error : UpdateCheckResult
}

internal object UpdateChecker {
    private const val RELEASES_URL = "https://api.github.com/repos/felipecastro009/pulse-music/releases?per_page=1"
    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun checkLatest(currentVersion: String = BuildConfig.VERSION_NAME): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(RELEASES_URL)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "PulseMusic/$currentVersion")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching UpdateCheckResult.Error
                    val body = resp.body?.string().orEmpty()
                    val latest = json.decodeFromString<List<GitHubReleaseDto>>(body).firstOrNull()
                        ?: return@runCatching UpdateCheckResult.UpToDate(currentVersion)
                    val cleanTag = latest.tagName.removePrefix("v").trim()
                    val cleanCurrent = currentVersion.removePrefix("v").trim()
                    if (cleanTag.isNotBlank() && isNewerVersion(cleanTag, cleanCurrent)) {
                        UpdateCheckResult.UpdateAvailable(latest.tagName, latest.htmlUrl)
                    } else {
                        UpdateCheckResult.UpToDate(currentVersion)
                    }
                }
            }.getOrDefault(UpdateCheckResult.Error)
        }

    internal fun isNewerVersion(candidate: String, current: String): Boolean {
        if (candidate == current) return false
        val a = candidate.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val b = current.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val max = maxOf(a.size, b.size)
        for (i in 0 until max) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av > bv
        }
        return candidate > current
    }
}
