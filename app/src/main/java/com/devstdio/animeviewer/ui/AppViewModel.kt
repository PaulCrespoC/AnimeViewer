package com.devstdio.animeviewer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devstdio.animeviewer.data.AnimeRepository
import com.devstdio.animeviewer.data.model.AnimeDetail
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.data.model.DirectoryFilters
import com.devstdio.animeviewer.data.model.DirectoryPage
import com.devstdio.animeviewer.data.model.HomeFeed
import com.devstdio.animeviewer.data.model.PlaybackInfo
import com.devstdio.animeviewer.data.model.ScheduleFeed
import com.devstdio.animeviewer.data.model.SearchResult
import com.devstdio.animeviewer.data.model.WatchProgress
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jsoup.HttpStatusException

sealed interface LoadState<out T> {
    data object Idle : LoadState<Nothing>
    data object Loading : LoadState<Nothing>
    data class Success<T>(val data: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}

data class DirectoryUiState(
    val filters: DirectoryFilters = DirectoryFilters(),
    val items: List<AnimeSummary> = emptyList(),
    val page: Int = 0,
    val total: Int = 0,
    val hasNext: Boolean = false,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
)

data class ScheduleUiState(
    val loading: Boolean = false,
    val feed: ScheduleFeed? = null,
    val error: String? = null,
)

data class AppSettings(
    val baseUrl: String,
    val recentSearches: List<String>,
    val exportPath: String?,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AnimeRepository(application)

    private val _home = MutableStateFlow<LoadState<HomeFeed>>(LoadState.Idle)
    val home: StateFlow<LoadState<HomeFeed>> = _home.asStateFlow()

    private val _directory = MutableStateFlow(DirectoryUiState())
    val directory: StateFlow<DirectoryUiState> = _directory.asStateFlow()

    private val _search = MutableStateFlow<LoadState<SearchResult>>(LoadState.Idle)
    val search: StateFlow<LoadState<SearchResult>> = _search.asStateFlow()

    private val _detail = MutableStateFlow<LoadState<AnimeDetail>>(LoadState.Idle)
    val detail: StateFlow<LoadState<AnimeDetail>> = _detail.asStateFlow()

    private val _detailExtras = MutableStateFlow(DetailExtras())
    val detailExtras: StateFlow<DetailExtras> = _detailExtras.asStateFlow()

    private val _alternatives = MutableStateFlow<List<AnimeSummary>>(emptyList())
    val alternatives: StateFlow<List<AnimeSummary>> = _alternatives.asStateFlow()

    private val _playback = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    val playback: StateFlow<PlaybackState> = _playback.asStateFlow()

    private val _schedule = MutableStateFlow(ScheduleUiState())
    val schedule: StateFlow<ScheduleUiState> = _schedule.asStateFlow()

    val progress: StateFlow<List<WatchProgress>> = repository.progress.items
    val watched: StateFlow<Set<String>> = repository.progress.watched
    val favorites: StateFlow<List<AnimeSummary>> = repository.favorites.items
    val baseUrl: StateFlow<String> = repository.settings.baseUrl
    val recentSearches: StateFlow<List<String>> = repository.settings.recentSearches
    val exportPath: StateFlow<String?> = repository.jsonStore.lastExportPath

    private var homeJob: Job? = null
    private var directoryJob: Job? = null
    private var searchJob: Job? = null
    private var detailJob: Job? = null
    private var playbackJob: Job? = null
    private var scheduleJob: Job? = null
    private var lastDetail: AnimeDetail? = null
    private var lastDirectory: DirectoryPage? = null

    init {
        loadHome()
        loadSchedule()
    }

    fun loadHome(force: Boolean = false) {
        if (!force && _home.value is LoadState.Success) return
        val cached = if (_home.value !is LoadState.Success) repository.cachedHome() else null
        if (cached != null) _home.value = LoadState.Success(cached)
        val hasData = _home.value is LoadState.Success
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            if (!hasData) _home.value = LoadState.Loading
            runCatching { repository.home(force) }
                .onSuccess { feed ->
                    if (feed.hero.isNotEmpty()) {
                        val previousTop = _home.value.dataOrNull()?.topAnimes.orEmpty()
                        val merged = if (feed.topAnimes.isEmpty() && previousTop.isNotEmpty()) {
                            feed.copy(topAnimes = previousTop)
                        } else {
                            feed
                        }
                        _home.value = LoadState.Success(merged)
                        repository.exportSnapshot(merged, lastDirectory, lastDetail)
                        viewModelScope.launch {
                            val top = runCatching { repository.top() }.getOrDefault(emptyList())
                            if (top.isNotEmpty()) {
                                val current = _home.value.dataOrNull()
                                if (current != null) {
                                    _home.value = LoadState.Success(current.copy(topAnimes = top))
                                    repository.jsonStore.writeHome(current.copy(topAnimes = top))
                                }
                            }
                        }
                    } else if (!hasData) {
                        _home.value = LoadState.Error("El catálogo llegó vacío. Reintenta.")
                    }
                }
                .onFailure {
                    if (!hasData) _home.value = LoadState.Error(readableError(it))
                }
        }
    }

