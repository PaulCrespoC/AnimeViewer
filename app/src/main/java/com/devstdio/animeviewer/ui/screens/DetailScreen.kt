@file:OptIn(
    androidx.tv.material3.ExperimentalTvMaterial3Api::class,
    androidx.tv.foundation.ExperimentalTvFoundationApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

package com.devstdio.animeviewer.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.LazyRow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Bookmark
import com.devstdio.animeviewer.data.model.AnimeDetail
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.data.model.Episode
import com.devstdio.animeviewer.data.model.RelatedAnime
import com.devstdio.animeviewer.data.model.WatchProgress
import com.devstdio.animeviewer.ui.DetailExtras
import com.devstdio.animeviewer.ui.LoadState
import com.devstdio.animeviewer.ui.components.AppButton
import com.devstdio.animeviewer.ui.components.BackButton
import com.devstdio.animeviewer.ui.components.CardSurface
import com.devstdio.animeviewer.ui.components.EpisodeCard
import com.devstdio.animeviewer.ui.components.ErrorPanel
import com.devstdio.animeviewer.ui.components.LoadingPanel
import com.devstdio.animeviewer.ui.components.MetaChip
import com.devstdio.animeviewer.ui.components.RemoteImage
import com.devstdio.animeviewer.ui.components.SectionHeader
import com.devstdio.animeviewer.ui.theme.Accent
import com.devstdio.animeviewer.ui.theme.AccentBright
import com.devstdio.animeviewer.ui.theme.Gold
import com.devstdio.animeviewer.ui.theme.Ink
import com.devstdio.animeviewer.ui.theme.TextMuted
import com.devstdio.animeviewer.ui.theme.TextPrimary
import com.devstdio.animeviewer.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(
    state: LoadState<AnimeDetail>,
    extras: DetailExtras,
    progress: List<WatchProgress>,
    watched: Set<String>,
    alternatives: List<AnimeSummary>,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlay: (AnimeDetail, Episode, List<Episode>) -> Unit,
    onLoadMore: () -> Unit,
    onRelated: (RelatedAnime) -> Unit,
    onOpenAlternative: (AnimeSummary) -> Unit,
    onTrailer: (String) -> Unit,
    onToggleWatched: (String, Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
) {
    when (state) {
        is LoadState.Loading, LoadState.Idle -> Box(
            Modifier
                .fillMaxSize()
                .padding(top = 76.dp),
        ) {
            LoadingPanel("Preparando la ficha", "Leyendo episodios y metadatos…")
        }
        is LoadState.Error -> Box(
            Modifier
                .fillMaxSize()
                .padding(top = 76.dp),
        ) {
            ErrorPanel(state.message, onRetry)
        }
        is LoadState.Success -> {
            val detail = state.data
            val sorted = detail.episodes.sortedBy { it.number }
            val watchedCount = sorted.count { it.url in watched }
            val lastProgress = progress.firstOrNull {
                it.animeUrl == detail.url && it.episodeUrl !in watched
            }
            val playFocus = androidx.compose.runtime.remember {
                androidx.compose.ui.focus.FocusRequester()
            }
            val loadMoreFocus = androidx.compose.runtime.remember {
                androidx.compose.ui.focus.FocusRequester()
            }
            val lastEpisodeFocus = androidx.compose.runtime.remember {
                androidx.compose.ui.focus.FocusRequester()
            }
            val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            var wasLoadingMore by androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf(false)
            }

            androidx.compose.runtime.LaunchedEffect(extras.loadingMore) {
                if (wasLoadingMore && !extras.loadingMore) {
                    kotlinx.coroutines.delay(180)
                    runCatching {
                        if (detail.hasMoreEpisodes) {
                            loadMoreFocus.requestFocus()
                        } else {
                            lastEpisodeFocus.requestFocus()
                        }
                    }
                }
                wasLoadingMore = extras.loadingMore
            }

            androidx.compose.runtime.LaunchedEffect(detail.slug) {
                runCatching { gridState.scrollToItem(0, 0) }
                kotlinx.coroutines.delay(200)
                runCatching { playFocus.requestFocus() }
                kotlinx.coroutines.delay(260)
                runCatching { gridState.scrollToItem(0, 0) }
            }
            val resumeEpisode = lastProgress?.let { p ->
                sorted.firstOrNull { it.url == p.episodeUrl }
                    ?: Episode(
                        number = p.episodeNumber,
                        title = "${detail.title} - ${p.episodeNumber}",
                        url = p.episodeUrl,
                        thumbnail = p.thumbnail ?: detail.wideImage ?: detail.poster,
                        airDate = null,
                    )
            }
            val primaryEpisode = resumeEpisode ?: sorted.firstOrNull {
                it.url !in watched &&
                    (progress.firstOrNull { p -> p.episodeUrl == it.url }?.fraction ?: 0f) < 0.9f
            } ?: sorted.firstOrNull()
            val primaryLabel = when {
                primaryEpisode == null -> "Sin episodios"
                resumeEpisode != null -> "Continuar E${resumeEpisode.number}"
                watchedCount == 0 && primaryEpisode.number == sorted.firstOrNull()?.number ->
                    "Reproducir E${primaryEpisode.number}"
                watchedCount == sorted.size && sorted.isNotEmpty() -> "Volver a ver E1"
                else -> "Ver E${primaryEpisode.number}"
            }

            Box(Modifier.fillMaxSize()) {
                RemoteImage(
                    url = detail.wideImage ?: detail.poster,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    targetWidthPx = 1280,
                    targetHeightPx = 720,
                    crossfadeMs = 0,
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Ink.copy(alpha = 0.62f),
                                    Ink.copy(alpha = 0.94f),
                                    Ink,
                                ),
                            ),
                        ),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Ink.copy(alpha = 0.94f), Ink.copy(alpha = 0.45f), Ink.copy(alpha = 0.9f)),
                            ),
                        ),
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 0.dp, bottom = 44.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "top-space", span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(Modifier.height(88.dp))
                    }
                    item(key = "detail-header", span = { GridItemSpan(maxLineSpan) }) {
                        DetailHeader(
                            detail = detail,
                            primaryLabel = primaryLabel,
                            primaryEnabled = primaryEpisode != null,
                            watchedCount = watchedCount,
                            totalEpisodes = maxOf(detail.episodesTotal, sorted.size),
                            isFavorite = isFavorite,
                            playFocus = playFocus,
                            onPlayFocused = {
                                scope.launch {
                                    kotlinx.coroutines.delay(260)
                                    runCatching { gridState.scrollToItem(0, 0) }
                                }
                            },
                            onPlay = {
                                if (primaryEpisode != null) onPlay(detail, primaryEpisode, sorted)
                            },
                            onTrailer = {
                                detail.trailerYoutubeId?.let { id -> onTrailer(id) }
                            },
                            onToggleFavorite = onToggleFavorite,
                        )
                    }
                    item(key = "episodes-title", span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            SectionHeader(
                                title = "Episodios",
                                subtitle = buildString {
                                    if (detail.episodesTotal > 0) append("${detail.episodesTotal} disponibles")
                                    if (watchedCount > 0) append(" · $watchedCount vistos")
                                    if (detail.hasMoreEpisodes) append(" · carga más para ver todos")
                                },
                                horizontalPadding = 0.dp,
                            )
                            Text(
                                text = "Mantén OK sobre un episodio para marcarlo como visto o no visto.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                modifier = Modifier.padding(top = 3.dp, bottom = 6.dp),
                            )
                        }
                    }
                    if (sorted.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = "Este título todavía no tiene episodios publicados.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    } else {
                        items(
                            count = sorted.size,
                            key = { index -> sorted[index].url },
                        ) { index ->
                            val episode = sorted[index]
                            EpisodeCard(
                                episode = episode.copy(title = "Episodio ${episode.number}"),
                                onClick = { onPlay(detail, episode, sorted) },
                                width = null,
                                subtitle = episode.airDate ?: detail.quality ?: "HD",
                                progress = progress.firstOrNull { it.episodeUrl == episode.url },
                                watched = episode.url in watched,
                                onLongClick = {
                                    onToggleWatched(episode.url, episode.url !in watched)
                                },
                                modifier = if (index == sorted.lastIndex) {
                                    Modifier.focusRequester(lastEpisodeFocus)
                                } else {
                                    Modifier
                                },
                            )
                        }
                    }
                    if (detail.hasMoreEpisodes || extras.loadingMore) {
                        item(key = "load-more", span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppButton(
                                    text = if (extras.loadingMore) {
                                        "Cargando episodios…"
                                    } else {
                                        "Cargar más episodios"
                                    },
                                    onClick = {
                                        if (!extras.loadingMore) onLoadMore()
                                    },
                                    icon = if (extras.loadingMore) null else Icons.Rounded.Refresh,
                                    primary = false,
                                    modifier = if (detail.hasMoreEpisodes) {
                                        Modifier.focusRequester(loadMoreFocus)
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                            if (!extras.error.isNullOrBlank()) {
                                Text(
                                    text = extras.error,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                    if (detail.related.isNotEmpty()) {
                        item(key = "related", span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.padding(top = 14.dp)) {
                                SectionHeader(
                                    title = "Temporadas y relacionados",
                                    horizontalPadding = 0.dp,
                                )
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(detail.related.size) { index ->
                                        RelatedCard(
                                            related = detail.related[index],
                                            onClick = { onRelated(detail.related[index]) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (alternatives.isNotEmpty()) {
                        item(key = "other-sources", span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.padding(top = 18.dp)) {
                                SectionHeader(
                                    title = "También disponible en otras fuentes",
                                    subtitle = "Coincidencias por nombre entre proveedores",
                                    horizontalPadding = 0.dp,
                                )
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(alternatives.size) { index ->
                                        val alternative = alternatives[index]
                                        com.devstdio.animeviewer.ui.components.PosterCard(
                                            anime = alternative,
                                            onClick = { onOpenAlternative(alternative) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackButton(
                        onClick = onBack,
                        modifier = Modifier.onKeyEvent { event ->
                            if (event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                                event.key == androidx.compose.ui.input.key.Key.DirectionDown
                            ) {
                                runCatching { playFocus.requestFocus() }
                                true
                            } else {
                                false
                            }
                        },
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = detail.sourceName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Accent,
                    )
                    Text(
                        text = "  /  ${detail.type ?: "ANIME"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "FUENTE PÚBLICA",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailHeader(
    detail: AnimeDetail,
    primaryLabel: String,
    primaryEnabled: Boolean,
    watchedCount: Int,
    totalEpisodes: Int,
    isFavorite: Boolean,
    playFocus: androidx.compose.ui.focus.FocusRequester,
    onPlayFocused: () -> Unit,
    onPlay: () -> Unit,
    onTrailer: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            modifier = Modifier
                .width(150.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1A1A22)),
        ) {
            RemoteImage(
                url = detail.poster,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                targetWidthPx = 320,
                targetHeightPx = 480,
                crossfadeMs = 0,
            )
        }
        Spacer(Modifier.width(26.dp))
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 40.sp,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!detail.rating.isNullOrBlank()) {
                    Spacer(Modifier.width(12.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Ink.copy(alpha = 0.55f))
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Star, null, tint = Gold, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = detail.rating,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                        )
                    }
                }
            }
            if (!detail.altTitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = detail.altTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                detail.type?.let { MetaChip(it, accent = true) }
                MetaChip(detail.sourceName)
                detail.status?.let { MetaChip(it) }
                detail.duration?.let { MetaChip(it) }
                detail.quality?.let { MetaChip(it) }
                detail.demographic?.let { MetaChip(it) }
                if (totalEpisodes > 0) {
                    MetaChip("$watchedCount/$totalEpisodes vistos")
                }
            }
            if (detail.genres.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Text(
                    text = detail.genres.joinToString("  ·  "),
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (detail.synopsis.isNotBlank()) {
                Spacer(Modifier.height(9.dp))
                Text(
                    text = detail.synopsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppButton(
                    text = primaryLabel,
                    onClick = onPlay,
                    enabled = primaryEnabled,
                    icon = Icons.Rounded.PlayArrow,
                    modifier = Modifier
                        .focusRequester(playFocus)
                        .onFocusChanged { if (it.isFocused) onPlayFocused() },
                )
                AppButton(
                    text = if (isFavorite) "En Mi lista" else "Mi lista",
                    onClick = onToggleFavorite,
                    icon = Icons.Rounded.Bookmark,
                    primary = isFavorite,
                )
                if (!detail.trailerYoutubeId.isNullOrBlank()) {
                    AppButton(
                        text = "Ver tráiler",
                        onClick = onTrailer,
                        primary = false,
                    )
                }
            }
            val extraInfo = buildString {
                detail.studios.firstOrNull()?.let { append("Estudio: $it") }
                detail.aired?.takeIf { it.isNotBlank() }?.let {
                    if (isNotEmpty()) append("  ·  ")
                    append("Emitido: $it")
                }
            }
            if (extraInfo.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = extraInfo,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun RelatedCard(related: RelatedAnime, onClick: () -> Unit) {
    CardSurface(onClick = onClick, modifier = Modifier.width(224.dp), shapeRadius = 12) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = related.relation?.uppercase() ?: "RELACIONADO",
                style = MaterialTheme.typography.labelSmall,
                color = Accent,
                maxLines = 1,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = related.title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = related.type ?: "Ver ficha",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
    }
}
