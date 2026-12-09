package com.resonance.music

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class DetailKind { Album, Playlist, Artist }

internal val LocalEditorialTones = compositionLocalOf<(Tones) -> Unit> { {} }

@Composable
internal fun adaptiveEditorialTitleStyle(title: String, artist: Boolean): androidx.compose.ui.text.TextStyle {
    val base = MaterialTheme.typography.headlineLarge
    if (artist) return base.copy(fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.64).sp)
    val len = title.trim().length
    return when {
        len <= 16 -> base.copy(fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.9).sp)
        len <= 28 -> base.copy(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp)
        else -> base.copy(fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
    }
}

@Composable
internal fun EditorialDetail(
    title: String,
    kind: DetailKind,
    colors: Tones,
    back: () -> Unit,
    hero: @Composable (Modifier) -> Unit,
    content: LazyListScope.() -> Unit
) {
    val list = rememberLazyListState()
    val header = rememberCollapsingHeader(list, titleItemIndex = 0)
    val parent = LocalSurfaceContinuity.current
    val publishTones = LocalEditorialTones.current
    LaunchedEffect(colors) { publishTones(colors) }
    val artist = kind == DetailKind.Artist
    val edge = parent.copy(upper = colors.surface, lower = colors.container, hero = true)
    val heroStyle = adaptiveEditorialTitleStyle(title, artist)
    CompositionLocalProvider(LocalSurfaceContinuity provides edge) {
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to lerp(colors.surface, colors.accent, .14f),
                .45f to lerp(colors.surface, colors.container, .52f),
                1f to colors.surface
            )
        )) {
            LazyColumn(
                Modifier.fillMaxSize().scrollAwareContinuity(list, DetailHeaderHeight, collapsingHeader = header),
                state = list,
                contentPadding = edge.padding(top = 0.dp, bottom = edge.bottom + 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item("hero") { hero(header.heroAnchor()) }
                content()
            }
            AdaptiveCollapsingHeader(
                title = title,
                colors = colors,
                back = back,
                state = header,
                textAlign = if (artist) TextAlign.Start else TextAlign.Center,
                heroMaxLines = 2,
                heroTitleStyle = heroStyle
            )
        }
    }
}

@Composable
internal fun EditorialHero(
    kind: DetailKind,
    title: String,
    colors: Tones,
    titleModifier: Modifier = Modifier,
    subtitle: String = "",
    metadata: String = "",
    eyebrow: String = "",
    hasArtwork: Boolean = true,
    onSubtitle: (() -> Unit)? = null,
    artwork: @Composable (Modifier, Int) -> Unit
) {
    val artist = kind == DetailKind.Artist
    val topInset = LocalSurfaceContinuity.current.top
    val titleStyle = adaptiveEditorialTitleStyle(title, artist)
    BoxWithConstraints(
        Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val heroWidth = minOf(maxWidth, 560.dp)
        val fullBleedHeight = if (artist) {
            (heroWidth / 1.16f).coerceIn(290.dp, 400.dp)
        } else {
            (heroWidth * 0.96f + topInset).coerceIn(330.dp, 450.dp)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val heroModifier = if (artist && !hasArtwork) {
                Modifier.width(heroWidth).heightIn(min = topInset + 220.dp)
            } else {
                Modifier.width(heroWidth).height(fullBleedHeight)
            }
            Box(heroModifier) {
                if (artist && !hasArtwork) {
                    val initials = remember(title) {
                        title.trim().split(Regex("[\\s\\-]+"))
                            .filter(String::isNotBlank)
                            .take(2)
                            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                            .joinToString("")
                    }
                    Column(
                        Modifier.fillMaxWidth().background(Brush.verticalGradient(
                            0f to lerp(colors.surface, colors.accent, .18f),
                            .58f to colors.container,
                            1f to colors.surface
                        )).padding(top = topInset + 56.dp, start = 18.dp, end = 18.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            Modifier.align(Alignment.CenterHorizontally)
                                .size(84.dp)
                                .clip(CircleShape)
                                .background(lerp(colors.container, colors.accent, .22f))
                                .border(1.dp, colors.accent.copy(alpha = .35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                initials.ifBlank { "♪" },
                                color = colors.ink,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (eyebrow.isNotBlank()) {
                                Text(
                                    eyebrow,
                                    color = colors.accent,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(title, titleModifier,
                                color = colors.ink, style = titleStyle,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (metadata.isNotBlank()) {
                                Text(metadata, color = colors.ink.copy(alpha = .78f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                } else {
                    artwork(Modifier.fillMaxSize(), 0)
                    if (artist) {
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                            0f to colors.surface.copy(alpha = .34f),
                            .38f to Color.Transparent,
                            .72f to colors.surface.copy(alpha = .80f),
                            1f to colors.surface
                        )))
                        Column(
                            Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (eyebrow.isNotBlank()) {
                                Text(
                                    eyebrow,
                                    color = colors.accent,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(title, titleModifier,
                                color = colors.ink, style = titleStyle,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (metadata.isNotBlank()) {
                                Text(metadata, color = colors.ink.copy(alpha = .78f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } else {
                        // Full-bleed edge-to-edge album/playlist artwork melting into dominant surface color
                        // with contrast protection behind status bar and display typography.
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                            0f to colors.surface.copy(alpha = .32f),
                            .24f to Color.Transparent,
                            .52f to colors.surface.copy(alpha = .42f),
                            .74f to colors.surface.copy(alpha = .86f),
                            .90f to colors.surface.copy(alpha = .97f),
                            1f to colors.surface
                        )))
                        Column(
                            Modifier.align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(start = 22.dp, end = 22.dp, bottom = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (eyebrow.isNotBlank()) {
                                Text(
                                    eyebrow.uppercase(),
                                    color = colors.ink.copy(alpha = .78f),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = .9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Text(
                                title,
                                titleModifier,
                                color = colors.ink,
                                style = titleStyle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            if (subtitle.isNotBlank()) {
                                val action = if (onSubtitle == null) Modifier.padding(top = 2.dp)
                                else Modifier.heightIn(min = 48.dp).clickable(onClick = onSubtitle).wrapContentHeight()
                                Row(
                                    action,
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        Modifier.size(8.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                    )
                                    Text(
                                        subtitle,
                                        color = colors.ink.copy(alpha = .90f),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (metadata.isNotBlank()) {
                                Text(
                                    metadata,
                                    color = colors.ink.copy(alpha = .74f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
