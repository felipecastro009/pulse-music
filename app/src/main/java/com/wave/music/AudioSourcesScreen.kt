package com.wave.music

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun AudioSourcesScreen(model: MusicModel, back: () -> Unit, openLocalFiles: () -> Unit, openMuzoData: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val settings by model.audioSourceSettings.settings.collectAsStateWithLifecycle()
    val offlineOnly by model.offlineOnlyMode.collectAsStateWithLifecycle()
    val downloaded by model.downloaded.collectAsStateWithLifecycle()
    val localScanning by model.localScanning.collectAsStateWithLifecycle()
    val localCount by model.localAudioIndexCount.collectAsStateWithLifecycle()
    val signedIn = model.ytmSession?.signedIn?.collectAsStateWithLifecycle()?.value == true
    val muzoState by model.muzoData.state.collectAsStateWithLifecycle()
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val hasLocalPermission = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    val visibleIds = remember(model.audioSourceRegistry) {
        model.audioSourceRegistry.orderedVisible().map { it.id }
    }
    val stored = settings.order.filter { it in visibleIds } + visibleIds.filter { it !in settings.order }
    var pendingOrder by remember(stored) { mutableStateOf<List<AudioSourceId>?>(null) }
    var draggingId by remember { mutableStateOf<AudioSourceId?>(null) }
    val shown = pendingOrder ?: stored
    val latestStored by rememberUpdatedState(stored)
    val lastIndex by rememberUpdatedState(shown.lastIndex)

    fun reorder(from: Int, to: Int, persist: Boolean) {
        val moved = (pendingOrder ?: latestStored).moved(from, to)
        pendingOrder = moved
        if (persist) model.setAudioSourceOrder(moved)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }

    @Composable
    fun providerStatus(id: AudioSourceId): String = when (id) {
        AudioSourceId.Downloads -> if (model.realPlayback) {
            stringResource(R.string.audio_sources_status_available)
        } else {
            stringResource(R.string.audio_sources_status_unavailable)
        }
        AudioSourceId.LocalFiles -> when {
            !hasLocalPermission -> stringResource(R.string.audio_sources_status_permission)
            localCount > 0 -> stringResource(R.string.audio_sources_status_available) + " · " +
                stringResource(R.string.audio_sources_indexed_count, localCount)
            else -> stringResource(R.string.audio_sources_status_available)
        }
        AudioSourceId.YouTubeMusic -> when {
            !model.realPlayback -> stringResource(R.string.audio_sources_status_unavailable)
            signedIn -> stringResource(R.string.audio_sources_status_connected)
            else -> stringResource(R.string.audio_sources_status_available)
        }
        AudioSourceId.MuzoData -> when {
            !muzoState.configured -> stringResource(R.string.audio_sources_status_configure)
            muzoState.connected -> stringResource(R.string.muzo_connected)
            else -> stringResource(R.string.audio_sources_status_unavailable)
        }
        else -> stringResource(R.string.audio_sources_status_unavailable)
    }

    @Composable
    fun titleFor(id: AudioSourceId): String = when (id) {
        AudioSourceId.Downloads -> stringResource(R.string.audio_sources_downloads)
        AudioSourceId.LocalFiles -> stringResource(R.string.local_files_title)
        AudioSourceId.YouTubeMusic -> stringResource(R.string.audio_sources_youtube)
        AudioSourceId.MuzoData -> stringResource(R.string.muzo_title)
        else -> id.key
    }

    @Composable
    fun descriptionFor(id: AudioSourceId): String = when (id) {
        AudioSourceId.Downloads -> stringResource(R.string.audio_sources_downloads_desc)
        AudioSourceId.LocalFiles -> stringResource(R.string.audio_sources_local_desc)
        AudioSourceId.YouTubeMusic -> stringResource(R.string.audio_sources_youtube_desc)
        AudioSourceId.MuzoData -> stringResource(R.string.audio_sources_muzo_desc)
        else -> ""
    }

    @Composable
    fun iconFor(id: AudioSourceId) = when (id) {
        AudioSourceId.Downloads -> Icons.Default.Folder
        AudioSourceId.LocalFiles -> Icons.Default.MusicNote
        AudioSourceId.YouTubeMusic -> Icons.Default.Cloud
        AudioSourceId.MuzoData -> Icons.Default.HighQuality
        else -> Icons.Default.MusicNote
    }

    val anyUsable = settings.enabled.any { id ->
        when (id) {
            AudioSourceId.Downloads -> model.realPlayback
            AudioSourceId.LocalFiles -> hasLocalPermission
            AudioSourceId.YouTubeMusic -> model.realPlayback
            AudioSourceId.MuzoData -> muzoState.connected
            else -> false
        }
    }

    Column(
        Modifier.fillMaxSize()
            .background(Neutral.surface)
            .statusBarsPadding()
    ) {
        ContentTopBar(stringResource(R.string.audio_sources_title), Neutral, back)
        LazyColumn(
            Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item("intro") {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        stringResource(R.string.audio_sources_subtitle),
                        color = Neutral.ink,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    if (offlineOnly) {
                        Text(
                            stringResource(R.string.audio_sources_offline_note),
                            color = NeutralMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            item("quality") {
                SettingsSection(stringResource(R.string.audio_sources_quality), index = "01") {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Row(
                            Modifier.fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                PlaybackQualityPreference.Automatic to R.string.audio_sources_quality_auto,
                                PlaybackQualityPreference.High to R.string.audio_sources_quality_high,
                                PlaybackQualityPreference.Lossless to R.string.audio_sources_quality_lossless
                            ).forEach { (quality, labelRes) ->
                                WaveChip(
                                    label = stringResource(labelRes),
                                    selected = settings.quality == quality,
                                    onClick = { model.setPlaybackQualityPreference(quality) }
                                )
                            }
                        }
                        Text(
                            stringResource(R.string.audio_sources_quality_note),
                            color = NeutralMuted,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            item("order") {
                SettingsSection(stringResource(R.string.audio_sources_order), index = "02") {
                    Column {
                        shown.forEachIndexed { index, id ->
                            androidx.compose.runtime.key(id) {
                            val currentIndex by rememberUpdatedState(index)
                            var distance by remember { mutableFloatStateOf(0f) }
                            var rowHeight by remember { mutableIntStateOf(0) }
                            val reorderLabel = stringResource(R.string.reorder_item, titleFor(id))
                            val moveUpLabel = stringResource(R.string.move_up)
                            val moveDownLabel = stringResource(R.string.move_down)
                            val settle by animateFloatAsState(distance, MotionSystem.spatialSpec(), label = "ordem das fontes")
                            val enabled = id in settings.enabled
                            val canDisable = enabled && settings.enabled.size > 1
                            val canEnable = id != AudioSourceId.MuzoData || muzoState.connected
                            val status = providerStatus(id)
                            Row(
                                Modifier.fillMaxWidth()
                                    .zIndex(if (draggingId == id) 1f else 0f)
                                    .offset { IntOffset(0, if (draggingId == id) settle.roundToInt() else 0) }
                                    .onSizeChanged { rowHeight = it.height }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    Modifier.size(width = 40.dp, height = 48.dp)
                                        .clip(CircleShape)
                                        .background(if (draggingId == id) Neutral.surface else Color.Transparent)
                                        .pointerInput(id) {
                                            var dragIndex = 0
                                            detectVerticalDragGestures(
                                                onDragStart = { dragIndex = currentIndex; distance = 0f; draggingId = id },
                                                onDragCancel = {
                                                    distance = 0f
                                                    draggingId = null
                                                    pendingOrder?.let { model.setAudioSourceOrder(it) }
                                                },
                                                onDragEnd = {
                                                    distance = 0f
                                                    draggingId = null
                                                    pendingOrder?.let { model.setAudioSourceOrder(it) }
                                                }
                                            ) { change, amount ->
                                                change.consume()
                                                val step = dragReorderStep(distance + amount, rowHeight, dragIndex, 0, lastIndex)
                                                if (step.index != dragIndex) {
                                                    reorder(dragIndex, step.index, persist = true)
                                                    dragIndex = step.index
                                                }
                                                distance = step.distance
                                            }
                                        }
                                        .semantics {
                                            contentDescription = reorderLabel
                                            customActions = listOfNotNull(
                                                if (index > 0) CustomAccessibilityAction(moveUpLabel) {
                                                    reorder(index, index - 1, persist = true)
                                                    true
                                                } else null,
                                                if (index < shown.lastIndex) CustomAccessibilityAction(moveDownLabel) {
                                                    reorder(index, index + 1, persist = true)
                                                    true
                                                } else null
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.DragIndicator,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = Neutral.ink.copy(alpha = .55f)
                                    )
                                }
                                Column(
                                    Modifier.weight(1f).padding(horizontal = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        titleFor(id),
                                        color = Neutral.ink,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        descriptionFor(id),
                                        color = Neutral.ink.copy(alpha = .68f),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        status,
                                        color = Neutral.accent,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { model.setAudioSourceEnabled(id, it) },
                                    enabled = if (enabled) canDisable else canEnable,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Neutral.surface,
                                        checkedTrackColor = Neutral.accent,
                                        uncheckedThumbColor = NeutralMuted,
                                        uncheckedTrackColor = Neutral.container
                                    )
                                )
                            }
                            if (id == AudioSourceId.LocalFiles) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    TextButton(
                                        onClick = {
                                            if (hasLocalPermission) model.scanLocalAudio() else openLocalFiles()
                                        },
                                        enabled = !localScanning
                                    ) {
                                        Text(
                                            stringResource(
                                                if (hasLocalPermission) R.string.audio_sources_update_index
                                                else R.string.audio_sources_manage_local
                                            )
                                        )
                                    }
                                    if (localScanning) {
                                        Text(
                                            stringResource(R.string.local_files_scanning),
                                            color = NeutralMuted,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                            if (id == AudioSourceId.MuzoData) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = openMuzoData) {
                                        Text(stringResource(R.string.audio_sources_manage_muzo))
                                    }
                                }
                            }
                            if (index < shown.lastIndex) SettingsDivider()
                            }
                        }
                        if (!anyUsable || settings.enabled.isEmpty()) {
                            Text(
                                stringResource(R.string.audio_sources_no_sources),
                                color = NeutralMuted,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
            item("preferences") {
                SettingsSection(stringResource(R.string.audio_sources_preferences), index = "03") {
                    Column {
                        AudioPreferenceRow(
                            title = stringResource(R.string.audio_sources_lossless_wifi),
                            checked = settings.losslessOnlyOnWifi,
                            onCheckedChange = model::setLosslessOnlyOnWifi
                        )
                        SettingsDivider()
                        AudioPreferenceRow(
                            title = stringResource(R.string.audio_sources_allow_fallback),
                            checked = settings.allowFallback,
                            onCheckedChange = model::setAllowAudioFallback
                        )
                        SettingsDivider()
                        AudioPreferenceRow(
                            title = stringResource(R.string.audio_sources_fast_start),
                            checked = settings.prioritizeFastStart,
                            onCheckedChange = model::setPrioritizeFastStart
                        )
                        SettingsDivider()
                        AudioPreferenceRow(
                            title = stringResource(R.string.audio_sources_show_quality),
                            checked = settings.showQualityInfo,
                            onCheckedChange = model::setShowAudioQuality
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioPreferenceRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = Neutral.ink,
            style = MaterialTheme.typography.bodyMedium
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Neutral.surface,
                checkedTrackColor = Neutral.accent,
                uncheckedThumbColor = NeutralMuted,
                uncheckedTrackColor = Neutral.container
            )
        )
    }
}

@Composable
internal fun AudioInfoDialog(info: AudioStreamInfo, onDismiss: () -> Unit) {
    val currentLocale = LocalConfiguration.current.locales[0]
    val tierRes = when (AudioQualityVerifier.classify(info)) {
        AudioQualityClass.HiRes -> R.string.audio_quality_tier_hires
        AudioQualityClass.Lossless -> R.string.audio_quality_tier_lossless
        AudioQualityClass.High -> R.string.audio_quality_tier_high
        AudioQualityClass.Standard -> R.string.audio_quality_tier_standard
        AudioQualityClass.Unknown -> R.string.audio_quality_tier_unknown
    }
    val providerRes = when (info.provider) {
        AudioSourceId.Downloads.key -> R.string.audio_sources_downloads
        AudioSourceId.LocalFiles.key -> R.string.local_files_title
        AudioSourceId.YouTubeMusic.key -> R.string.audio_sources_youtube
        AudioSourceId.MuzoData.key -> R.string.muzo_title
        else -> null
    }
    val matchRes = when (info.matchKind) {
        LocalMatchKind.RecordingIdentity.name -> R.string.audio_info_match_identity
        LocalMatchKind.Metadata.name -> R.string.audio_info_match_metadata
        "CATALOG" -> R.string.audio_info_match_catalog
        else -> null
    }
    val fields = mutableListOf<Pair<String, String>>()
    providerRes?.let { fields += stringResource(R.string.audio_info_source) to stringResource(it) }
    val format = info.format?.takeIf(String::isNotBlank)
    if (format != null) fields += stringResource(R.string.audio_info_format) to format
    if (info.codec.isNotBlank()) fields += stringResource(R.string.audio_info_codec) to info.codec
    if (info.bitDepth > 0) fields += stringResource(R.string.audio_info_bit_depth) to "${info.bitDepth}-bit"
    if (info.sampleRateHz > 0) fields += stringResource(R.string.audio_info_sample_rate) to
        String.format(Locale.US, "%.1f kHz", info.sampleRateHz / 1000f).replace(".0", "")
    if (info.bitrateKbps > 0) fields += stringResource(R.string.audio_info_bitrate) to "${info.bitrateKbps} kbps"
    matchRes?.let { fields += stringResource(R.string.audio_info_match) to stringResource(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Neutral.container,
        titleContentColor = Neutral.ink,
        textContentColor = Neutral.ink,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(tierRes).uppercase(currentLocale),
                    color = Neutral.accent,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                )
                Text(
                    stringResource(R.string.settings_audio_quality),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                fields.forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            label,
                            modifier = Modifier.weight(0.42f),
                            color = NeutralMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            value,
                            modifier = Modifier.weight(0.58f),
                            color = Neutral.ink,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) }
        }
    )
}
