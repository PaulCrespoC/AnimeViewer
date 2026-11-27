@file:OptIn(
    androidx.tv.material3.ExperimentalTvMaterial3Api::class,
    androidx.tv.foundation.ExperimentalTvFoundationApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
)

package com.devstdio.animeviewer.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.data.model.Episode
import com.devstdio.animeviewer.data.model.HeroSlide
import com.devstdio.animeviewer.data.model.HomeFeed
import com.devstdio.animeviewer.data.model.WatchProgress
import com.devstdio.animeviewer.ui.LoadState
import com.devstdio.animeviewer.ui.components.AppButton
import com.devstdio.animeviewer.ui.components.ContinueCard
import com.devstdio.animeviewer.ui.components.EpisodeCard
import com.devstdio.animeviewer.ui.components.ErrorPanel
import com.devstdio.animeviewer.ui.components.LoadingPanel
import com.devstdio.animeviewer.ui.components.MetaChip
import com.devstdio.animeviewer.ui.components.PosterCard
import com.devstdio.animeviewer.ui.components.RemoteImage
import com.devstdio.animeviewer.ui.components.SectionHeader
import com.devstdio.animeviewer.ui.components.TvRail
import com.devstdio.animeviewer.ui.theme.Accent
import com.devstdio.animeviewer.ui.theme.AccentBright
import com.devstdio.animeviewer.ui.theme.Ink
import com.devstdio.animeviewer.ui.theme.TextMuted
import com.devstdio.animeviewer.ui.theme.TextPrimary
import com.devstdio.animeviewer.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    state: LoadState<HomeFeed>,
    progress: List<WatchProgress>,
    watched: Set<String>,
    onRetry: () -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
    onPlayEpisode: (AnimeSummary) -> Unit,
    onPlayContinue: (WatchProgress) -> Unit,
    onRemoveContinue: (String) -> Unit,
    onSeeAll: (String) -> Unit,
    focusRequester: FocusRequester? = null,
    onScrolledChange: (Boolean) -> Unit = {},
) {
    when (state) {
        is LoadState.Loading, LoadState.Idle -> LoadingPanel()
        is LoadState.Error -> ErrorPanel(state.message, onRetry)
        is LoadState.Success -> {
            val feed = state.data
            val listState = rememberLazyListState()
            val fallbackFocus = remember { FocusRequester() }
            val firstFocus = focusRequester ?: fallbackFocus
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            var didInitialFocus by remember { mutableStateOf(false) }
            var heroAutoAdvance by remember { mutableStateOf(true) }
            val activeProgress = remember(progress, watched) {
                progress.filter {
                    it.fraction in 0.01f..0.97f && it.episodeUrl !in watched
                }.take(12)
            }
            val scrolled by remember {
                androidx.compose.runtime.derivedStateOf {
                    listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 24
                }
            }
            val scrolledCallback by androidx.compose.runtime.rememberUpdatedState(onScrolledChange)
            LaunchedEffect(scrolled) { scrolledCallback(scrolled) }
            androidx.compose.runtime.DisposableEffect(Unit) {
                onDispose { scrolledCallback(false) }
            }

            LaunchedEffect(feed.generatedAt) {
                if (!didInitialFocus) {
                    delay(180)
                    runCatching { firstFocus.requestFocus() }
                    delay(220)
                    runCatching { listState.scrollToItem(0, 0) }
                    didInitialFocus = true
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        if (event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                            heroAutoAdvance = false
                        }
                        false
                    },
                contentPadding = PaddingValues(bottom = 52.dp),
            ) {
                item {
                    HeroCarousel(
                        slides = feed.hero,
                        firstFocus = firstFocus,
                        autoAdvance = heroAutoAdvance,
                        onOpenAnime = onOpenAnime,
                        onPlay = { slide ->
                            onPlayEpisode(slide.toPlaybackSummary())
                        },
                        onHeroFocused = {
                            // El hero siempre se muestra completo: si el foco vuelve a sus
                            // botones, la lista regresa arriba (y reaparece la barra superior).
                            if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                                scope.launch {
                                    kotlinx.coroutines.yield()
                                    runCatching { listState.animateScrollToItem(0, 0) }
                                }
                            }
                        },
                    )
                }
                if (activeProgress.isNotEmpty()) {
                    item {
                        RailBlock(
                            title = "Continuar viendo",
                            subtitle = "Retoma donde lo dejaste",
                        ) {
                            TvRail(activeProgress) { item ->
                                ContinueCard(
                                    progress = item,
                                    onClick = { onPlayContinue(item) },
                                    onRemove = { onRemoveContinue(item.episodeUrl) },
                                )
                            }
                        }
                    }
                }
                if (feed.latestEpisodes.isNotEmpty()) {
                    item {
                        RailBlock(
                            title = "Últimos episodios",
                            subtitle = "Recién subidos a JkAnime",
                            onSeeAll = { onSeeAll("latest") },
                        ) {
                            TvRail(feed.latestEpisodes) { anime ->
                                EpisodeCard(
                                    episode = anime.toEpisode(),
                                    onClick = { onPlayEpisode(anime) },
                                    subtitle = listOfNotNull(anime.type, anime.timeLabel).joinToString(" · "),
                                )
                            }
                        }
                    }
                }
                if (feed.topAnimes.isNotEmpty()) {
                    item {
                        RailBlock(
                            title = "Top de la semana",
                            subtitle = "Los animes más votados por la comunidad",
                            onSeeAll = { onSeeAll("top") },
                        ) {
                            TvRail(feed.topAnimes) { anime ->
                                PosterCard(anime = anime, onClick = { onOpenAnime(anime) }, showRank = true)
                            }
                        }
                    }
                }
                if (feed.donghuas.isNotEmpty()) {
                    item {
                        RailBlock(
                            title = "Donghuas",
                            subtitle = "Animación china, doblada y subtitulada",
                            onSeeAll = { onSeeAll("donghuas") },
                        ) {
                            TvRail(feed.donghuas) { anime ->
                                PosterCard(anime = anime, onClick = { onOpenAnime(anime) })
                            }
                        }
                    }
                }
                if (feed.ovas.isNotEmpty()) {
                    item {
                        RailBlock(
                            title = "OVAs y especiales",
                            subtitle = "Historias cortas para una sola noche",
                            onSeeAll = { onSeeAll("ovas") },
                        ) {
                            TvRail(feed.ovas) { anime ->
                                PosterCard(anime = anime, onClick = { onOpenAnime(anime) })
                            }
                        }
                    }
                }
                if (feed.recentAnimes.isNotEmpty()) {
                    item {
                        RailBlock(
                            title = "Recién agregados",
                            subtitle = "Nuevas series en el catálogo",
                            onSeeAll = { onSeeAll("directory") },
                        ) {
                            TvRail(feed.recentAnimes) { anime ->
                                PosterCard(anime = anime, onClick = { onOpenAnime(anime) })
                            }
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Accent),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Contenido público de JkAnime. AnimeViewer no aloja videos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCarousel(
    slides: List<HeroSlide>,
    firstFocus: FocusRequester,
    autoAdvance: Boolean,
    onOpenAnime: (AnimeSummary) -> Unit,
    onPlay: (HeroSlide) -> Unit,
    onHeroFocused: () -> Unit,
) {
    if (slides.isEmpty()) return
    var index by remember(slides) { mutableIntStateOf(0) }
    LaunchedEffect(slides, autoAdvance) {
        if (autoAdvance && slides.size > 1) {
            while (true) {
                delay(11_000)
                index = (index + 1) % slides.size
            }
        }
    }
    val slide = slides[index.coerceIn(0, slides.lastIndex)]

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(442.dp),
    ) {
        // Imagen a la derecha (no detrás del texto) + un único scrim horizontal y una
        // franja inferior corta: antes había 2 degradados a pantalla completa + crossfade
        // de dos imágenes, demasiado para la GPU de la TV.
        RemoteImage(
            url = slide.backdrop,
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.72f)
                .align(Alignment.TopEnd),
            contentScale = ContentScale.Crop,
            targetWidthPx = 1280,
            targetHeightPx = 720,
            crossfadeMs = 250,
        )
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.72f)
                .align(Alignment.TopEnd)
                .background(HeroScrim),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(90.dp)
                .align(Alignment.BottomCenter)
                .background(HeroBottomFade),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 44.dp, end = 420.dp, bottom = 34.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(26.dp)
                        .height(2.dp)
                        .background(Accent),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "DESTACADO EN JKANIME",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentBright,
                    letterSpacing = 1.4.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = slide.title,
                style = MaterialTheme.typography.displayMedium,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 48.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                slide.type.takeIf { it.isNotBlank() }?.let { MetaChip(it, accent = true) }
                slide.status.takeIf { it.isNotBlank() }?.let { MetaChip(it) }
                slide.latestEpisodeLabel?.let { MetaChip(it) }
                MetaChip("HD")
            }
            if (slide.synopsis.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = slide.synopsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp,
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppButton(
                    text = "Reproducir",
                    onClick = { onPlay(slide) },
                    icon = Icons.Rounded.PlayArrow,
                    modifier = Modifier
                        .focusRequester(firstFocus)
                        .onFocusChanged {
                            if (it.isFocused) onHeroFocused()
                        },
                    scrollOnFocus = false,
                )
                AppButton(
                    text = "Ver detalles",
                    onClick = { onOpenAnime(slide.toDetailSummary()) },
                    icon = Icons.Rounded.Info,
                    primary = false,
                    modifier = Modifier.onFocusChanged {
                        if (it.isFocused) onHeroFocused()
                    },
                    scrollOnFocus = false,
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 38.dp, bottom = 34.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = "%02d".format(index + 1) + "  /  " + "%02d".format(slides.size),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                slides.forEachIndexed { i, _ ->
                    Box(
                        Modifier
                            .size(width = if (i == index) 18.dp else 5.dp, height = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (i == index) Accent else Color.White.copy(alpha = 0.34f)),
                    )
                }
            }
        }
    }
}

private val HeroScrim = Brush.horizontalGradient(
    0f to Ink,
    0.45f to Ink.copy(alpha = 0.55f),
    1f to Color.Transparent,
)
private val HeroBottomFade = Brush.verticalGradient(listOf(Color.Transparent, Ink))

@Composable
private fun RailBlock(
    title: String,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(Modifier.padding(bottom = 30.dp)) {
        SectionHeader(title, subtitle, onSeeAll)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

private fun HeroSlide.toDetailSummary(): AnimeSummary = AnimeSummary(
    title = title,
    url = url,
    slug = slug,
    poster = backdrop,
    wideImage = backdrop,
    type = type,
    status = status,
    episodeLabel = latestEpisodeLabel,
    synopsis = synopsis,
)

private fun HeroSlide.toPlaybackSummary(): AnimeSummary = toDetailSummary().copy(
    url = latestEpisodeUrl ?: url,
)

private fun AnimeSummary.toEpisode(): Episode = Episode(
    number = episodeLabel?.filter(Char::isDigit)?.toIntOrNull() ?: 1,
    title = this.title,
    url = this.url,
    thumbnail = wideImage ?: poster,
)
