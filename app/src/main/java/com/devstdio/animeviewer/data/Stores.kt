package com.devstdio.animeviewer.data

import android.content.Context
import com.devstdio.animeviewer.data.model.AnimeDetail
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.data.model.DirectoryPage
import com.devstdio.animeviewer.data.model.HomeFeed
import com.devstdio.animeviewer.data.model.WatchProgress
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("animeviewer_settings", Context.MODE_PRIVATE)

    private val _baseUrl = MutableStateFlow(
        prefs.getString("base_url", DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL,
    )
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    private val _recentSearches = MutableStateFlow(
        prefs.getString("recent_searches", "")
            ?.split('\n')
            ?.filter { it.isNotBlank() }
            .orEmpty(),
    )
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    fun setBaseUrl(value: String) {
        val clean = value.trim().trimEnd('/').ifBlank { DEFAULT_BASE_URL }
        prefs.edit().putString("base_url", clean).apply()
        _baseUrl.value = clean
    }

    fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val updated = (listOf(clean) + _recentSearches.value.filterNot { it.equals(clean, true) })
            .take(8)
        prefs.edit().putString("recent_searches", updated.joinToString("\n")).apply()
        _recentSearches.value = updated
    }

    fun clearRecentSearches() {
        prefs.edit().remove("recent_searches").apply()
        _recentSearches.value = emptyList()
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://jkanime.net"
    }
}

class ProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("animeviewer_progress", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _items = MutableStateFlow(read())
    val items: StateFlow<List<WatchProgress>> = _items.asStateFlow()

    private val _watched = MutableStateFlow(
        prefs.getStringSet("watched", emptySet())?.toSet().orEmpty(),
    )
    val watched: StateFlow<Set<String>> = _watched.asStateFlow()

    private fun read(): List<WatchProgress> {
        val raw = prefs.getString("progress", null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(WatchProgress.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    fun save(progress: WatchProgress) {
        if (progress.durationMs <= 0L) return
        val updated = (listOf(progress) + _items.value.filterNot { it.episodeUrl == progress.episodeUrl })
            .sortedByDescending { it.updatedAt }
            .take(30)
        prefs.edit()
            .putString("progress", json.encodeToString(ListSerializer(WatchProgress.serializer()), updated))
            .apply()
        _items.value = updated
    }

    fun find(episodeUrl: String): WatchProgress? = _items.value.firstOrNull { it.episodeUrl == episodeUrl }

    fun remove(episodeUrl: String) {
        val updated = _items.value.filterNot { it.episodeUrl == episodeUrl }
        prefs.edit()
            .putString("progress", json.encodeToString(ListSerializer(WatchProgress.serializer()), updated))
            .apply()
        _items.value = updated
    }

    fun setWatched(episodeUrl: String, watched: Boolean) {
        val updated = if (watched) {
            _watched.value + episodeUrl
        } else {
            _watched.value - episodeUrl
        }
        prefs.edit().putStringSet("watched", updated).apply()
        _watched.value = updated
    }

    fun clear() {
        prefs.edit().remove("progress").apply()
        _items.value = emptyList()
    }
}

class FavoritesStore(context: Context) {
    private val prefs = context.getSharedPreferences("animeviewer_favorites", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _items = MutableStateFlow(read())
    val items: StateFlow<List<AnimeSummary>> = _items.asStateFlow()

    private fun read(): List<AnimeSummary> {
        val raw = prefs.getString("items", null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(AnimeSummary.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    fun toggle(summary: AnimeSummary) {
        val exists = _items.value.any { it.url == summary.url }
        val updated = if (exists) {
            _items.value.filterNot { it.url == summary.url }
        } else {
            listOf(summary.copy()) + _items.value.filterNot { it.url == summary.url }
        }
        persist(updated)
    }

    fun remove(url: String) {
        persist(_items.value.filterNot { it.url == url })
    }

    fun isFavorite(url: String): Boolean = _items.value.any { it.url == url }

    private fun persist(items: List<AnimeSummary>) {
        prefs.edit()
            .putString("items", json.encodeToString(ListSerializer(AnimeSummary.serializer()), items))
            .apply()
        _items.value = items
    }
}

@Serializable
private data class CatalogArchive(
    val app: String = "AnimeViewer",
    val schema: Int = 1,
    val generatedAt: String,
    val source: String,
    val home: HomeFeed? = null,
    val directory: DirectoryPage? = null,
    val lastDetail: AnimeDetail? = null,
)

class JsonStore(context: Context) {
    private val root = File(context.filesDir, "catalog").apply { mkdirs() }
    private val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val _lastExportPath = MutableStateFlow<String?>(null)
    val lastExportPath: StateFlow<String?> = _lastExportPath.asStateFlow()

    fun write(name: String, value: String) {
        runCatching {
            File(root, "$name.json").writeText(value)
        }
    }

    fun writeHome(feed: HomeFeed) {
        write("home", json.encodeToString(HomeFeed.serializer(), feed))
    }

    fun writeDirectory(page: DirectoryPage) {
        write("directory-page-${page.page}", json.encodeToString(DirectoryPage.serializer(), page))
    }

    fun writeDetail(detail: AnimeDetail) {
        write("detail-${detail.provider}-${detail.slug}", json.encodeToString(AnimeDetail.serializer(), detail))
    }

    fun readHome(): HomeFeed? = read("home") {
        json.decodeFromString(HomeFeed.serializer(), it)
    }

    fun readDirectory(page: Int): DirectoryPage? = read("directory-page-$page") {
        json.decodeFromString(DirectoryPage.serializer(), it)
    }

    fun readDetail(provider: String, slug: String): AnimeDetail? = read("detail-$provider-$slug") {
        json.decodeFromString(AnimeDetail.serializer(), it)
    }

    fun export(
        source: String,
        home: HomeFeed?,
        directory: DirectoryPage?,
        detail: AnimeDetail?,
    ): File? = runCatching {
        val archive = CatalogArchive(
            generatedAt = java.time.OffsetDateTime.now().toString(),
            source = source,
            home = home,
            directory = directory,
            lastDetail = detail,
        )
        val file = File(exportDir, "animeviewer-catalog.json")
        file.writeText(json.encodeToString(CatalogArchive.serializer(), archive))
        _lastExportPath.value = file.absolutePath
        file
    }.getOrNull()

    fun cacheSizeBytes(): Long = root.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun clear() {
        root.deleteRecursively()
        root.mkdirs()
    }

    private fun <T> read(name: String, parser: (String) -> T): T? = runCatching {
        val file = File(root, "$name.json")
        if (!file.exists()) return null
        parser(file.readText())
    }.getOrNull()
}
