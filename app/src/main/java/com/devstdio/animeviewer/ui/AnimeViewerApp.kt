@file:OptIn(
    androidx.tv.material3.ExperimentalTvMaterial3Api::class,
    androidx.tv.foundation.ExperimentalTvFoundationApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
)

package com.devstdio.animeviewer.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.devstdio.animeviewer.data.model.AnimeDetail
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.data.model.DirectoryFilters
import com.devstdio.animeviewer.data.model.Episode
import com.devstdio.animeviewer.data.model.RelatedAnime
import com.devstdio.animeviewer.data.model.SearchResult
import com.devstdio.animeviewer.data.model.WatchProgress
import com.devstdio.animeviewer.ui.components.AppBackground
import com.devstdio.animeviewer.ui.components.RootTab
import com.devstdio.animeviewer.ui.components.TopNavBar
import com.devstdio.animeviewer.ui.screens.DetailScreen
import com.devstdio.animeviewer.ui.screens.DirectoryScreen
import com.devstdio.animeviewer.ui.screens.HomeScreen
import com.devstdio.animeviewer.ui.screens.JsonScreen
import com.devstdio.animeviewer.ui.screens.LibraryScreen
import com.devstdio.animeviewer.ui.screens.PlayRequest
import com.devstdio.animeviewer.ui.screens.PlayerScreen
import com.devstdio.animeviewer.ui.screens.ScheduleScreen
import com.devstdio.animeviewer.ui.screens.SearchScreen
import com.devstdio.animeviewer.ui.screens.SettingsScreen

sealed interface Screen {
    data object Home : Screen
    data object Directory : Screen
    data object Schedule : Screen
    data object Search : Screen
    data object Library : Screen
    data object Settings : Screen
    data object Json : Screen
    data class Detail(val summary: AnimeSummary) : Screen
    data class Player(val request: PlayRequest) : Screen
}

