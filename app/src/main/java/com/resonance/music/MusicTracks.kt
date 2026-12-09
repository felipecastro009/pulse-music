package com.resonance.music

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val TrackShape = RoundedCornerShape(16.dp)

@Composable
private fun TrackSurface(
    track: Track, colors: Tones, active: Boolean, playing: Boolean, height: Dp,
    onClick: () -> Unit, selection: Boolean? = null, divide: Boolean = true,
    body: @Composable RowScope.() -> Unit
) {
    val isTonalDetail = colors.surface != Neutral.surface
    val cardRestFill = if (isTonalDetail) {
        if (readableOn(colors.surface) == Color.White) lerp(colors.surface, Color.Black, .24f)
        else lerp(colors.container, Color.White, .38f)
    } else {
        Color.Transparent
    }
    val fill by animateColorAsState(
        when {
            selection == true -> colors.selected
            active -> colors.highlight
            else -> cardRestFill
        },
        tween(MotionSystem.state), label = "superfície da faixa"
    )
    val interaction = if (selection != null) Modifier.toggleable(
        value = selection, enabled = track.available, role = Role.Checkbox, onValueChange = { onClick() }
    ) else Modifier.clickable(enabled = track.available, role = Role.Button, onClick = onClick)
    val unavailable = stringResource(R.string.state_unavailable)
    val playingState = stringResource(R.string.state_playing)
    val pausedState = stringResource(R.string.state_paused)
    Column(Modifier.fillMaxWidth().padding(horizontal = if (isTonalDetail) 16.dp else 12.dp)) {
        val cardBorder = if (isTonalDetail) {
            Modifier.border(0.75.dp, colors.ink.copy(alpha = if (active) .20f else .08f), TrackShape)
        } else Modifier
        Row(
            Modifier.fillMaxWidth().heightIn(min = height).clip(TrackShape).background(fill)
                .then(cardBorder)
                .then(interaction).semantics {
                    if (!track.available) stateDescription = unavailable
                    else if (active) stateDescription = if (playing) playingState else pausedState
                }.padding(horizontal = if (isTonalDetail) 10.dp else 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = body
        )
        if (divide && !isTonalDetail) HorizontalDivider(
            Modifier.padding(horizontal = 8.dp), thickness = Dp.Hairline,
            color = if (active || selection == true) Color.Transparent else colors.ink.copy(alpha = .16f)
        )
    }
}

@Composable
private fun TrackIndex(
    number: Int, padded: Boolean, active: Boolean, playing: Boolean, colors: Tones, selection: Boolean? = null
) {
    Box(Modifier.widthIn(min = 30.dp), contentAlignment = Alignment.Center) {
        when {
            selection == true -> Icon(Icons.Default.Check, null, Modifier.size(19.dp), colors.accent)
            active && selection == null -> Equalizer(playing, colors.accent)
            else -> Text(
                if (padded) number.toString().padStart(2, '0') else number.toString(),
                color = colors.trackSecondary,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val Tones.trackSecondary get() = lerp(ink, surface, .20f)

@Composable
internal fun TrackArtwork(
    track: Track, colors: Tones, size: Dp = 44.dp, description: String? = null
) {
    val modifier = Modifier.size(size).clip(RoundedCornerShape(10.dp))
    val artwork = track.artwork
    val unavailable = stringResource(R.string.artwork_unavailable)
    if (artwork != null) CatalogArtwork(artDrawable(artwork),
        if (description == null) modifier else modifier.semantics { contentDescription = description }, track.record.artworkUrl)
    else Box(modifier.background(colors.container).semantics { contentDescription = unavailable },
        contentAlignment = Alignment.Center) {
        Icon(Icons.Default.MusicNote, null, Modifier.size(21.dp), colors.trackSecondary)
    }
}

// Returns the credited artists, or the given fallback when the track has none.
internal fun artistOrFallback(track: Track, fallback: String) = track.artistLabel.ifBlank { fallback }

// Artist text shown in the UI, with the localized "unknown artist" fallback.
@Composable
internal fun displayArtist(track: Track) = artistOrFallback(track, stringResource(R.string.unknown_artist))

@Composable
internal fun TrackLabel(
    track: Track, colors: Tones, modifier: Modifier = Modifier,
    active: Boolean = false, showDuration: Boolean = false, titleLines: Int = 1
) {
    val effectiveLines = if (LocalDensity.current.fontScale >= 1.3f) maxOf(titleLines, 2) else titleLines
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        TrackText(track.title, MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
            if (active) colors.accent else colors.ink, effectiveLines)
        val artist = displayArtist(track)
        val subtitle = when {
            !track.available -> stringResource(R.string.track_unavailable, artist)
            showDuration && track.seconds > 0 -> "$artist · ${track.durationLabel}"
            else -> artist
        }
        TrackText(subtitle, MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), colors.trackSecondary)
    }
}

@Composable
private fun TrackText(text: String, style: TextStyle, color: Color, maxLines: Int = 1) {
    Text(text, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun TrackAction(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    IconButton(onClick, modifier = Modifier.size(48.dp)) {
        Icon(icon, label, tint = color, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun TrackFavorite(track: Track, saved: Boolean, colors: Tones, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    TrackAction(
        if (saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
        stringResource(if (saved) R.string.unlike_track else R.string.like_track, track.title),
        if (saved) colors.accent else colors.trackSecondary
    ) {
        haptics.performHapticFeedback(if (saved) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        onClick()
    }
}

@Composable
internal fun SearchTrackItem(
    track: Track, active: Boolean, playing: Boolean, downloaded: Boolean, colors: Tones,
    onClick: () -> Unit, menu: @Composable () -> Unit
) {
    TrackSurface(track, colors, active, playing, 64.dp, onClick) {
        TrackArtwork(track, colors, description = stringResource(R.string.artwork_of, track.title))
        TrackLabel(track, colors, Modifier.weight(1f).padding(horizontal = 9.dp), active, titleLines = 2)
        if (active) Equalizer(playing, colors.accent)
        TrackDownloadBadge(downloaded, colors)
        TrackDuration(track.durationLabel.takeIf { track.seconds > 0 }.orEmpty(), colors)
        menu()
    }
}

@Composable
internal fun DownloadProgressGlyph(
    downloaded: Boolean,
    progress: Float?,
    colors: Tones,
    label: String,
    modifier: Modifier = Modifier.size(48.dp),
    ringSize: Dp = 24.dp,
    onClick: () -> Unit
) {
    val isDownloading = progress != null
    val smoothProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(MotionSystem.feedback),
        label = "download-progress"
    )
    val stateKey = when {
        isDownloading -> 1
        downloaded -> 2
        else -> 0
    }
    IconButton(onClick = onClick, enabled = !isDownloading, modifier = modifier) {
        AnimatedContent(
            targetState = stateKey,
            transitionSpec = {
                if (MotionSystem.reducedMotion()) fadeIn(snap()) togetherWith fadeOut(snap())
                else (fadeIn(tween(MotionSystem.feedback)) + scaleIn(initialScale = .82f, animationSpec = tween(MotionSystem.feedback)))
                    .togetherWith(fadeOut(tween(MotionSystem.feedback)))
            },
            label = "download-state-morph"
        ) { state ->
            when (state) {
                1 -> Box(Modifier.size(ringSize), contentAlignment = Alignment.Center) {
                    if (smoothProgress > 0.02f) {
                        CircularProgressIndicator(
                            progress = { smoothProgress },
                            modifier = Modifier.size(ringSize),
                            color = colors.accent,
                            trackColor = colors.ink.copy(alpha = .16f),
                            strokeWidth = 2.4.dp
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(ringSize),
                            color = colors.accent,
                            trackColor = colors.ink.copy(alpha = .16f),
                            strokeWidth = 2.4.dp
                        )
                    }
                    Icon(
                        Icons.Default.FileDownload,
                        label,
                        Modifier.size(ringSize * 0.52f),
                        colors.accent
                    )
                }
                2 -> Icon(Icons.Default.DownloadDone, label, Modifier.size(21.dp), colors.accent)
                else -> Icon(Icons.Default.FileDownload, label, Modifier.size(21.dp), colors.trackSecondary)
            }
        }
    }
}

@Composable
private fun TrackDownloadBadge(downloaded: Boolean, colors: Tones, downloadProgress: Float? = null) {
    if (downloadProgress != null) {
        val smooth by animateFloatAsState(
            targetValue = downloadProgress.coerceIn(0f, 1f),
            animationSpec = tween(MotionSystem.feedback),
            label = "row-download-progress"
        )
        Box(Modifier.padding(end = 6.dp).size(20.dp), contentAlignment = Alignment.Center) {
            if (smooth > 0.02f) {
                CircularProgressIndicator(
                    progress = { smooth },
                    modifier = Modifier.size(18.dp),
                    color = colors.accent,
                    trackColor = colors.ink.copy(alpha = .16f),
                    strokeWidth = 2.dp
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = colors.accent,
                    trackColor = colors.ink.copy(alpha = .16f),
                    strokeWidth = 2.dp
                )
            }
            Icon(Icons.Default.FileDownload, null, Modifier.size(10.dp), colors.accent)
        }
        return
    }
    if (!downloaded) return
    Box(
        Modifier.padding(end = 6.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.accent.copy(alpha = .16f))
            .border(0.75.dp, colors.accent.copy(alpha = .35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "OFFLINE",
            color = colors.accent,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun TrackDuration(duration: String, colors: Tones) {
    Text(duration, Modifier.padding(start = 2.dp).widthIn(min = 34.dp),
        color = colors.trackSecondary, style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            fontFeatureSettings = "tnum",
            textAlign = TextAlign.End
        ), maxLines = 1)
}

@Composable
internal fun AlbumTrackItem(
    track: Track, position: Int, active: Boolean, playing: Boolean, saved: Boolean,
    downloaded: Boolean, selection: Boolean?, colors: Tones, onClick: () -> Unit,
    onFavorite: () -> Unit, onDownload: () -> Unit, downloadProgress: Float? = null,
    menu: @Composable () -> Unit
) {
    TrackSurface(track, colors, active, playing, 64.dp, onClick, selection) {
        TrackIndex(position, true, active, playing, colors, selection)
        TrackLabel(track, colors, Modifier.weight(1f).padding(start = 6.dp), active, showDuration = true)
        if (selection == null) {
            if (track.available) DownloadProgressGlyph(
                downloaded = downloaded,
                progress = downloadProgress,
                colors = colors,
                label = stringResource(if (downloaded) R.string.remove_simulated_download_of else R.string.simulate_download_of, track.title),
                onClick = onDownload
            ) else Spacer(Modifier.width(48.dp))
            TrackFavorite(track, saved, colors, onFavorite)
            menu()
        }
    }
}

@Composable
internal fun PlaylistTrackItem(
    track: Track, position: Int, active: Boolean, playing: Boolean, downloaded: Boolean,
    selection: Boolean?, colors: Tones, onClick: () -> Unit, downloadProgress: Float? = null,
    menu: @Composable () -> Unit
) {
    TrackSurface(track, colors, active, playing, 70.dp, onClick, selection) {
        TrackIndex(position, false, active, playing, colors, selection)
        TrackArtwork(track, colors)
        TrackLabel(track, colors, Modifier.weight(1f).padding(horizontal = 9.dp), active)
        TrackDownloadBadge(downloaded, colors, downloadProgress)
        TrackDuration(track.durationLabel.takeIf { track.seconds > 0 }.orEmpty(), colors)
        if (selection == null) menu()
    }
}

@Composable
internal fun ArtistPopularTrackItem(
    track: Track, position: Int, active: Boolean, playing: Boolean, saved: Boolean,
    colors: Tones, onClick: () -> Unit, onFavorite: () -> Unit, menu: @Composable () -> Unit
) {
    TrackSurface(track, colors, active, playing, 68.dp, onClick) {
        TrackIndex(position, false, active, playing, colors)
        TrackArtwork(track, colors)
        TrackLabel(track, colors, Modifier.weight(1f).padding(start = 9.dp), active, showDuration = true)
        TrackFavorite(track, saved, colors, onFavorite)
        menu()
    }
}

@Composable
internal fun QueueTrackItem(
    track: Track, colors: Tones, active: Boolean = false, playing: Boolean = false,
    onClick: () -> Unit, leading: @Composable () -> Unit = {}, trailing: @Composable () -> Unit
) {
    TrackSurface(track, colors, active, playing, 64.dp, onClick, divide = !active) {
        leading()
        TrackArtwork(track, colors, if (active) 48.dp else 44.dp)
        TrackLabel(track, colors, Modifier.weight(1f).padding(start = 10.dp), active, showDuration = true)
        trailing()
    }
}
