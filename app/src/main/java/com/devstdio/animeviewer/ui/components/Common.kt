@file:OptIn(
    androidx.tv.material3.ExperimentalTvMaterial3Api::class,
    androidx.tv.foundation.ExperimentalTvFoundationApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

package com.devstdio.animeviewer.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyRow
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.data.model.Episode
import com.devstdio.animeviewer.data.model.WatchProgress
import com.devstdio.animeviewer.ui.theme.Accent
import com.devstdio.animeviewer.ui.theme.AccentBright
import com.devstdio.animeviewer.ui.theme.Gold
import com.devstdio.animeviewer.ui.theme.Ink
import com.devstdio.animeviewer.ui.theme.InkSoft
import com.devstdio.animeviewer.ui.theme.Line
import com.devstdio.animeviewer.ui.theme.Mint
import com.devstdio.animeviewer.ui.theme.SurfaceRaised
import com.devstdio.animeviewer.ui.theme.TextMuted
import com.devstdio.animeviewer.ui.theme.TextPrimary
import com.devstdio.animeviewer.ui.theme.TextSecondary
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star

enum class RootTab(val label: String, val icon: ImageVector) {
    Home("Inicio", Icons.Rounded.Home),
    Directory("Directorio", Icons.Rounded.GridView),
    Schedule("Horario", Icons.Rounded.CalendarMonth),
    Search("Buscar", Icons.Rounded.Search),
    Library("Mi lista", Icons.Rounded.Bookmark),
}

/**
 * Mantiene el elemento enfocado dentro del scroll más cercano. Compose no desplaza
 * automáticamente las tarjetas de una LazyRow/LazyColumn al recibir foco en TV.
 */
/**
 * Compose ya desplaza el elemento enfocado dentro de su contenedor (focusable() incluye
 * bringIntoView). Se conserva como no-op para no lanzar un segundo scroll por cada foco.
 */
@Suppress("NOTHING_TO_INLINE")
inline fun Modifier.bringIntoViewOnFocus(): Modifier = this

@Composable
fun AppBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // El fondo lo pinta la ventana (windowBackground = Ink). Evitamos capas a pantalla
    // completa: en GPUs de TV de gama baja cada capa extra cuesta ~2-3 ms por frame.
    Box(modifier = modifier.fillMaxSize()) {
        content()
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TopNavBar(
    selected: RootTab?,
    onTab: (RootTab) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateDown: () -> Unit = {},
) {
    var clock by remember { mutableStateOf(currentClock()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            clock = currentClock()
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Ink.copy(alpha = 0.98f),
                        Ink.copy(alpha = 0.82f),
                        Color.Transparent,
                    ),
                ),
            )
            .padding(horizontal = 32.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(9.dp))
            Text(
                text = "ANIME",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "VIEWER",
                style = MaterialTheme.typography.titleLarge,
                color = Accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.width(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            RootTab.entries.forEach { tab ->
                NavPill(
                    label = tab.label,
                    icon = tab.icon,
                    selected = tab == selected,
                    onClick = { onTab(tab) },
                    onNavigateDown = onNavigateDown,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = clock,
            style = MaterialTheme.typography.titleMedium,
            color = TextSecondary,
        )
        Spacer(Modifier.width(12.dp))
        CircleIconButton(
            icon = Icons.Rounded.Settings,
            description = "Ajustes",
            onClick = onSettings,
            modifier = Modifier.onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                    onNavigateDown()
                    true
                } else {
                    false
                }
            },
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun NavPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    onNavigateDown: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Surface(
        onClick = onClick,
        modifier = Modifier.onKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                onNavigateDown()
                true
            } else {
                false
            }
        },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Accent.copy(alpha = 0.16f) else Color.Transparent,
            contentColor = if (selected) TextPrimary else TextSecondary,
            focusedContainerColor = TextPrimary,
            focusedContentColor = Ink,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f, pressedScale = 0.97f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(0.dp, Color.Transparent), shape = shape),
        ),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow.None,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CircleIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.bringIntoViewOnFocus(),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = SurfaceRaised.copy(alpha = 0.75f),
            contentColor = TextSecondary,
            focusedContainerColor = TextPrimary,
            focusedContentColor = Ink,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f, pressedScale = 0.94f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow.None,
        ),
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Icon(icon, description, Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 32.dp,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (onSeeAll != null) {
            Surface(
                onClick = onSeeAll,
                modifier = Modifier.bringIntoViewOnFocus(),
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color.Transparent,
                    contentColor = TextSecondary,
                    focusedContainerColor = TextPrimary,
                    focusedContentColor = Ink,
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Ver todo", style = MaterialTheme.typography.labelMedium)
                    Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PosterCard(
    anime: AnimeSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = 142.dp,
    showRank: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    CardSurface(
        onClick = onClick,
        modifier = (if (width != null) modifier.width(width) else modifier.fillMaxWidth()),
        shapeRadius = 12,
        onLongClick = onLongClick,
    ) {
        Column {
            Box {
                RemoteImage(
                    url = anime.poster,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f),
                    contentScale = ContentScale.Crop,
                    targetWidthPx = 320,
                    targetHeightPx = 480,
                    crossfadeMs = 0,
                )
                if (showRank && anime.rank != null) {
                    Text(
                        text = "%02d".format(anime.rank),
                        style = MaterialTheme.typography.displaySmall,
                        color = Gold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 12.dp, top = 4.dp),
                    )
                }
                if (!anime.votes.isNullOrZero()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Ink.copy(alpha = 0.72f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = compactNumber(anime.votes ?: 0),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                        )
                    }
                }
                if (anime.status != null) {
                    Text(
                        text = anime.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (anime.status.contains("emisi", true)) Accent.copy(alpha = 0.9f) else Ink.copy(alpha = 0.78f))
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
            }
            Column(Modifier.padding(start = 3.dp, end = 3.dp, top = 9.dp)) {
                Text(
                    text = anime.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = listOfNotNull(
                        anime.sourceName.takeIf { anime.provider != "jkanime" },
                        anime.type,
                        anime.episodeLabel,
                    ).joinToString(" · ").ifBlank { "Anime" },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun EpisodeCard(
    episode: Episode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    progress: WatchProgress? = null,
    watched: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    width: Dp? = 255.dp,
) {
    CardSurface(
        onClick = onClick,
        modifier = (if (width != null) modifier.width(width) else modifier.fillMaxWidth()),
        shapeRadius = 12,
        onLongClick = onLongClick,
    ) {
        Column {
            Box {
                RemoteImage(
                    url = episode.thumbnail,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                    contentScale = ContentScale.Crop,
                    targetWidthPx = 640,
                    targetHeightPx = 360,
                    crossfadeMs = 0,
                )
                if (watched) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(Ink.copy(alpha = 0.5f)),
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Ink.copy(alpha = 0.78f))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = AccentBright,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "EP ${episode.number}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                    )
                }
                if (progress != null && progress.fraction > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Ink.copy(alpha = 0.7f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.fraction)
                                .height(4.dp)
                                .background(Accent),
                        )
                    }
                }
                if (watched) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Mint.copy(alpha = 0.95f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Visto",
                            tint = Ink,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
            Column(Modifier.padding(horizontal = 3.dp, vertical = 9.dp)) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (watched) TextMuted else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle ?: episode.airDate ?: "Disponible en HD",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ContinueCard(
    progress: WatchProgress,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 255.dp,
) {
    CardSurface(
        onClick = onClick,
        modifier = modifier.width(width),
        shapeRadius = 12,
        onLongClick = onRemove,
    ) {
        Column {
            Box {
                RemoteImage(
                    url = progress.thumbnail ?: progress.poster,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                    contentScale = ContentScale.Crop,
                    targetWidthPx = 640,
                    targetHeightPx = 360,
                    crossfadeMs = 0,
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Ink.copy(alpha = 0.64f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(Ink.copy(alpha = 0.72f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.fraction)
                            .height(5.dp)
                            .background(Accent),
                    )
                }
            }
            Column(Modifier.padding(horizontal = 3.dp, vertical = 9.dp)) {
                Text(
                    text = progress.animeTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "EP ${progress.episodeNumber} · ${remainingLabel(progress)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CardSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shapeRadius: Int = 14,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(shapeRadius.dp)
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = SurfaceRaised.copy(alpha = 0.55f),
            contentColor = TextPrimary,
            focusedContainerColor = SurfaceRaised.copy(alpha = 0.8f),
            focusedContentColor = TextPrimary,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f, pressedScale = 0.985f),
        // Borde blanco grueso: se distingue a 3 m de distancia en una TV de 50".
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp, TextPrimary), shape = shape),
        ),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow.None,
        ),
    ) {
        content()
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true,
    scrollOnFocus: Boolean = true,
) {
    val colors = if (primary) {
        ButtonDefaults.colors(
            containerColor = Accent,
            contentColor = TextPrimary,
            focusedContainerColor = TextPrimary,
            focusedContentColor = Ink,
            pressedContainerColor = AccentBright,
            pressedContentColor = Ink,
            disabledContainerColor = Accent.copy(alpha = 0.35f),
            disabledContentColor = TextPrimary.copy(alpha = 0.5f),
        )
    } else {
        ButtonDefaults.colors(
            containerColor = Color(0xFF23232D).copy(alpha = 0.85f),
            contentColor = TextPrimary,
            focusedContainerColor = TextPrimary,
            focusedContentColor = Ink,
            pressedContainerColor = TextSecondary,
            pressedContentColor = Ink,
        )
    }
    Button(
        onClick = onClick,
        modifier = if (scrollOnFocus) modifier.bringIntoViewOnFocus() else modifier,
        enabled = enabled,
        colors = colors,
        scale = ButtonDefaults.scale(focusedScale = 1.05f, pressedScale = 0.97f),
        border = ButtonDefaults.border(
            border = Border.None,
            focusedBorder = Border.None,
        ),
        glow = ButtonDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 13.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    Surface(
        onClick = onClick,
        modifier = modifier.bringIntoViewOnFocus(),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Accent else SurfaceRaised.copy(alpha = 0.85f),
            contentColor = if (selected) TextPrimary else TextSecondary,
            focusedContainerColor = TextPrimary,
            focusedContentColor = Ink,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f, pressedScale = 0.97f),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Line.copy(alpha = 0.7f)), shape = shape),
            focusedBorder = Border(BorderStroke(0.dp, Color.Transparent), shape = shape),
        ),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow.None,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
            maxLines = 1,
        )
    }
}

private val PlaceholderPainter = androidx.compose.ui.graphics.painter.ColorPainter(SurfaceRaised)

@Composable
fun RemoteImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    targetWidthPx: Int? = null,
    targetHeightPx: Int? = null,
    crossfadeMs: Int = 0,
) {
    val context = LocalContext.current
    if (url.isNullOrBlank()) {
        Box(
            modifier = modifier.background(
                Brush.linearGradient(listOf(SurfaceRaised, InkSoft)),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(28.dp),
            )
        }
        return
    }
    val request = remember(url, targetWidthPx, targetHeightPx, crossfadeMs) {
        ImageRequest.Builder(context)
            .data(url)
            .apply {
                if (targetWidthPx != null && targetHeightPx != null) {
                    size(targetWidthPx, targetHeightPx)
                }
                if (crossfadeMs > 0) crossfade(crossfadeMs)
            }
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = contentScale,
        placeholder = PlaceholderPainter,
        error = PlaceholderPainter,
        modifier = modifier,
    )
}

@Composable
fun LoadingPanel(
    title: String = "Cargando catálogo",
    subtitle: String = "Extrayendo datos de JkAnime…",
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            OrbitalLoader()
            Spacer(Modifier.height(22.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
    }
}

@Composable
fun OrbitalLoader(modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val transition = rememberInfiniteTransition(label = "loader")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "rotation",
    )
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .rotate(rotation)
                .drawBehind {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Color.Transparent, Accent, AccentBright)),
                        startAngle = 20f,
                        sweepAngle = 250f,
                        useCenter = false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 5.dp.toPx(),
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        ),
                    )
                },
        )
        Box(
            Modifier
                .size(size * 0.52f)
                .clip(CircleShape)
                .background(Accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = AccentBright,
                modifier = Modifier.size(size * 0.3f),
            )
        }
    }
}