@Composable
fun AnimeViewerApp(
    initialEpisodeUrl: String? = null,
    initialAnimeUrl: String? = null,
    initialAnimeTitle: String? = null,
    initialProvider: String? = null,
    initialScreen: String? = null,
    viewModel: AppViewModel = viewModel(),
) {
    val context = LocalContext.current
    val home by viewModel.home.collectAsStateWithLifecycle()
    val directory by viewModel.directory.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val detailExtras by viewModel.detailExtras.collectAsStateWithLifecycle()
    val alternatives by viewModel.alternatives.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val schedule by viewModel.schedule.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val watched by viewModel.watched.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val baseUrl by viewModel.baseUrl.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val exportPath by viewModel.exportPath.collectAsStateWithLifecycle()

    val startScreen: Screen = remember(initialEpisodeUrl, initialAnimeUrl, initialScreen) {
        val initialSummary = initialAnimeUrl?.takeIf { it.isNotBlank() }?.let { url ->
            AnimeSummary(
                title = initialAnimeTitle?.takeIf { it.isNotBlank() } ?: "Anime",
                url = url,
                slug = url.trimEnd('/').substringAfterLast('/'),
                provider = initialProvider ?: "animeflv",
            )
        }
        when {
            !initialEpisodeUrl.isNullOrBlank() -> Screen.Player(
                PlayRequest(
                    animeTitle = "Prueba de reproducción",
                    animeUrl = initialEpisodeUrl,
                    episode = Episode(
                        number = 1,
                        title = "Episodio de prueba",
                        url = initialEpisodeUrl,
                    ),
                    poster = null,
                ),
            )
            initialSummary != null -> Screen.Detail(initialSummary)
            initialScreen == "library" -> Screen.Library
            initialScreen == "directory" -> Screen.Directory
            initialScreen == "search" -> Screen.Search
            initialScreen == "schedule" -> Screen.Schedule
            else -> Screen.Home
        }
    }
    val backStack = remember(startScreen) {
        mutableStateListOf<Screen>().apply {
            add(Screen.Home)
            if (startScreen != Screen.Home) add(startScreen)
        }
    }
    val current = backStack.lastOrNull() ?: Screen.Home
    val holder = rememberSaveableStateHolder()
    val rootFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var cacheSize by remember { mutableStateOf(viewModel.cacheSizeLabel()) }
    var homeScrolled by remember { mutableStateOf(false) }
    val activity = context as? com.devstdio.animeviewer.MainActivity

    LaunchedEffect(initialEpisodeUrl, initialAnimeUrl) {
        when {
            !initialEpisodeUrl.isNullOrBlank() -> viewModel.preparePlayback(initialEpisodeUrl)
            !initialAnimeUrl.isNullOrBlank() -> {
                (startScreen as? Screen.Detail)?.let { viewModel.openDetail(it.summary) }
            }
        }
    }

    LaunchedEffect(current) {
        if (current is Screen.Settings) cacheSize = viewModel.cacheSizeLabel()
    }

    fun goRoot(screen: Screen) {
        backStack.clear()
        backStack.add(Screen.Home)
        if (screen != Screen.Home) backStack.add(screen)
    }

    fun openDetail(summary: AnimeSummary) {
        backStack.add(Screen.Detail(summary))
        viewModel.openDetail(summary)
    }

    fun play(request: PlayRequest) {
        backStack.add(Screen.Player(request))
        viewModel.preparePlayback(request.episode.url)
    }

    fun playSummary(summary: AnimeSummary) {
        val episode = Episode(
            number = summary.episodeLabel?.filter(Char::isDigit)?.toIntOrNull() ?: 1,
            title = summary.title,
            url = summary.url,
            thumbnail = summary.wideImage ?: summary.poster,
        )
        play(
            PlayRequest(
                animeTitle = summary.title,
                animeUrl = summary.url,
                episode = episode,
                poster = summary.poster,
                episodes = listOf(episode),
            ),
        )
    }

    fun playProgress(item: WatchProgress) {
        val episode = Episode(
            number = item.episodeNumber,
            title = "${item.animeTitle} - ${item.episodeNumber}",
            url = item.episodeUrl,
            thumbnail = item.thumbnail ?: item.poster,
        )
        play(
            PlayRequest(
                animeTitle = item.animeTitle,
                animeUrl = item.animeUrl,
                episode = episode,
                poster = item.poster,
                episodes = listOf(episode),
            ),
        )
    }

    fun openRelated(related: RelatedAnime) {
        openDetail(
            AnimeSummary(
                title = related.title,
                url = related.url,
                slug = related.url.trimEnd('/').substringAfterLast('/'),
                type = related.type,
            ),
        )
    }

    fun goBack() {
        if (backStack.size <= 1) return
        val removed = backStack.removeAt(backStack.lastIndex)
        if (removed is Screen.Player) viewModel.resetPlayback()
        if (removed is Screen.Detail) {
            (backStack.lastOrNull() as? Screen.Detail)?.let { previous ->
                viewModel.openDetail(previous.summary)
            }
        }
    }

    BackHandler(enabled = backStack.size > 1) { goBack() }

    // Botón de búsqueda del control remoto: abre Buscar (salvo durante la reproducción).
    val currentScreen by androidx.compose.runtime.rememberUpdatedState(current)
    androidx.compose.runtime.DisposableEffect(activity) {
        activity?.onSearchKey = {
            if (currentScreen !is Screen.Player) goRoot(Screen.Search)
        }
        onDispose { activity?.onSearchKey = null }
    }

    // Búsqueda que llega del asistente / búsqueda global de la TV.
    val externalQuery = activity?.externalQuery?.value
    LaunchedEffect(externalQuery) {
        if (!externalQuery.isNullOrBlank()) {
            viewModel.search(externalQuery)
            goRoot(Screen.Search)
            activity.externalQuery.value = null
        }
    }

    AppBackground {
        Box(Modifier.fillMaxSize()) {
            holder.SaveableStateProvider(key = screenKey(current)) {
                Box(Modifier.fillMaxSize()) {
                    when (current) {
                        Screen.Home -> HomeScreen(
                            state = home,
                            progress = progress,
                            watched = watched,
                            onRetry = { viewModel.loadHome(force = true) },
                            onOpenAnime = ::openDetail,
                            onPlayEpisode = ::playSummary,
                            onPlayContinue = ::playProgress,
                            onRemoveContinue = viewModel::removeProgress,
                            onSeeAll = { kind ->
                                val filters = when (kind) {
                                    "top" -> DirectoryFilters(sort = "popularidad")
                                    "donghuas" -> DirectoryFilters(category = "donghua")
                                    "ovas" -> DirectoryFilters(type = "ovas")
                                    "latest" -> DirectoryFilters(status = "emision")
                                    else -> DirectoryFilters()
                                }
                                viewModel.loadDirectory(filters)
                                goRoot(Screen.Directory)
                            },
                            focusRequester = rootFocus,
                            onScrolledChange = { homeScrolled = it },
                        )
                        Screen.Directory -> DirectoryScreen(
                            state = directory,
                            onFiltersChange = { filters -> viewModel.loadDirectory(filters) },
                            onLoadMore = { viewModel.loadDirectory(directory.filters, reset = false) },
                            onOpenAnime = ::openDetail,
                            onRetry = { viewModel.loadDirectory(directory.filters) },
                            focusRequester = rootFocus,
                        )
                        Screen.Schedule -> ScheduleScreen(
                            state = schedule,
                            onRetry = { viewModel.loadSchedule(force = true) },
                            onOpenAnime = ::openDetail,
                            focusRequester = rootFocus,
                        )
                        Screen.Search -> SearchScreen(
                            state = search,
                            recentSearches = recentSearches,
                            onSearch = viewModel::search,
                            onOpenAnime = ::openDetail,
                            onRetry = {
                                (search as? LoadState.Success<SearchResult>)?.data?.query
                                    ?.let(viewModel::search)
                            },
                            onClearHistory = viewModel::clearRecentSearches,
                            focusRequester = rootFocus,
                        )
                        Screen.Library -> LibraryScreen(
                            favorites = favorites,
                            onOpenAnime = ::openDetail,
                            onRemove = viewModel::removeFavorite,
                            onExplore = {
                                goRoot(Screen.Directory)
                                viewModel.loadDirectory(DirectoryFilters())
                            },
                            focusRequester = rootFocus,
                        )
                        Screen.Settings -> SettingsScreen(
                            baseUrl = baseUrl,
                            cacheSize = cacheSize,
                            exportPath = exportPath,
                            onBack = ::goBack,
                            onBaseUrlChange = { value ->
                                viewModel.updateBaseUrl(value)
                                cacheSize = viewModel.cacheSizeLabel()
                                goRoot(Screen.Home)
                                Toast.makeText(context, "Fuente actualizada", Toast.LENGTH_SHORT).show()
                            },
                            onExport = {
                                viewModel.exportJson()
                                Toast.makeText(context, "Catálogo exportado a JSON", Toast.LENGTH_SHORT).show()
                            },
                            onClearCache = {
                                viewModel.clearCache()
                                cacheSize = viewModel.cacheSizeLabel()
                                Toast.makeText(context, "Caché eliminada", Toast.LENGTH_SHORT).show()
                            },
                            onOpenJson = {
                                viewModel.exportJson()
                                backStack.add(Screen.Json)
                            },
                            onClearHistory = viewModel::clearRecentSearches,
                        )
                        Screen.Json -> JsonScreen(
                            exportPath = exportPath,
                            onBack = ::goBack,
                            onExport = {
                                viewModel.exportJson()
                                Toast.makeText(context, "JSON actualizado", Toast.LENGTH_SHORT).show()
                            },
                        )
                        is Screen.Detail -> DetailScreen(
                            state = detail,
                            extras = detailExtras,
                            progress = progress,
                            watched = watched,
                            alternatives = alternatives,
                            onBack = ::goBack,
                            onRetry = { viewModel.openDetail(current.summary, force = true) },
                            onPlay = { anime, episode, episodes ->
                                play(
                                    PlayRequest(
                                        animeTitle = anime.title,
                                        animeUrl = anime.url,
                                        episode = episode,
                                        poster = anime.poster,
                                        episodes = episodes,
                                    ),
                                )
                            },
                            onLoadMore = viewModel::loadMoreEpisodes,
                            onRelated = ::openRelated,
                            onOpenAlternative = ::openDetail,
                            onTrailer = { id ->
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://www.youtube.com/watch?v=$id"),
                                        ),
                                    )
                                }
                            },
                            onToggleWatched = viewModel::setWatched,
                            isFavorite = favorites.any { it.url == current.summary.url },
                            onToggleFavorite = {
                                val loaded = (detail as? LoadState.Success<AnimeDetail>)?.data
                                viewModel.toggleFavorite(
                                    AnimeSummary(
                                        title = loaded?.title ?: current.summary.title,
                                        url = current.summary.url,
                                        slug = current.summary.slug,
                                        poster = loaded?.poster ?: current.summary.poster,
                                        wideImage = loaded?.wideImage ?: current.summary.wideImage,
                                        type = loaded?.type ?: current.summary.type,
                                        status = loaded?.status ?: current.summary.status,
                                        provider = loaded?.provider ?: current.summary.provider,
                                    ),
                                )
                            },
                        )
                        is Screen.Player -> PlayerScreen(
                            request = current.request,
                            playbackState = playback,
                            savedProgress = progress.firstOrNull {
                                it.episodeUrl == current.request.episode.url
                            },
                            watched = current.request.episode.url in watched,
                            onBack = ::goBack,
                            onRetry = {
                                viewModel.preparePlayback(current.request.episode.url, force = true)
                            },
                            onNext = { next ->
                                if (backStack.isNotEmpty()) {
                                    backStack[backStack.lastIndex] = Screen.Player(
                                        current.request.copy(episode = next),
                                    )
                                }
                                viewModel.preparePlayback(next.url)
                            },
                            onSaveProgress = viewModel::saveProgress,
                            onToggleWatched = {
                                val url = current.request.episode.url
                                viewModel.setWatched(url, url !in watched)
                            },
                        )
                    }
                }
            }

            // En Inicio la barra se oculta al bajar: si no, el contenido se monta debajo de ella.
            val navVisible = (current is Screen.Home && !homeScrolled) || current is Screen.Directory ||
                current is Screen.Schedule || current is Screen.Search || current is Screen.Library
            if (navVisible) {
                val selected = when (current) {
                    Screen.Home -> RootTab.Home
                    Screen.Directory -> RootTab.Directory
                    Screen.Schedule -> RootTab.Schedule
                    Screen.Search -> RootTab.Search
                    Screen.Library -> RootTab.Library
                    else -> null
                }
                TopNavBar(
                    selected = selected,
                    onTab = { tab ->
                        when (tab) {
                            RootTab.Home -> goRoot(Screen.Home)
                            RootTab.Directory -> {
                                if (directory.items.isEmpty() && !directory.loading) {
                                    viewModel.loadDirectory(directory.filters)
                                }
                                goRoot(Screen.Directory)
                            }
                            RootTab.Schedule -> {
                                viewModel.loadSchedule()
                                goRoot(Screen.Schedule)
                            }
                            RootTab.Search -> goRoot(Screen.Search)
                            RootTab.Library -> goRoot(Screen.Library)
                        }
                    },
                    onSettings = {
                        cacheSize = viewModel.cacheSizeLabel()
                        backStack.add(Screen.Settings)
                    },
                    onNavigateDown = {
                        runCatching { rootFocus.requestFocus() }
                    },
                )
            }
        }
    }
}

private fun screenKey(screen: Screen): String = when (screen) {
    Screen.Home -> "home"
    Screen.Directory -> "directory"
    Screen.Schedule -> "schedule"
    Screen.Search -> "search"
    Screen.Library -> "library"
    Screen.Settings -> "settings"
    Screen.Json -> "json"
    is Screen.Detail -> "detail-${screen.summary.provider}-${screen.summary.slug}"
    is Screen.Player -> "player-${screen.request.episode.url}"
}