    fun loadDirectory(
        filters: DirectoryFilters = _directory.value.filters,
        reset: Boolean = true,
    ) {
        directoryJob?.cancel()
        directoryJob = viewModelScope.launch {
            val current = _directory.value
            _directory.value = if (reset) {
                DirectoryUiState(filters = filters, loading = true)
            } else {
                current.copy(loadingMore = true, error = null)
            }
            val page = if (reset) 1 else current.page + 1
            runCatching { repository.directory(filters, page) }
                .onSuccess { result ->
                    val items = if (reset) result.items else current.items + result.items
                    lastDirectory = result.copy(items = items)
                    _directory.value = DirectoryUiState(
                        filters = filters,
                        items = items.distinctBy { it.url },
                        page = page,
                        total = result.total,
                        hasNext = result.hasNext,
                        loading = false,
                        loadingMore = false,
                    )
                    repository.exportSnapshot(_home.value.dataOrNull(), lastDirectory, lastDetail)
                }
                .onFailure { error ->
                    _directory.value = if (reset) {
                        DirectoryUiState(filters = filters, error = readableError(error))
                    } else {
                        current.copy(loadingMore = false, error = readableError(error))
                    }
                }
        }
    }

    fun search(query: String) {
        searchJob?.cancel()
        if (query.trim().isBlank()) {
            _search.value = LoadState.Idle
            return
        }
        searchJob = viewModelScope.launch {
            _search.value = LoadState.Loading
            runCatching { repository.search(query) }
                .onSuccess {
                    _search.value = LoadState.Success(it)
                    repository.settings.addRecentSearch(query)
                }
                .onFailure { _search.value = LoadState.Error(readableError(it)) }
        }
    }

