package com.resonance.music

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Serializable
internal data class OfflineTrackRecord(
    val trackId: String,
    val fileName: String,
    val sizeBytes: Long,
    val snapshotJson: String,
    val downloadedAt: Long
)

/**
 * Manages real offline audio downloads stored under `filesDir/audio/` (which is whitelisted by [Media3Transport]).
 * Downloads write atomically to a `.part` file before renaming so corrupt/partial files are never played.
 */
internal class OfflineDownloadManager(context: Context) {
    private val appContext = context.applicationContext
    private val audioDir = File(appContext.filesDir, "audio").apply { mkdirs() }
    private val manifestFile = File(appContext.filesDir, "offline_tracks.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .build()

    private val SAFE_FILE_NAME = Regex("^dl_[0-9a-f]{24}\\.m4a$")
    private val MAX_DOWNLOAD_BYTES = 250L * 1024L * 1024L

    init {
        audioDir.listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
    }

    private fun safeAudioFile(fileName: String): File? {
        if (!SAFE_FILE_NAME.matches(fileName)) return null
        val candidate = File(audioDir, fileName).canonicalFile
        return candidate.takeIf { it.parentFile == audioDir.canonicalFile }
    }

    private fun isAllowedDownloadUrl(raw: String): Boolean {
        val parsed = raw.toHttpUrlOrNull() ?: return false
        if (parsed.scheme != "https") return false
        val host = parsed.host.lowercase(java.util.Locale.ROOT)
        return host == "googlevideo.com" || host.endsWith(".googlevideo.com")
    }

    private val _records = MutableStateFlow<Map<String, OfflineTrackRecord>>(loadManifest())
    private val _downloadedIds = MutableStateFlow(_records.value.keys)
    val downloadedIds = _downloadedIds.asStateFlow()

    private val _downloading = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloading = _downloading.asStateFlow()

    private val _progress = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    /** Bytes written and expected total per track being downloaded. */
    val progress = _progress.asStateFlow()

    private val control = DownloadControl()
    private val activeCalls = java.util.concurrent.ConcurrentHashMap<String, okhttp3.Call>()
    @Volatile private var running = 0

    private val _paused = MutableStateFlow(false)
    /** True while downloads wait between range chunks; they resume with the next Range request, not from zero. */
    val paused = _paused.asStateFlow()

    fun isDownloading(trackId: String) = trackId in _downloading.value

    /** Cancels the downloads of [trackIds], running or queued; a running one drops its `.part` file. */
    fun cancel(trackIds: Collection<String>) {
        if (running == 0) return
        control.cancel(trackIds)
        trackIds.forEach { activeCalls[it]?.cancel() }
    }

    fun setPaused(paused: Boolean) {
        control.paused = paused
        _paused.value = paused
    }

    /** Ends one download run; a pause never outlives the last run, so the next download starts unpaused. */
    private fun endRun() {
        if (--running == 0) setPaused(false)
    }

    private fun report(trackId: String, bytes: Long, total: Long) {
        val state = DownloadProgress(bytes, total)
        _progress.update { it + (trackId to state) }
        _downloading.update { it + (trackId to (state.fraction ?: 0f).coerceIn(0.02f, 0.99f)) }
    }

    private val _totalBytes = MutableStateFlow(_records.value.values.sumOf(OfflineTrackRecord::sizeBytes))
    val totalBytes = _totalBytes.asStateFlow()

    private val _tracks = MutableStateFlow(parseTracks(_records.value))
    val tracks = _tracks.asStateFlow()

    private fun safeFileName(trackId: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(trackId.toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
        return "dl_$hex.m4a"
    }

    private fun loadManifest(): Map<String, OfflineTrackRecord> {
        if (!manifestFile.isFile) return emptyMap()
        val parsed = runCatching {
            json.decodeFromString<List<OfflineTrackRecord>>(manifestFile.readText())
        }.getOrDefault(emptyList())
        return parsed.filter { safeAudioFile(it.fileName)?.isFile == true }
            .associateBy(OfflineTrackRecord::trackId)
    }

    private fun persistManifest(map: Map<String, OfflineTrackRecord>) {
        runCatching {
            val tmp = File(appContext.filesDir, "offline_tracks.json.tmp")
            tmp.writeText(json.encodeToString(map.values.toList()))
            tmp.renameTo(manifestFile)
        }
    }

    private fun parseTracks(map: Map<String, OfflineTrackRecord>): List<Track> =
        map.values.sortedByDescending(OfflineTrackRecord::downloadedAt).mapNotNull { rec ->
            runCatching { libraryTrack(rec.snapshotJson) }.getOrNull()
        }

    private fun publish(map: Map<String, OfflineTrackRecord>) {
        _records.value = map
        _downloadedIds.value = map.keys
        _totalBytes.value = map.values.sumOf(OfflineTrackRecord::sizeBytes)
        _tracks.value = parseTracks(map)
        persistManifest(map)
    }

    fun localUri(trackId: String): String? {
        val rec = _records.value[trackId] ?: return null
        val file = safeAudioFile(rec.fileName) ?: return null
        return if (file.isFile && file.length() > 0L) Uri.fromFile(file).toString() else null
    }

    fun isDownloaded(trackId: String): Boolean = localUri(trackId) != null

    suspend fun download(track: Track, resolveStreamUrl: suspend (Track) -> String?): Boolean {
        if (isDownloaded(track.id)) return true
        if (track.id in _downloading.value) return false
        _downloading.update { it + (track.id to 0f) }
        _progress.update { it + (track.id to DownloadProgress(0L, 0L)) }
        running++
        return try {
            withContext(Dispatchers.IO) {
                val url = resolveStreamUrl(track)
                if (url.isNullOrBlank() || !isAllowedDownloadUrl(url)) {
                    if (BuildConfig.DEBUG) android.util.Log.w("PulseOffline", "Rejected stream URL for ${track.id}")
                    return@withContext false
                }
                val targetName = safeFileName(track.id)
                val partFile = File(audioDir, "$targetName.part")
                val finalFile = safeAudioFile(targetName) ?: return@withContext false
                if (partFile.exists()) partFile.delete()
                var promoted = false
                try {
                    val chunkBytes = 512L * 1024L
                    var offset = 0L
                    var totalBytesExpected = -1L
                    var success = false

                    FileOutputStream(partFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (offset < MAX_DOWNLOAD_BYTES) {
                            // Pause waits here, between chunks: the next chunk continues with a Range from [offset].
                            while (control.paused && !control.isCancelled(track.id)) delay(200L)
                            if (control.isCancelled(track.id)) break
                            val rangeEnd = if (totalBytesExpected > 0L) {
                                minOf(offset + chunkBytes - 1L, totalBytesExpected - 1L)
                            } else {
                                offset + chunkBytes - 1L
                            }
                            val req = Request.Builder()
                                .url(url)
                                .header("Range", "bytes=$offset-$rangeEnd")
                                .build()
                            val call = http.newCall(req).also { activeCalls[track.id] = it }
                            val status = call.execute().use { resp ->
                                if (!isAllowedDownloadUrl(resp.request.url.toString())) return@use -1
                                if (!resp.isSuccessful && resp.code != 206) {
                                    if (BuildConfig.DEBUG) android.util.Log.w("PulseOffline", "HTTP ${resp.code} downloading ${track.id}")
                                    return@use -1
                                }
                                if (resp.code == 206 && totalBytesExpected <= 0L) {
                                    val cr = resp.header("Content-Range").orEmpty()
                                    totalBytesExpected = cr.substringAfter('/', "").toLongOrNull() ?: -1L
                                    if (totalBytesExpected > MAX_DOWNLOAD_BYTES) return@use -1
                                } else if (resp.code == 200) {
                                    totalBytesExpected = resp.body.contentLength()
                                    if (totalBytesExpected > MAX_DOWNLOAD_BYTES) return@use -1
                                }
                                var chunkWritten = 0L
                                var lastProgressEmitMs = 0L
                                resp.body.byteStream().use { input ->
                                    var read = input.read(buf)
                                    while (read >= 0) {
                                        if (offset + read > MAX_DOWNLOAD_BYTES) return@use -1
                                        output.write(buf, 0, read)
                                        chunkWritten += read
                                        offset += read
                                        val nowMs = System.currentTimeMillis()
                                        if (nowMs - lastProgressEmitMs >= 120L || (totalBytesExpected > 0L && offset >= totalBytesExpected)) {
                                            lastProgressEmitMs = nowMs
                                            report(track.id, offset, totalBytesExpected)
                                        }
                                        read = input.read(buf)
                                    }
                                }
                                if (resp.code == 200 || chunkWritten == 0L) 1 else 0
                            }
                            if (status < 0) break
                            if (status == 1 || (totalBytesExpected > 0L && offset >= totalBytesExpected)) {
                                success = offset > 0L
                                break
                            }
                        }
                        output.flush()
                    }

                    if (!success || offset <= 0L || control.isCancelled(track.id)) return@withContext false
                    if (finalFile.exists()) finalFile.delete()
                    if (!partFile.renameTo(finalFile)) return@withContext false
                    promoted = true
                    val record = OfflineTrackRecord(
                        trackId = track.id,
                        fileName = targetName,
                        sizeBytes = finalFile.length(),
                        snapshotJson = track.librarySnapshot(),
                        downloadedAt = System.currentTimeMillis()
                    )
                    publish(_records.value + (track.id to record))
                    true
                } finally {
                    if (!promoted) partFile.delete()
                }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) android.util.Log.w("PulseOffline", "Download failed (${e.javaClass.simpleName})")
            false
        } finally {
            activeCalls.remove(track.id)
            control.clear(listOf(track.id))
            endRun()
            _downloading.update { it - track.id }
            _progress.update { it - track.id }
        }
    }

    /**
     * Downloads all missing tracks in [tracks] sequentially, returning the number of newly downloaded tracks.
     */
    suspend fun downloadAll(tracks: List<Track>, resolveStreamUrl: suspend (Track) -> String?): Int {
        var count = 0
        running++
        try {
            for (track in tracks.distinctBy(Track::id)) {
                if (!track.available || isDownloaded(track.id)) continue
                if (control.consumeCancel(track.id)) continue
                if (download(track, resolveStreamUrl)) count++
            }
        } finally {
            control.clear(tracks.map(Track::id))
            endRun()
        }
        return count
    }

    fun remove(trackId: String) {
        val rec = _records.value[trackId] ?: return
        safeAudioFile(rec.fileName)?.delete()
        publish(_records.value - trackId)
    }

    fun clearAll() {
        _records.value.values.forEach { File(audioDir, it.fileName).delete() }
        audioDir.listFiles()?.filter { it.name.startsWith("dl_") }?.forEach { it.delete() }
        publish(emptyMap())
    }
}
