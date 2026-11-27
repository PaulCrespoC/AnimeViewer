package com.devstdio.animeviewer.data

import android.content.Context
import com.devstdio.animeviewer.data.model.AnimeDetail
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.data.model.DirectoryFilters
import com.devstdio.animeviewer.data.model.DirectoryPage
import com.devstdio.animeviewer.data.model.HomeFeed
import com.devstdio.animeviewer.data.model.PlaybackInfo
import com.devstdio.animeviewer.data.model.ScheduleFeed
import com.devstdio.animeviewer.data.model.SearchResult
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Fachada de datos de la app. Todo lo que devuelve la web se normaliza a modelos y se guarda
 * como JSON en el almacenamiento interno, de modo que la app puede arrancar sin conexión.
 */
class AnimeRepository(context: Context) {

    private val appContext = context.applicationContext
    private val scraper = JkAnimeScraper()
    private val animeFlv = AnimeFlvScraper()
    val settings = SettingsStore(appContext)
    val progress = ProgressStore(appContext)
    val favorites = FavoritesStore(appContext)
    val jsonStore = JsonStore(appContext)

    private val homeCache = ConcurrentHashMap<String, HomeFeed>()
    private val detailMemory = ConcurrentHashMap<String, AnimeDetail>()
    private val directoryMemory = ConcurrentHashMap<String, DirectoryPage>()
    private val searchMemory = ConcurrentHashMap<String, SearchResult>()
    private val mutex = Mutex()

    init {
        scraper.baseUrl = settings.baseUrl.value
    }

    fun setBaseUrl(url: String) {
        settings.setBaseUrl(url)
        scraper.baseUrl = settings.baseUrl.value
        homeCache.clear()
        detailMemory.clear()
        directoryMemory.clear()
        searchMemory.clear()
    }

    suspend fun home(force: Boolean = false): HomeFeed = mutex.withLock {
        scraper.baseUrl = settings.baseUrl.value
        if (!force) homeCache[settings.baseUrl.value]?.let { return@withLock it }
        val feed = runCatching { scraper.fetchHome(force) }
            .getOrElse { error ->
                jsonStore.readHome() ?: throw error
            }
        if (feed.hero.isNotEmpty()) {
            homeCache[settings.baseUrl.value] = feed
            jsonStore.writeHome(feed)
        }
        feed
    }

    suspend fun directory(filters: DirectoryFilters, page: Int): DirectoryPage {
        scraper.baseUrl = settings.baseUrl.value
        val key = keyOf(filters, page)
        directoryMemory[key]?.let { return it }
        val result = runCatching { scraper.fetchDirectory(filters, page) }
            .getOrElse { error ->
                jsonStore.readDirectory(page) ?: throw error
            }
        directoryMemory[key] = result
        jsonStore.writeDirectory(result)
        return result
    }

    suspend fun search(query: String): SearchResult {
        scraper.baseUrl = settings.baseUrl.value
        val clean = query.trim()
        searchMemory[clean.lowercase()]?.let { return it }
        val results = kotlinx.coroutines.coroutineScope {
            val jk = async {
                runCatching { scraper.search(clean).items }.getOrDefault(emptyList())
            }
            val flv = async {
                runCatching { animeFlv.search(clean) }.getOrDefault(emptyList())
            }
            (jk.await() + flv.await())
                .distinctBy { it.provider to it.url }
                .sortedWith(
                    compareByDescending<AnimeSummary> { relevance(it.title, clean) }
                        .thenBy { it.title.lowercase() },
                )
        }
        val result = SearchResult(clean, results, java.time.OffsetDateTime.now().toString())
        searchMemory[clean.lowercase()] = result
        return result
    }

    suspend fun detail(summary: AnimeSummary, force: Boolean = false): AnimeDetail {
        scraper.baseUrl = settings.baseUrl.value
        if (!force) detailMemory[summary.url]?.let { return it }
        val result = runCatching {
            if (summary.provider == "animeflv") {
                animeFlv.fetchDetail(summary)
            } else {
                var detail = scraper.fetchAnime(summary.url)
                runCatching { scraper.fetchEpisodes(detail, 1) }.getOrElse { detail }
            }
        }.getOrElse { error ->
            jsonStore.readDetail(summary.provider, summary.slug) ?: throw error
        }
        if (result.title.isNotBlank()) {
            detailMemory[summary.url] = result
            jsonStore.writeDetail(result)
        }
        return result
    }

    suspend fun episodes(detail: AnimeDetail, page: Int): AnimeDetail {
        scraper.baseUrl = settings.baseUrl.value
        if (detail.provider == "animeflv") return detail
        val result = scraper.fetchEpisodes(detail, page)
        detailMemory[detail.url] = result
        jsonStore.writeDetail(result)
        return result
    }

