package com.wave.music

import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
private fun syncPhaseLabel(status: SyncStatus?): String {
    val phase = status?.phase ?: SyncPhase.WAITING_CONNECTION
    return when (phase) {
        SyncPhase.SYNCED -> stringResource(R.string.sync_status_synced)
        SyncPhase.SYNCING -> stringResource(R.string.sync_status_syncing)
        SyncPhase.WAITING_CONNECTION -> stringResource(R.string.sync_status_waiting)
        SyncPhase.PENDING -> stringResource(R.string.sync_status_pending)
        SyncPhase.SESSION_EXPIRED -> stringResource(R.string.sync_status_expired)
        SyncPhase.PARTIAL_FAILURE -> stringResource(R.string.sync_status_partial)
        SyncPhase.CONFLICT -> stringResource(R.string.sync_status_conflict)
    }
}

@Composable
internal fun SyncSettingsCard(model: MusicModel, index: String) {
    val status by model.syncStatus.collectAsStateWithLifecycle()
    val historyEnabled by model.syncHistoryEnabled.collectAsStateWithLifecycle()
    val conflicts by model.syncConflicts.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportedText = stringResource(R.string.sync_backup_exported)
    val errorText = stringResource(R.string.ai_error_generic)
    val restoredText = stringResource(R.string.sync_backup_restored)
    val invalidText = stringResource(R.string.sync_backup_invalid)
    var preview by remember { mutableStateOf<BackupData?>(null) }
    var backupError by remember { mutableStateOf(false) }
    var conflict by remember { mutableStateOf<PlaylistSyncRow?>(null) }
    val lastSuccess = status?.lastSuccessAtMs ?: 0L
    val pending = status?.pending ?: 0

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = model.exportBackup(uri)
            Toast.makeText(
                context,
                if (ok) exportedText else errorText,
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = model.previewBackup(uri)
            val data = result.getOrNull()
            if (data == null) backupError = true else preview = data
        }
    }
    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = Neutral.onAccent,
        checkedTrackColor = Neutral.accent,
        uncheckedThumbColor = Neutral.ink.copy(alpha = .58f),
        uncheckedTrackColor = Neutral.surface,
        uncheckedBorderColor = Neutral.ink.copy(alpha = .18f)
    )

    SettingsSection(stringResource(R.string.settings_sync), index = index) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SettingsIconBadge(Icons.Default.Sync)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        syncPhaseLabel(status),
                        color = Neutral.ink,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    if (pending > 0) {
                        Text(
                            "${stringResource(R.string.sync_pending_changes)} · $pending",
                            color = NeutralMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (lastSuccess > 0L) {
                        val relative = remember(lastSuccess) {
                            DateUtils.getRelativeTimeSpanString(lastSuccess, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
                        }
                        Text(
                            "${stringResource(R.string.sync_last_success)} · $relative",
                            color = NeutralMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            SettingsDivider()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.sync_history_title),
                        color = Neutral.ink,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(R.string.sync_history_desc),
                        color = NeutralMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = historyEnabled,
                    onCheckedChange = { model.setSyncHistoryEnabled(it) },
                    colors = switchColors
                )
            }
            SettingsDivider()
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledTonalButton(
                    onClick = { model.syncNow() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                        containerColor = Neutral.surface, contentColor = Neutral.ink
                    )
                ) {
                    Text(stringResource(R.string.sync_now))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = { exportLauncher.launch("wave-backup.json") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.sync_backup_export), maxLines = 2)
                    }
                    TextButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.sync_backup_import), maxLines = 2)
                    }
                }
                Text(
                    stringResource(R.string.sync_backup_desc),
                    color = NeutralMuted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
            if (conflicts.isNotEmpty()) {
                SettingsDivider()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "${stringResource(R.string.sync_status_conflict)} · ${conflicts.size}",
                        color = Neutral.ink,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { conflict = conflicts.first() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.sync_conflict_resolve)) }
                }
            }
        }
    }

    preview?.let { data ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text(stringResource(R.string.sync_backup_preview)) },
            text = {
                Text(
                    "${data.favorites.size} ${stringResource(R.string.favorites)} · " +
                        "${data.playlists.size} ${stringResource(R.string.playlists)}"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val restore = data
                    preview = null
                    scope.launch {
                        val ok = model.restoreBackup(restore)
                        Toast.makeText(
                            context,
                            if (ok) restoredText else invalidText,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }) { Text(stringResource(R.string.sync_backup_restore)) }
            },
            dismissButton = {
                TextButton(onClick = { preview = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
    if (backupError) {
        AlertDialog(
            onDismissRequest = { backupError = false },
            title = { Text(stringResource(R.string.sync_backup_title)) },
            text = { Text(stringResource(R.string.sync_backup_invalid)) },
            confirmButton = {
                TextButton(onClick = { backupError = false }) { Text(stringResource(R.string.back)) }
            }
        )
    }
    conflict?.let { row ->
        SyncConflictDialog(row.localPlaylistId, model) { conflict = null }
    }
}

@Composable
private fun SyncConflictDialog(playlistId: Long, model: MusicModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sync_status_conflict)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.sync_conflict_desc))
                TextButton(
                    onClick = { model.resolvePlaylistConflict(playlistId, "local"); onDismiss() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.sync_conflict_local)) }
                TextButton(
                    onClick = { model.resolvePlaylistConflict(playlistId, "remote"); onDismiss() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.sync_conflict_remote)) }
                TextButton(
                    onClick = { model.resolvePlaylistConflict(playlistId, "both"); onDismiss() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.sync_conflict_both)) }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