    fun openDetail(summary: AnimeSummary, force: Boolean = false) {
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            val cached = if (!force) repository.cachedDetail(summary) else null
            if (cached != null) {
                _detail.value = LoadState.Success(cached)
            } else {
                _detail.value = LoadState.Loading
            }
            _detailExtras.value = DetailExtras()
            _alternatives.value = emptyList()
            val hasData = cached != null
            runCatching { repository.detail(summary, force) }
                .onSuccess { anime ->
                    lastDetail = anime
                    _detail.value = LoadState.Success(anime)
                    repository.exportSnapshot(_home.value.dataOrNull(), lastDirectory, anime)
                    viewModelScope.launch {
                        val found = runCatching { repository.alternatives(anime) }.getOrDefault(emptyList())
                        if (_detail.value.dataOrNull()?.url == anime.url) {
                            _alternatives.value = found
                        }
                    }
                }
                .onFailure {
                    if (!hasData) _detail.value = LoadState.Error(readableError(it))
                }
        }
    }

    fun loadMoreEpisodes() {
        val anime = _detail.value.dataOrNull() ?: return
        if (!anime.hasMoreEpisodes || _detailExtras.value.loadingMore) return
        viewModelScope.launch {
            _detailExtras.value = _detailExtras.value.copy(loadingMore = true, error = null)
            runCatching { repository.episodes(anime, anime.episodesPage + 1) }
                .onSuccess { updated ->
                    lastDetail = updated
                    _detail.value = LoadState.Success(updated)
                    _detailExtras.value = _detailExtras.value.copy(loadingMore = false)
                }
                .onFailure {
                    _detailExtras.value = _detailExtras.value.copy(
                        loadingMore = false,
                        error = readableError(it),
                    )
                }
        }
    }

    fun preparePlayback(episodeUrl: String, force: Boolean = false) {
        val current = _playback.value
        if (!force && current is PlaybackState.Ready && current.episodeUrl == episodeUrl) return
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            _playback.value = PlaybackState.Loading(episodeUrl)
            runCatching { repository.playback(episodeUrl) }
                .onSuccess {
                    _playback.value = PlaybackState.Ready(episodeUrl, it)
                }
                .onFailure {
                    android.util.Log.e("AnimeViewer", "playback failed", it)
                    _playback.value = PlaybackState.Error(episodeUrl, readableError(it))
                }
        }
    }

    fun resetPlayback() {
        playbackJob?.cancel()
        _playback.value = PlaybackState.Idle
    }

    fun loadSchedule(force: Boolean = false) {
        if (!force && _schedule.value.feed != null) return
        scheduleJob?.cancel()
        scheduleJob = viewModelScope.launch {
            _schedule.value = _schedule.value.copy(loading = true, error = null)
            runCatching { repository.schedule() }
                .onSuccess { _schedule.value = ScheduleUiState(feed = it) }
                .onFailure { _schedule.value = ScheduleUiState(error = readableError(it)) }
        }
    }

    fun saveProgress(progress: WatchProgress) {
        repository.progress.save(progress)
        if (progress.durationMs > 0L &&
            progress.positionMs >= (progress.durationMs * 0.9f).toLong()
        ) {
            repository.progress.setWatched(progress.episodeUrl, true)
        }
    }

    fun setWatched(episodeUrl: String, watched: Boolean) {
        repository.progress.setWatched(episodeUrl, watched)
    }

    fun toggleFavorite(summary: AnimeSummary) {
        repository.favorites.toggle(summary)
    }

    fun removeFavorite(url: String) {
        repository.favorites.remove(url)
    }

    fun progressFor(episodeUrl: String): WatchProgress? = repository.progress.find(episodeUrl)

    fun removeProgress(episodeUrl: String) = repository.progress.remove(episodeUrl)

    fun clearRecentSearches() = repository.settings.clearRecentSearches()

    fun updateBaseUrl(value: String) {
        repository.setBaseUrl(value)
        _home.value = LoadState.Idle
        _directory.value = DirectoryUiState()
        _search.value = LoadState.Idle
        _detail.value = LoadState.Idle
        _playback.value = PlaybackState.Idle
        loadHome(force = true)
        loadSchedule(force = true)
    }

    fun clearCache() {
        repository.clearCache()
        _home.value = LoadState.Idle
        _directory.value = DirectoryUiState()
        loadHome(force = true)
    }

    fun exportJson() {
        repository.exportSnapshot(_home.value.dataOrNull(), lastDirectory, lastDetail)
    }

    fun cacheSizeLabel(): String {
        val bytes = repository.jsonStore.cacheSizeBytes()
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> String.format("%.1f MB", bytes / (1024f * 1024f))
        }
    }

    private fun readableError(error: Throwable): String = when (error) {
        is UnknownHostException -> "Sin conexión. Revisa la red de tu TV."
        is SocketTimeoutException -> "La web tardó demasiado en responder."
        is HttpStatusException -> "La web respondió con error ${error.statusCode}."
        is IOException -> error.message?.takeIf { it.isNotBlank() }
            ?: "No se pudo cargar el contenido."
        else -> error.message?.takeIf { it.isNotBlank() } ?: "Algo salió mal."
    }
}

data class DetailExtras(
    val loadingMore: Boolean = false,
    val error: String? = null,
)

sealed interface PlaybackState {
    data object Idle : PlaybackState
    data class Loading(val episodeUrl: String) : PlaybackState
    data class Ready(val episodeUrl: String, val info: PlaybackInfo) : PlaybackState
    data class Error(val episodeUrl: String, val message: String) : PlaybackState
}

@Suppress("UNCHECKED_CAST")
fun <T> LoadState<T>.dataOrNull(): T? = (this as? LoadState.Success<T>)?.data