@Composable
fun ErrorPanel(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(520.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(SurfaceRaised),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = AccentBright,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "No se pudo cargar",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppButton("Reintentar", onRetry, icon = Icons.Rounded.Refresh)
                if (secondaryLabel != null && onSecondary != null) {
                    AppButton(secondaryLabel, onSecondary, primary = false)
                }
            }
        }
    }
}

@Composable
fun EmptyPanel(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Search,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(46.dp))
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
    }
}

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    CircleIconButton(
        icon = Icons.Rounded.ArrowBack,
        description = "Volver",
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
fun MetaChip(text: String, accent: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = if (accent) TextPrimary else TextSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (accent) Accent.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.075f))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        maxLines = 1,
    )
}

@Composable
fun InfoRow(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            modifier = Modifier.width(96.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun currentClock(): String =
    LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

private fun compactNumber(value: Int): String = when {
    value >= 1_000_000 -> String.format("%.1fM", value / 1_000_000f)
    value >= 1_000 -> String.format("%.1fk", value / 1_000f)
    else -> value.toString()
}

private fun Int?.isNullOrZero(): Boolean = this == null || this == 0

private fun remainingLabel(progress: WatchProgress): String {
    val remaining = (progress.durationMs - progress.positionMs).coerceAtLeast(0L)
    if (remaining <= 0L) return "Finalizado"
    val minutes = remaining / 60_000L
    return if (minutes < 1) "menos de 1 min" else "$minutes min restantes"
}

/** Animación de entrada suave para bloques de contenido. */
@Composable
fun enterAlpha(visible: Boolean): Float {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(420),
        label = "enterAlpha",
    )
    return alpha
}

/**
 * Fila horizontal de tarjetas con foco TV. Se expone aquí para que todas las rails
 * compartan exactamente el mismo padding y comportamiento.
 */
@Composable
fun <T> TvRail(
    items: List<T>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 32.dp),
    item: @Composable (T) -> Unit,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(items.size) { index ->
            item(items[index])
        }
    }
}