internal fun LocalPlaylistSyncBar(
    model: MusicModel,
    playlistId: Long,
    title: String,
    back: () -> Unit
) {
    val link by remember(playlistId) { model.playlistLink(playlistId) }.collectAsStateWithLifecycle(initialValue = null)
    val signedIn = model.ytmSession?.signedIn?.collectAsStateWithLifecycle()?.value == true
    val spotify by remember(playlistId) { model.spotifySync(playlistId) }.collectAsStateWithLifecycle(initialValue = null)
    var menu by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showUnlink by remember { mutableStateOf(false) }
    var conflict by remember { mutableStateOf(false) }
    var renameValue by remember(title) { mutableStateOf(title) }
    val current = link
    val ownership = current?.ownership
    val ownershipLabel = when (ownership) {
        PlaylistOwnership.OWNED -> stringResource(R.string.sync_playlist_owned)
        PlaylistOwnership.SAVED -> stringResource(R.string.sync_playlist_saved)
        PlaylistOwnership.READ_ONLY -> stringResource(R.string.sync_playlist_read_only)
        else -> stringResource(R.string.sync_playlist_local)
    }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (current == null) ownershipLabel else stringResource(R.string.sync_playlist_linked),
                color = NeutralMuted,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f)
            )
            if (current != null) {
                if (current.lastError == "CONFLICT") {
                    TextButton(
                        onClick = { conflict = true },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.sync_conflict_resolve)) }
                } else {
                    TextButton(
                        onClick = { model.syncPlaylistNow(playlistId) },
                        enabled = signedIn,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.sync_playlist_now)) }
                }
            } else {
                FilledTonalButton(
                    onClick = { model.publishPlaylist(playlistId) },
                    enabled = signedIn,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                        containerColor = Neutral.surface, contentColor = Neutral.ink
                    )
                ) { Text(stringResource(R.string.sync_publish_playlist)) }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, stringResource(R.string.more_options), tint = Neutral.ink)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.sync_playlist_rename)) },
                        onClick = { showRename = true; menu = false }
                    )
                    if (current != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.sync_playlist_unlink)) },
                            onClick = { showUnlink = true; menu = false }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.sync_playlist_delete)) },
                        onClick = { showDelete = true; menu = false }
                    )
                }
            }
        }
        if (current?.lastError == "CONFLICT") {
            Text(
                stringResource(R.string.sync_conflict_desc),
                color = NeutralMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
        spotify?.let { row ->
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(R.string.spotify_sync_keep),
                    color = Neutral.ink,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = row.syncEnabled,
                    onCheckedChange = { model.setSpotifySyncEnabled(playlistId, it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Neutral.onAccent,
                        checkedTrackColor = Neutral.accent,
                        uncheckedThumbColor = Neutral.ink.copy(alpha = .58f),
                        uncheckedTrackColor = Neutral.surface,
                        uncheckedBorderColor = Neutral.ink.copy(alpha = .18f)
                    )
                )
            }
            TextButton(
                onClick = { model.updateSpotifyPlaylist(playlistId) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(stringResource(R.string.spotify_sync_now)) }
        }
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text(stringResource(R.string.sync_playlist_rename)) },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.new_playlist_name)) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Neutral.surface,
                        unfocusedContainerColor = Neutral.surface,
                        focusedBorderColor = Neutral.accent,
                        unfocusedBorderColor = Neutral.ink.copy(alpha = .12f),
                        focusedTextColor = Neutral.ink,
                        unfocusedTextColor = Neutral.ink
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = renameValue.trim()
                        if (name.isNotBlank()) model.renameLocalPlaylist(playlistId, name)
                        showRename = false
                    }
                ) { Text(stringResource(R.string.done)) }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (showUnlink) {
        AlertDialog(
            onDismissRequest = { showUnlink = false },
            title = { Text(stringResource(R.string.sync_playlist_unlink)) },
            text = { Text(stringResource(R.string.sync_playlist_unlink_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    showUnlink = false
                    model.unlinkLocalPlaylist(playlistId)
                }) { Text(stringResource(R.string.sync_playlist_unlink)) }
            },
            dismissButton = { TextButton(onClick = { showUnlink = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(stringResource(R.string.sync_playlist_delete)) },
            text = { Text(stringResource(R.string.sync_playlist_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    model.deleteLocalPlaylist(playlistId, deleteRemote = ownership == PlaylistOwnership.OWNED)
                    back()
                }) { Text(stringResource(R.string.sync_playlist_delete)) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (conflict) {
        SyncConflictDialog(playlistId, model) { conflict = false }
    }
}

@Composable
internal fun SyncPreviewHost(model: MusicModel) {
    val signedIn = model.ytmSession?.signedIn?.collectAsStateWithLifecycle()?.value == true
    val seen by model.syncPreviewSeen.collectAsStateWithLifecycle()
    val loading by model.accountLibraryLoading.collectAsStateWithLifecycle()
    val localFavorites by model.localFavoriteIds.collectAsStateWithLifecycle()
    val remoteLiked by model.accountLikedSongs.collectAsStateWithLifecycle()
    val accountPlaylists by model.accountPlaylists.collectAsStateWithLifecycle()
    val accountAlbums by model.accountAlbums.collectAsStateWithLifecycle()
    val localPlaylists by model.playlists.collectAsStateWithLifecycle()
    val links by model.syncLinks.collectAsStateWithLifecycle()
    val hasRemote = remoteLiked.isNotEmpty() || accountPlaylists.isNotEmpty() || accountAlbums.isNotEmpty()
    if (!signedIn || seen || loading || !hasRemote) return

    val localLiked = localFavorites.count { it.startsWith("track:") }
    val localAlbums = localFavorites.count { it.startsWith("album:") }
    val newLiked = remoteLiked.count { libraryKey(LibraryKind.Track, it.id) !in localFavorites }
    val newAlbums = accountAlbums.count { libraryKey(LibraryKind.Album, it.id) !in localFavorites }
    val linkedIds = links.mapNotNull { it.remotePlaylistId }.toSet()
    val newPlaylists = accountPlaylists.count { it.id !in linkedIds }
    if (newLiked + newAlbums + newPlaylists == 0) return

    AlertDialog(
        onDismissRequest = { model.markSyncPreviewSeen() },
        title = { Text(stringResource(R.string.sync_preview_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Text("", Modifier.weight(1.4f))
                    Text(stringResource(R.string.sync_preview_local), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(R.string.sync_preview_remote), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                }
                SyncPreviewRow(stringResource(R.string.liked), localLiked, remoteLiked.size)
                SyncPreviewRow(stringResource(R.string.albums), localAlbums, accountAlbums.size)
                SyncPreviewRow(stringResource(R.string.playlists), localPlaylists.size, accountPlaylists.size)
                Text(
                    stringResource(R.string.sync_preview_new),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    "${newLiked} ${stringResource(R.string.liked)} · ${newAlbums} ${stringResource(R.string.albums)} · " +
                        "${newPlaylists} ${stringResource(R.string.playlists)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    stringResource(R.string.sync_preview_local_preserved),
                    style = MaterialTheme.typography.bodySmall,
                    color = NeutralMuted
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                model.markSyncPreviewSeen()
                model.syncNow()
                model.ensureLikedSongsComplete()
            }) { Text(stringResource(R.string.sync_preview_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = { model.markSyncPreviewSeen() }) {
                Text(stringResource(R.string.sync_preview_later))
            }
        }
    )
}

@Composable
private fun SyncPreviewRow(label: String, local: Int, remote: Int) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1.4f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(local.toString(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text(remote.toString(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
    }
}
