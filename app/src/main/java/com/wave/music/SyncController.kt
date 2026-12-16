package com.wave.music

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal enum class SyncPhase { SYNCED, SYNCING, WAITING_CONNECTION, PENDING, SESSION_EXPIRED, PARTIAL_FAILURE, CONFLICT }

internal data class SyncStatus(
    val phase: SyncPhase,
    val pending: Int,
    val lastSuccessAtMs: Long,
    val lastError: String?
)

private class SyncPermanent(message: String) : IOException(message)
private class SyncConflict : IOException("conflict")
private class SyncTemporary(message: String) : IOException(message)

/**
 * Durable, account-scoped outbox worker. Every network mutation is first written to Room, so a
 * process death or a temporary outage cannot silently lose the user's intent. A single worker
 * serializes mutations (protecting dependent playlist operations) and retries with bounded backoff.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SyncController(
    private val scope: CoroutineScope,
    private val dao: SyncDao,
    private val accountScope: StateFlow<String>,
    private val signedIn: StateFlow<Boolean>,
    private val autoSyncEnabled: () -> Boolean = { true },
    private val cookie: () -> String?,
    private val historyEnabled: () -> Boolean,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val onRemoteLibraryChanged: () -> Unit = {},
    private val onWakeRequested: () -> Unit = {}
) {
    private val syncClient by lazy { InnerTubeClient(AUTH_HTTP, region = { YtClientIdentity.catalogRegion() }) }
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val _running = MutableStateFlow(false)
    private val _lastSuccess = MutableStateFlow(0L)
    private val _lastError = MutableStateFlow<String?>(null)
    private var worker: Job? = null

    val pendingCount: StateFlow<Int> = accountScope.flatMapLatest { dao.pendingCount(it) }
        .stateIn(scope, SharingStarted.Eagerly, 0)

    val links: StateFlow<List<PlaylistSyncRow>> = accountScope.flatMapLatest { dao.observeLinks(it) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val conflicts: StateFlow<List<PlaylistSyncRow>> = accountScope.flatMapLatest { dao.observeLinks(it) }
        .map { rows -> rows.filter { it.lastError == CONFLICT } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val status: StateFlow<SyncStatus> = combine(
        pendingCount, signedIn, _running, _lastSuccess, _lastError
    ) { pending, signed, running, last, error ->
        val phase = when {
            !signed -> SyncPhase.WAITING_CONNECTION
            pending > 0 && running -> SyncPhase.SYNCING
            error == CONFLICT || error == "TRUNCATED" -> SyncPhase.CONFLICT
            error == "SESSION_EXPIRED" -> SyncPhase.SESSION_EXPIRED
            error != null -> SyncPhase.PARTIAL_FAILURE
            pending > 0 -> SyncPhase.PENDING
            else -> SyncPhase.SYNCED
        }
        SyncStatus(phase, pending, last, error)
    }.stateIn(scope, SharingStarted.Eagerly, SyncStatus(SyncPhase.WAITING_CONNECTION, 0, 0L, null))

    fun start() {
        if (worker?.isActive == true) return
        scope.launch {
            accountScope.collectLatest { account ->
                val meta = dao.meta(account)
                _lastSuccess.value = meta?.lastSuccessAtMs ?: 0L
                _lastError.value = meta?.lastError
            }
        }
        scope.launch { signedIn.collect { wake.trySend(Unit) } }
        worker = scope.launch(Dispatchers.IO) {
            while (isActive) {
                if (!processNext()) {
                    withTimeoutOrNull(30_000L) { wake.receive() }
                }
            }
        }
    }

    fun wake() {
        wake.trySend(Unit)
        runCatching { onWakeRequested() }
    }

    /** Used by the WorkManager drainer: process currently due rows without starting the polling loop. */
    suspend fun drainDue(maxOperations: Int = 100) {
        repeat(maxOperations) { if (!processNext()) return }
    }

    suspend fun enqueueLike(track: Track, liked: Boolean): Boolean {
        if (!track.id.startsWith(YTM_PREFIX)) return false
        return enqueueLikeId(track.id.removePrefix(YTM_PREFIX), liked)
    }

    suspend fun enqueueLikeId(videoId: String, liked: Boolean): Boolean {
        if (!signedIn.value || videoId.isBlank()) return false
        val account = accountScope.value
        val target = videoId
        dao.cancelPending(account, SyncKind.LIKE, target)
        dao.insertOutbox(SyncOutboxRow(
            accountScope = account, kind = SyncKind.LIKE, targetId = target,
            value = liked.toString(), createdAtMs = now()
        ))
        wake()
        return true
    }

    suspend fun enqueueAlbum(albumId: String, liked: Boolean): Boolean {
        if (!signedIn.value || albumId.isBlank()) return false
        val account = accountScope.value
        dao.cancelPending(account, SyncKind.ALBUM, albumId)
        dao.insertOutbox(SyncOutboxRow(
            accountScope = account, kind = SyncKind.ALBUM, targetId = albumId,
            value = liked.toString(), createdAtMs = now()
        ))
        wake()
        return true
    }

    suspend fun enqueueArtist(channelId: String, follow: Boolean): Boolean {
        if (!signedIn.value || !channelId.startsWith("UC")) return false
        val account = accountScope.value
        dao.cancelPending(account, SyncKind.ARTIST, channelId)
        dao.insertOutbox(SyncOutboxRow(
            accountScope = account, kind = SyncKind.ARTIST, targetId = channelId,
            value = follow.toString(), createdAtMs = now()
        ))
        wake()
        return true
    }

    suspend fun cancelPendingHistory() {
        dao.cancelKind(accountScope.value, SyncKind.HISTORY)
    }

    suspend fun enqueueHistory(outcome: ListeningSessionOutcome): Boolean {
        if (!autoSyncEnabled() || !historyEnabled() || !signedIn.value) return false
        if (!SyncHistoryPolicy.eligible(outcome, syncEnabled = true)) return false
        val account = accountScope.value
        val entry = outcome.entryId
        if (dao.pendingFor(account, SyncKind.HISTORY, entry) != null) return false
        dao.insertOutbox(SyncOutboxRow(
            accountScope = account, kind = SyncKind.HISTORY, targetId = entry,
            value = outcome.track.id.removePrefix(YTM_PREFIX), createdAtMs = now()
        ))
        wake()
        return true
    }

    /** Links a local playlist for automatic private publication when sync is globally enabled. */
    suspend fun ensureLocalPlaylistLinked(localPlaylistId: Long): Boolean {
        if (!signedIn.value || !autoSyncEnabled()) return false
        val account = accountScope.value
        val localPlaylist = dao.playlist(localPlaylistId) ?: return false
        val existing = dao.link(localPlaylistId)
        if (existing == null) {
            dao.putLink(PlaylistSyncRow(
                localPlaylistId = localPlaylistId,
                remotePlaylistId = null,
                accountScope = account,
                ownership = PlaylistOwnership.LOCAL,
                baseName = localPlaylist.name,
                baseLocal = "[]",
                baseRemote = "[]",
                syncEnabled = true
            ))
        } else if (!existing.syncEnabled ||
            existing.ownership == PlaylistOwnership.SAVED ||
            existing.ownership == PlaylistOwnership.READ_ONLY
        ) {
            return false
        }
        return enqueuePlaylistSync(localPlaylistId)
    }

    suspend fun reconcileLocalPlaylists() {
        if (!signedIn.value || !autoSyncEnabled()) return
        for (playlist in dao.allPlaylists()) {
            val link = dao.link(playlist.id)
            if (link == null) {
                ensureLocalPlaylistLinked(playlist.id)
            } else if (link.syncEnabled &&
                (link.ownership == PlaylistOwnership.LOCAL || link.ownership == PlaylistOwnership.OWNED)
            ) {
                enqueuePlaylistSync(playlist.id)
            }
        }
    }

    suspend fun syncPlaylist(localPlaylistId: Long, force: String? = null): Boolean {
        if (!signedIn.value || !autoSyncEnabled()) return false
        val link = dao.link(localPlaylistId) ?: return false
        if (!link.syncEnabled) return false
        val account = accountScope.value
        dao.clearPlaylistSync(account, localPlaylistId)
        dao.insertOutbox(SyncOutboxRow(
            accountScope = account,
            kind = SyncKind.PLAYLIST_SYNC,
            targetId = localPlaylistId.toString(),
            localPlaylistId = localPlaylistId,
            remotePlaylistId = link.remotePlaylistId,
            value = force,
            createdAtMs = now()
        ))
        wake()
        return true
    }

    suspend fun localPlaylistChanged(localPlaylistId: Long) {
        if (!signedIn.value) return
        val link = dao.link(localPlaylistId)
        if (link == null) {
            if (autoSyncEnabled()) ensureLocalPlaylistLinked(localPlaylistId)
            return
        }
        if (!link.syncEnabled) return
        enqueuePlaylistSync(localPlaylistId)
    }

    private suspend fun enqueuePlaylistSync(localPlaylistId: Long): Boolean {
        val account = accountScope.value
        dao.cancelPlaylistSync(account, localPlaylistId)
        dao.insertOutbox(SyncOutboxRow(
            accountScope = account,
            kind = SyncKind.PLAYLIST_SYNC,
            targetId = localPlaylistId.toString(),
            localPlaylistId = localPlaylistId,
            createdAtMs = now()
        ))
        wake()
        return true
    }

    suspend fun renameLocalPlaylist(localPlaylistId: Long, name: String) {
        if (name.isBlank()) return
        dao.renamePlaylist(localPlaylistId, name.trim())
        localPlaylistChanged(localPlaylistId)
    }

    suspend fun deleteLocalPlaylist(localPlaylistId: Long, deleteRemote: Boolean) {
        val link = dao.link(localPlaylistId)
        val account = accountScope.value
        if (deleteRemote && autoSyncEnabled() &&
            link?.ownership == PlaylistOwnership.OWNED &&
            !link.remotePlaylistId.isNullOrBlank() && signedIn.value
        ) {
            dao.cancelPending(account, SyncKind.PLAYLIST_SYNC, localPlaylistId.toString())
            dao.insertOutbox(SyncOutboxRow(
                accountScope = account,
                kind = SyncKind.PLAYLIST_DELETE,
                targetId = localPlaylistId.toString(),
                localPlaylistId = localPlaylistId,
                remotePlaylistId = link.remotePlaylistId,
                createdAtMs = now()
            ))
        }
        dao.deleteLink(localPlaylistId)
        dao.clearEntryLinks(localPlaylistId)
        dao.deletePlaylist(localPlaylistId)
        wake()
    }

    suspend fun unlinkPlaylist(localPlaylistId: Long) {
        dao.cancelPending(accountScope.value, SyncKind.PLAYLIST_SYNC, localPlaylistId.toString())
        val link = dao.link(localPlaylistId)
        if (link != null) {
            val name = dao.playlist(localPlaylistId)?.name ?: link.baseName
            // Keep a disabled tombstone so a later global re-enable never republishes this playlist.
            dao.putLink(link.copy(
                remotePlaylistId = null,
                ownership = PlaylistOwnership.LOCAL,
                baseName = name,
                baseLocal = "[]",
                baseRemote = "[]",
                syncEnabled = false,
                lastError = null
            ))
        }
        dao.clearEntryLinks(localPlaylistId)
        wake()
    }

    suspend fun retryFailed() {
        val account = accountScope.value
        dao.retryAll(account, now())
        wake()
    }

    suspend fun resolveConflict(localPlaylistId: Long, choice: String) {
        val account = accountScope.value
        val link = dao.link(localPlaylistId) ?: return
        val clean = link.copy(lastError = null)
        when (choice) {
            "both" -> {
                keepBoth(localPlaylistId, link)
                return
            }
            "local" -> dao.putLink(clean)
            "remote" -> dao.putLink(clean)
            else -> return
        }
        syncPlaylist(localPlaylistId, force = choice)
    }

    private suspend fun keepBoth(localPlaylistId: Long, link: PlaylistSyncRow) {
        val remote = link.remotePlaylistId?.let { id -> currentRemote().read(id) } ?: return
        val oldName = dao.playlist(localPlaylistId)?.name ?: link.baseName.orEmpty()
        val importedName = "${remote.title?.takeIf(String::isNotBlank) ?: oldName} (YouTube)"
        val newLocalId = dao.insertPlaylist(LocalPlaylist(name = importedName))
        val newSnaps = ArrayList<SyncLocalSnapshot>()
        val newLinks = ArrayList<PlaylistEntrySyncRow>()
        remote.entries.forEachIndexed { index, entry ->
            val snapshot = ytmSongToTrack(entry.song).librarySnapshot()
            val entryId = dao.insertEntry(LocalPlaylistEntry(playlistId = newLocalId, snapshot = snapshot, position = index))
            newSnaps += SyncLocalSnapshot(entryId, entry.videoId, index)
            newLinks += PlaylistEntrySyncRow(entryId, newLocalId, entry.setVideoId, entry.videoId, index, SyncState.DONE)
        }
        dao.putEntryLinks(newLinks)
        dao.putLink(link.copy(
            localPlaylistId = newLocalId,
            baseName = remote.title,
            baseLocal = SyncSnapshots.encodeLocalPairs(newSnaps),
            baseRemote = SyncSnapshots.encodeRemote(remote.entries.map { PlaylistMerge.RemoteEntry(it.videoId, it.setVideoId) }),
            lastSyncedAtMs = now(),
            lastError = null
        ))
        // The original local playlist keeps the user's local edits and becomes a local-only copy.
        dao.deleteLink(localPlaylistId)
        dao.clearEntryLinks(localPlaylistId)
        val account = accountScope.value
        dao.clearPlaylistSync(account, localPlaylistId)
        wake()
    }

    private fun currentRemote(): SyncRemote = SyncRemote(syncClient, cookie() ?: throw SyncExpired())

    private suspend fun processNext(): Boolean = processMutex.withLock { processNextLocked() }

    private suspend fun processNextLocked(): Boolean {
        if (!signedIn.value || !autoSyncEnabled()) return false
        val account = accountScope.value
        val row = dao.nextDue(account, now()) ?: return false
        if (row.kind == SyncKind.HISTORY && !historyEnabled()) {
            dao.deleteOutbox(row.id)
            return true
        }
        val inflight = row.copy(state = SyncState.INFLIGHT, attempt = row.attempt + 1, nextAttemptAtMs = 0L, lastError = null)
        dao.updateOutbox(inflight)
        _running.value = true
        try {
            val remote = currentRemote()
            execute(inflight, remote)
            dao.deleteOutbox(inflight.id)
            recordSuccess(account)
            if (inflight.kind == SyncKind.PLAYLIST_SYNC || inflight.kind == SyncKind.PLAYLIST_DELETE) {
                onRemoteLibraryChanged()
            }
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordFailure(inflight, account, e)
            return true
        } finally {
            _running.value = false
        }
    }

    private suspend fun recordSuccess(account: String) {
        val meta = dao.meta(account) ?: SyncMetaRow(account)
        dao.putMeta(meta.copy(lastSuccessAtMs = now(), lastError = null))
        _lastSuccess.value = now()
        _lastError.value = null
    }

    private suspend fun recordFailure(row: SyncOutboxRow, account: String, failure: Exception) {
        val conflict = failure is SyncConflict || failure.message == "conflict"
        val permanent = failure is SyncPermanent || (failure is SyncHttpException && failure.statusCode in 400..499 &&
            failure.statusCode != 408 && failure.statusCode != 429)
        val expired = failure is SyncExpired || (failure is SyncHttpException && failure.statusCode == 401)
        val event = when {
            expired -> "SESSION_EXPIRED"
            conflict -> CONFLICT
            else -> failure.message ?: failure.javaClass.simpleName
        }
        val retry = !permanent && !conflict && !expired
        val attempt = row.attempt
        val failed = permanent || (retry && attempt >= MAX_ATTEMPTS)
        val state = when {
            conflict -> SyncState.CONFLICT
            expired -> SyncState.RETRY
            failed -> SyncState.FAILED
            else -> SyncState.RETRY
        }
        val retryAfter = (failure as? SyncHttpException)?.retryAfterMs
        val delay = when {
            expired -> 60_000L
            retry -> SyncBackoff.delayMs(attempt, retryAfter)
            else -> 0L
        }
        val updated = row.copy(
            state = state,
            nextAttemptAtMs = now() + delay,
            lastError = event
        )
        dao.updateOutbox(updated)
        if (conflict && row.localPlaylistId > 0) {
            dao.link(row.localPlaylistId)?.let { link -> dao.putLink(link.copy(lastError = CONFLICT)) }
        }
        val meta = dao.meta(account) ?: SyncMetaRow(account)
        dao.putMeta(meta.copy(lastError = if (conflict) CONFLICT else event))
        _lastError.value = event
    }

    private suspend fun execute(row: SyncOutboxRow, remote: SyncRemote) {
        when (row.kind) {
            SyncKind.LIKE -> remote.rate(row.targetId, row.value == "true")
            SyncKind.ALBUM -> remote.album(row.targetId, row.value == "true")
            SyncKind.ARTIST -> remote.artist(row.targetId, row.value == "true")
            SyncKind.HISTORY -> remote.history(row.value.orEmpty())
            SyncKind.PLAYLIST_DELETE -> {
                val remoteId = row.remotePlaylistId ?: throw SyncPermanent("Remote playlist missing")
                try {
                    remote.delete(remoteId)
                } catch (e: SyncHttpException) {
                    if (e.statusCode != 404 && e.statusCode != 410) throw e
                }
                dao.deleteLink(row.localPlaylistId)
            }
            SyncKind.PLAYLIST_SYNC -> syncPlaylistNow(row, remote)
            else -> throw SyncPermanent("Unknown sync kind")
        }
    }

    private suspend fun syncPlaylistNow(row: SyncOutboxRow, remote: SyncRemote) {
        val localId = row.localPlaylistId
        val link = dao.link(localId) ?: throw SyncPermanent("Playlist link missing")
        val localPlaylist = dao.playlist(localId) ?: return
        val localEntries = dao.readEntries(localId)
        val localSnaps = localEntries.map { entry ->
            val track = runCatching { libraryTrack(entry.snapshot) }.getOrNull()
                ?: throw SyncPermanent("Invalid local track")
            if (!track.id.startsWith(YTM_PREFIX)) throw SyncPermanent("Local files cannot be sent to YouTube Music")
            SyncLocalSnapshot(entry.id, track.id.removePrefix(YTM_PREFIX), entry.position)
        }
        if (!link.syncEnabled) return

        var remoteId = link.remotePlaylistId
        var updatedLink = link
        if (remoteId == null) {
            val found = if (row.attempt > 1) remote.findPlaylistIdsByTitle(localPlaylist.name) else emptyList()
            if (found.size > 1) throw SyncConflict()
            remoteId = found.singleOrNull() ?: remote.create(localPlaylist.name)
            updatedLink = updatedLink.copy(
                remotePlaylistId = remoteId,
                baseName = updatedLink.baseName ?: localPlaylist.name,
                ownership = if (updatedLink.ownership == PlaylistOwnership.LOCAL) PlaylistOwnership.OWNED else updatedLink.ownership
            )
            dao.putLink(updatedLink)
        }

        val current = remote.read(remoteId)
        val baseLocal = SyncSnapshots.decodeLocal(updatedLink.baseLocal)
        val baseRemote = SyncSnapshots.decodeRemote(updatedLink.baseRemote)
        val localChanged = localSnaps.map { it.entryId to it.videoId } != baseLocal.map { it.entryId to it.videoId } ||
            localPlaylist.name != updatedLink.baseName
        val remoteChanged = current.entries.map { it.videoId to it.setVideoId } != baseRemote.map { it.videoId to it.setVideoId } ||
            (current.title != null && current.title != updatedLink.baseName)
        val force = row.value

        if (force == null && localChanged && remoteChanged) throw SyncConflict()
        if (force != "local" && remoteChanged && !localChanged) {
            var pull = current
            var authoritative = false
            if (!SyncAntiWipeGuard.shouldAllowPlaylistReplacement(localEntries.size, pull.entries.size)) {
                // A transient empty answer must not erase even a one-track local playlist. Confirm the
                // same remote page after ~1.5 s; two identical answers are evidence of a real change.
                delay(1_500L)
                val confirmed = remote.read(remoteId)
                authoritative = confirmed.title == pull.title &&
                    confirmed.entries.map { it.videoId to it.setVideoId } ==
                    pull.entries.map { it.videoId to it.setVideoId }
                pull = confirmed
            }
            pullPlaylist(localId, localPlaylist, localEntries, pull, updatedLink, authoritative)
            return
        }
        if (!localChanged && !remoteChanged) {
            persistSynced(localId, localPlaylist.name, current, localSnaps, updatedLink, remoteId, dao.entryLinks(localId))
            return
        }
        pushPlaylist(localId, localPlaylist.name, localSnaps, updatedLink, remoteId, remote)
    }

    private suspend fun pushPlaylist(
        localId: Long,
        name: String,
        localSnaps: List<SyncLocalSnapshot>,
        link: PlaylistSyncRow,
        remoteId: String,
        remote: SyncRemote
    ) {
        var current = remote.read(remoteId)
        val links = dao.entryLinks(localId)
        val mapping = links.associate { it.entryId to it.remoteSetVideoId }.toMutableMap()
        val usedSetIds = HashSet<String>()
        // A mapping can outlive an edit made elsewhere. Never remove a different video based on a stale id.
        localSnaps.forEach { snap ->
            val sid = mapping[snap.entryId]
            val row = current.entries.firstOrNull { it.setVideoId == sid }
            if (row == null || row.videoId != snap.videoId) {
                mapping.remove(snap.entryId)
            } else {
                usedSetIds += row.setVideoId
            }
        }
        // A previous process may have died after a remote add but before persisting its mapping.
        // Adopt matching unclaimed occurrences in local order; duplicates stay independent.
        localSnaps.forEach { snap ->
            if (mapping[snap.entryId] == null) {
                val row = current.entries.firstOrNull { it.setVideoId !in usedSetIds && it.videoId == snap.videoId }
                if (row != null) {
                    mapping[snap.entryId] = row.setVideoId
                    usedSetIds += row.setVideoId
                }
            }
        }
        val removals = PlaylistMerge.removals(current.entries.map { PlaylistMerge.RemoteEntry(it.videoId, it.setVideoId) }, localSnaps, mapping.mapValues { it.value ?: "" })
        removals.forEach { entry -> remote.edit(remoteId, "remove", entry.videoId, entry.setVideoId) }
        if (removals.isNotEmpty()) current = remote.read(remoteId)

        val additions = PlaylistMerge.additions(current.entries.map { PlaylistMerge.RemoteEntry(it.videoId, it.setVideoId) }, localSnaps, mapping.mapValues { it.value ?: "" })
        val working = current.entries.map { PlaylistMerge.RemoteEntry(it.videoId, it.setVideoId) }.toMutableList()
        for (add in additions) {
            val known = working.mapTo(HashSet()) { it.setVideoId }
            var sid = remote.edit(remoteId, "add", video = add.videoId)
            if (sid.isBlank()) {
                val after = remote.read(remoteId)
                val fresh = after.entries.filter { it.setVideoId !in known && it.videoId == add.videoId }
                if (fresh.size != 1) throw SyncTemporary("Playlist add not confirmed")
                sid = fresh.single().setVideoId
            }
            mapping[add.entryId] = sid
            working.add(PlaylistMerge.RemoteEntry(add.videoId, sid))
        }
        current = remote.read(remoteId)
        val desired = localSnaps.mapNotNull { mapping[it.entryId] }
        PlaylistMerge.moves(current.entries.map { PlaylistMerge.RemoteEntry(it.videoId, it.setVideoId) }, desired).forEach { move ->
            remote.edit(remoteId, "move", setId = move.setVideoId, before = move.beforeSetVideoId.orEmpty())
        }
        if (current.title != name && (current.title != null || link.baseName != name)) {
            remote.edit(remoteId, "rename", video = name)
        }
        val after = remote.read(remoteId)
        val expectedVideos = localSnaps.map { it.videoId }
        if (after.entries.map { it.videoId } != expectedVideos) throw SyncTemporary("Playlist not confirmed")
        val finalLinks = localSnaps.mapIndexedNotNull { index, snap ->
            mapping[snap.entryId]?.let { sid ->
                PlaylistEntrySyncRow(snap.entryId, localId, sid, snap.videoId, index, SyncState.DONE)
            }
        }
        if (finalLinks.size != localSnaps.size) throw SyncTemporary("Playlist mapping incomplete")
        persistSynced(localId, name, after, localSnaps, link, remoteId, finalLinks)
    }

    private suspend fun pullPlaylist(
        localId: Long,
        localPlaylist: LocalPlaylist,
        localEntries: List<LocalPlaylistEntry>,
        remote: ManagedPlaylist,
        link: PlaylistSyncRow,
        authoritative: Boolean = false
    ) {
        if (!SyncAntiWipeGuard.shouldAllowPlaylistReplacement(localEntries.size, remote.entries.size, authoritative = authoritative)) {
            dao.putLink(link.copy(lastError = CONFLICT))
            throw SyncConflict()
        }
        val oldLinks = dao.entryLinks(localId)
            .filter { it.remoteSetVideoId != null }
            .associateBy { it.remoteSetVideoId!! }
        val oldEntries = localEntries.associateBy { it.id }
        val used = HashSet<Long>()
        val newSnaps = ArrayList<SyncLocalSnapshot>(remote.entries.size)
        val newLinks = ArrayList<PlaylistEntrySyncRow>(remote.entries.size)
        remote.entries.forEachIndexed { index, entry ->
            val snapshot = ytmSongToTrack(entry.song).librarySnapshot()
            val mapped = oldLinks[entry.setVideoId]?.takeIf { it.entryId in oldEntries }
            val entryId = if (mapped != null) {
                used += mapped.entryId
                dao.updateEntry(mapped.entryId, localId, snapshot, index)
                mapped.entryId
            } else {
                dao.insertEntry(LocalPlaylistEntry(playlistId = localId, snapshot = snapshot, position = index))
            }
            newSnaps += SyncLocalSnapshot(entryId, entry.videoId, index)
            newLinks += PlaylistEntrySyncRow(entryId, localId, entry.setVideoId, entry.videoId, index, SyncState.DONE)
        }
        localEntries.filter { it.id !in used }.forEach { old ->
            dao.deleteEntry(old.id, localId)
            dao.deleteEntryLink(old.id)
        }
        remote.title?.takeIf(String::isNotBlank)?.let { title ->
            if (title != localPlaylist.name) dao.renamePlaylist(localId, title)
        }
        persistSynced(localId, remote.title ?: localPlaylist.name, remote, newSnaps, link, link.remotePlaylistId!!, newLinks)
    }

    private suspend fun persistSynced(
        localId: Long,
        name: String,
        remote: ManagedPlaylist,
        localSnaps: List<SyncLocalSnapshot>,
        link: PlaylistSyncRow,
        remoteId: String,
        entryLinks: List<PlaylistEntrySyncRow>
    ) {
        val currentEntries = dao.readEntries(localId)
        val snaps = localSnaps.mapIndexedNotNull { index, snap ->
            currentEntries.firstOrNull { it.id == snap.entryId }?.let { entry ->
                SyncLocalSnapshot(entry.id, snap.videoId, index)
            }
        }
        dao.clearEntryLinks(localId)
        dao.putEntryLinks(entryLinks)
        dao.putLink(link.copy(
            remotePlaylistId = remoteId,
            baseName = name,
            baseLocal = SyncSnapshots.encodeLocalPairs(snaps),
            baseRemote = SyncSnapshots.encodeRemote(remote.entries.map { PlaylistMerge.RemoteEntry(it.videoId, it.setVideoId) }),
            lastSyncedAtMs = now(),
            lastError = null
        ))
    }

    private fun ytmSongToTrack(song: YtmSong): Track {
        val record = Record(
            song.albumId ?: "ytm-album:${song.videoId}",
            song.album.orEmpty(),
            song.artists.joinToString(", "),
            "",
            ArtKey.Night,
            song.thumbnail
        )
        return Track(YTM_PREFIX + song.videoId, song.title, record, song.seconds, song.artists, song.thumbnail?.let { ArtKey.Night })
    }

    companion object {
        private val processMutex = Mutex()
        private const val CONFLICT = "CONFLICT"
        private const val MAX_ATTEMPTS = 10
    }
}