    suspend fun alternatives(detail: AnimeDetail): List<AnimeSummary> {
        scraper.baseUrl = settings.baseUrl.value
        val raw = runCatching {
            if (detail.provider == "animeflv") {
                scraper.search(detail.title).items
            } else {
                animeFlv.search(detail.title)
            }
        }.getOrDefault(emptyList())
        return raw
            .map { it to titleSimilarity(detail.title, it.title) }
            .filter { it.second >= 0.62f }
            .sortedByDescending { it.second }
            .take(6)
            .map { it.first }
    }

    suspend fun schedule(): ScheduleFeed {
        scraper.baseUrl = settings.baseUrl.value
        return scraper.fetchSchedule()
    }

    suspend fun top(): List<AnimeSummary> {
        scraper.baseUrl = settings.baseUrl.value
        return scraper.fetchTop()
    }

    suspend fun playback(episodeUrl: String): PlaybackInfo {
        scraper.baseUrl = settings.baseUrl.value
        return if (episodeUrl.contains("animeflv.or.at")) {
            animeFlv.fetchPlayback(episodeUrl)
        } else {
            scraper.fetchPlayback(episodeUrl)
        }
    }

    fun exportSnapshot(
        home: HomeFeed?,
        directory: DirectoryPage?,
        detail: AnimeDetail?,
    ) {
        jsonStore.export(
            source = settings.baseUrl.value,
            home = home,
            directory = directory,
            detail = detail,
        )
    }

    fun cachedHome(): HomeFeed? = jsonStore.readHome()

    fun cachedDetail(summary: AnimeSummary): AnimeDetail? =
        jsonStore.readDetail(summary.provider, summary.slug)

    fun cachedDirectory(page: Int): DirectoryPage? = jsonStore.readDirectory(page)

    fun clearCache() {
        homeCache.clear()
        detailMemory.clear()
        directoryMemory.clear()
        searchMemory.clear()
        jsonStore.clear()
    }

    private fun keyOf(filters: DirectoryFilters, page: Int): String =
        listOf(
            page,
            filters.genre,
            filters.type,
            filters.status,
            filters.letter,
            filters.sort,
            filters.category,
            filters.query,
        ).joinToString("|")

    private fun relevance(title: String, query: String): Float {
        val normalized = normalizeTitle(title)
        val q = normalizeTitle(query)
        if (normalized == q) return 4f
        if (normalized.startsWith(q)) return 3f
        if (normalized.contains(q)) return 2f
        val tokens = q.split(' ').filter { it.length > 2 }
        val hits = tokens.count { normalized.contains(it) }
        return if (tokens.isEmpty()) 0f else hits.toFloat() / tokens.size
    }

    private fun titleSimilarity(a: String, b: String): Float {
        val na = normalizeTitle(a)
        val nb = normalizeTitle(b)
        if (na == nb) return 1f
        if (na.isBlank() || nb.isBlank()) return 0f
        if (na.contains(nb) || nb.contains(na)) return 0.9f
        val ta = na.split(' ').filter { it.length > 1 }.toSet()
        val tb = nb.split(' ').filter { it.length > 1 }.toSet()
        if (ta.isEmpty() || tb.isEmpty()) return 0f
        val inter = ta.intersect(tb).size.toFloat()
        val union = ta.union(tb).size.toFloat()
        val jaccard = inter / union
        val levenshtein = 1f - levenshtein(na, nb).toFloat() /
            maxOf(na.length, nb.length, 1).toFloat()
        return maxOf(jaccard, levenshtein)
    }

    private fun normalizeTitle(value: String): String {
        val withoutAccents = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        return withoutAccents.lowercase()
            .replace(Regex("\\b(2nd|3rd|4th|second|third|fourth) season\\b"), " ")
            .replace(Regex("\\bseason \\d+\\b"), " ")
            .replace(Regex("\\btemporada \\d+\\b"), " ")
            .replace(Regex("\\bpart \\d+\\b"), " ")
            .replace(Regex("\\b(tv|ova|ona|especial|special|pelicula|movie)\\b"), " ")
            .replace(Regex("\\b(19|20)\\d{2}\\b"), " ")
            .replace(Regex("[^a-z0-9]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val current = IntArray(b.length + 1)
            current[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                current[j + 1] = minOf(
                    current[j] + 1,
                    previous[j + 1] + 1,
                    previous[j] + cost,
                )
            }
            previous = current
        }
        return previous[b.length]
    }
}
