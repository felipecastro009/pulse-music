package com.resonance.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun PodcastExcerptSearchSheet(track: Track, model: MusicModel, colors: Tones, onDismiss: () -> Unit) {
    val focusManager = LocalFocusManager.current
    var cues by remember(track.id) { mutableStateOf<List<TranscriptCue>?>(null) }
    var query by remember(track.id) { mutableStateOf("") }
    var failed by remember(track.id, query) { mutableStateOf(false) }
    var results by remember(cues, query) { mutableStateOf<List<TranscriptCue>?>(null) }

    LaunchedEffect(track.id) {
        cues = withTimeoutOrNull(15_000L) {
            model.youtube?.episodeContext(track.id, withTimedCues = true)?.transcriptCues
        }.orEmpty()
    }
    LaunchedEffect(cues, query) {
        results = withContext(Dispatchers.Default) { searchPodcastExcerpts(cues.orEmpty(), query) }
    }

    Dialog(
        onDismissRequest = {
            focusManager.clearFocus()
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.surface,
            contentColor = colors.ink
        ) {
            Column(
                Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Glyph(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), colors.ink) {
                        focusManager.clearFocus()
                        onDismiss()
                    }
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(stringResource(R.string.podcast_excerpt_search), style = MaterialTheme.typography.titleLarge)
                        Text(track.title, style = MaterialTheme.typography.bodySmall, color = colors.strokeInk, maxLines = 1)
                    }
                }
                if (cues?.isNotEmpty() == true) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            { Glyph(Icons.Default.Close, stringResource(R.string.clear_search), colors.ink) { query = "" } }
                        } else null,
                        label = { Text(stringResource(R.string.podcast_excerpt_query)) },
                        singleLine = true,
                        shape = RoundedCornerShape(RadiusTokens.pill),
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = colors.ink,
                            unfocusedTextColor = colors.ink,
                            focusedContainerColor = colors.container,
                            unfocusedContainerColor = colors.container,
                            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent
                        )
                    )
                }
                when {
                    cues == null -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.accent)
                    cues?.isEmpty() == true -> Text(stringResource(R.string.podcast_excerpt_no_transcript))
                    query.isNotBlank() && results?.isEmpty() == true -> Text(stringResource(R.string.podcast_excerpt_no_matches))
                }
                if (failed) Text(stringResource(R.string.podcast_excerpt_unavailable), style = MaterialTheme.typography.bodySmall)

                val playLabel = stringResource(R.string.play)
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(results.orEmpty(), key = { it.startMs }) { result ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                                .background(colors.container, RoundedCornerShape(16.dp))
                                .clickable(role = Role.Button, onClickLabel = playLabel) {
                                    if (model.playPodcastExcerpt(track.id, result.startMs)) {
                                        focusManager.clearFocus()
                                        onDismiss()
                                    } else failed = true
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(formatTime((result.startMs / 1_000).toInt()),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = colors.strokeInk)
                            Text(result.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Box(Modifier.size(32.dp).background(colors.accent, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = colors.onAccent)
                            }
                        }
                    }
                }
            }
        }
    }
}
