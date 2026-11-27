package com.devstdio.animeviewer.data

import android.util.Base64
import com.devstdio.animeviewer.data.model.AnimeDetail
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.data.model.Episode
import com.devstdio.animeviewer.data.model.PlaybackInfo
import com.devstdio.animeviewer.data.model.PlaybackServer
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.parser.Parser

/**
 * Segunda fuente: AnimeFLV (WordPress). Entrega catálogo, episodios y, sobre todo,
 * servidores MP4Upload con MP4 progresivo accesible mediante Range.
 */
class AnimeFlvScraper {

    var baseUrl: String = "https://animeflv.or.at"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val userAgent =
        "Mozilla/5.0 (Linux; Android 12; Smart TV) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"

    suspend fun search(query: String): List<AnimeSummary> = io {
        val clean = query.trim()
        if (clean.isBlank()) return@io emptyList()
        val url = "${baseUrl.trimEnd('/')}/?s=${enc(clean)}"
        val doc = Jsoup.parse(get(url), baseUrl)
        doc.select("#recent-content .search-series-card a.thumbnail-link").mapNotNull { link ->
            val href = absolute(link.attr("href"))
            val img = link.selectFirst("img.anime-image")
            val title = link.selectFirst("h2.entry-title")?.text()?.trim()
                ?: img?.attr("alt")?.trim()
                ?: return@mapNotNull null
            AnimeSummary(
                title = title,
                url = href,
                slug = slugOf(href),
                poster = img?.absUrl("src")?.ifBlank { img.attr("src") },
                wideImage = img?.absUrl("src")?.ifBlank { img.attr("src") },
                type = "Anime",
                provider = "animeflv",
            )
        }.distinctBy { it.url }
    }

    suspend fun fetchDetail(summary: AnimeSummary): AnimeDetail = io {
        val doc = Jsoup.parse(get(summary.url), summary.url)
        val title = doc.selectFirst(".anime-title")?.text()?.trim()
            ?.takeIf { it.isNotBlank() } ?: summary.title
        val poster = doc.selectFirst(".anime-poster img")?.absUrl("src")?.ifBlank {
            doc.selectFirst(".anime-poster img")?.attr("src")
        } ?: summary.poster
        val wideImage = doc.selectFirst(".hero-bg")?.attr("style")
            ?.let { Regex("""url\(["']?(.*?)["']?\)""").find(it)?.groupValues?.getOrNull(1) }
            ?.takeIf { it.startsWith("http") }
            ?: poster
        val synopsis = doc.selectFirst(".anime-synopsis p")?.text()?.trim()
            ?: doc.selectFirst(".anime-synopsis")?.clone()
                ?.also { it.selectFirst("h3")?.remove() }
                ?.text()?.trim().orEmpty()
        val genres = doc.select(".anime-genres .genre-tag").map { it.text().trim() }.filter { it.isNotBlank() }
        val rating = doc.selectFirst(".rating-score")?.text()?.trim()
        val episodes = parseEpisodes(doc, poster)

        AnimeDetail(
            title = title,
            altTitle = null,
            url = summary.url,
            slug = summary.slug,
            synopsis = synopsis,
            poster = poster,
            wideImage = wideImage,
            type = "Anime",
            status = null,
            genres = genres,
            studios = emptyList(),
            demographic = null,
            languages = listOf("Japones Sub. Español"),
            episodeCountLabel = episodes.size.toString(),
            duration = null,
            aired = null,
            quality = "HD",
            rating = rating,
            animeId = null,
            episodes = episodes,
            episodesTotal = episodes.size,
            episodesPage = 1,
            hasMoreEpisodes = false,
            related = emptyList(),
            trailerYoutubeId = null,
            provider = "animeflv",
        )
    }

    private fun parseEpisodes(doc: Document, poster: String?): List<Episode> {
        val raw = doc.selectFirst("script.animeflv-episodes-data")?.data() ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(FlvEpisodeJson.serializer()), raw)
                .mapNotNull { item ->
                    val number = item.number ?: return@mapNotNull null
                    Episode(
                        number = number,
                        title = "Episodio $number",
                        url = item.permalink ?: return@mapNotNull null,
                        thumbnail = poster,
                        airDate = null,
                    )
                }
                .distinctBy { it.number }
                .sortedBy { it.number }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchPlayback(episodeUrl: String): PlaybackInfo = io {
        val pageUrl = absolute(episodeUrl)
        val doc = Jsoup.parse(get(pageUrl), pageUrl)
        val buttons = doc.select(".iframe_code[data-src]")
        val servers = mutableListOf<PlaybackServer>()

        for (button in buttons) {
            val encoded = button.attr("data-src").trim()
            if (encoded.isBlank()) continue
            val rawUrl = runCatching {
                String(Base64.decode(encoded, Base64.DEFAULT)).trim()
            }.getOrNull()?.takeIf { it.startsWith("http") } ?: continue
            val label = button.parent()?.selectFirst(".tooltip-text")?.text()?.trim()
                ?.ifBlank { button.text().trim() }
                ?: "Servidor"
            val lower = rawUrl.lowercase()
            when {
                label.contains("mp4", true) || lower.contains("mp4upload") -> {
                    val mp4 = resolveMp4Upload(rawUrl)
                    if (mp4 != null) {
                        servers += PlaybackServer(
                            name = "MP4Upload",
                            streamUrl = mp4,
                            detail = "MP4 directo · rápido",
                            referer = "https://www.mp4upload.com/",
                        )
                    }
                }
                label.contains("hls", true) || lower.contains("zilla-networks") -> {
                    if (isReachable(rawUrl, "https://player.zilla-networks.com/")) {
                        servers += PlaybackServer(
                            name = "HLS",
                            streamUrl = rawUrl,
                            detail = "HLS",
                            referer = "https://player.zilla-networks.com/",
                        )
                    }
                }
                else -> {
                    servers += PlaybackServer(
                        name = label,
                        externalUrl = rawUrl,
                        detail = "Externo · navegador",
                    )
                }
            }
        }

        val primary = servers.firstOrNull { it.streamUrl?.contains(".mp4", true) == true }
            ?: servers.firstOrNull { it.streamUrl != null }
            ?: throw IOException(
                "AnimeFLV no entregó un reproductor compatible. Usa “Abrir navegador”.",
            )
        val poster = doc.selectFirst("meta[property=og:image]")?.attr("content")
        PlaybackInfo(
            streamUrl = primary.streamUrl.orEmpty(),
            pageUrl = pageUrl,
            referer = primary.referer ?: "${baseUrl.trimEnd('/')}/",
            server = primary.name,
            quality = "HD",
            poster = poster,
            servers = servers.distinctBy { it.name },
        )
    }

    private fun resolveMp4Upload(embedUrl: String): String? = runCatching {
        val html = get(embedUrl, referer = "${baseUrl.trimEnd('/')}/")
        val candidates = Regex("""https?://[^"'\s<>]+\.mp4(?:\?[^"'\s<>]*)?""")
            .findAll(html)
            .map { Parser.unescapeEntities(it.value, false) }
            .filter { url ->
                runCatching {
                    java.net.URI(url).path?.endsWith(".mp4", true) == true
                }.getOrDefault(false)
            }
            .distinct()
            .toList()
        candidates.firstOrNull { url ->
            isReachable(url, "https://www.mp4upload.com/", range = true)
        }
    }.getOrNull()

    private fun isReachable(url: String, referer: String, range: Boolean = false): Boolean =
        runCatching {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Referer", referer)
                .header("Accept", "*/*")
            if (range) builder.header("Range", "bytes=0-2047")
            client.newCall(builder.get().build()).execute().use { it.isSuccessful }
        }.getOrDefault(false)

    private fun get(url: String, referer: String? = null): String {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.7")
        if (referer != null) builder.header("Referer", referer)
        client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} en AnimeFLV")
            }
            return response.body?.string().orEmpty()
        }
    }

    private fun absolute(href: String): String {
        if (href.isBlank()) return ""
        if (href.startsWith("http")) return href
        if (href.startsWith("//")) return "https:$href"
        val root = baseUrl.trimEnd('/')
        return if (href.startsWith("/")) root + href else "$root/$href"
    }

    private fun slugOf(url: String): String = url.trimEnd('/')
        .substringAfterLast('/')
        .substringBefore('?')

    private fun enc(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private suspend fun <T> io(block: () -> T): T =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { block() }

    @Serializable
    private data class FlvEpisodeJson(
        val post_id: Long? = null,
        val permalink: String? = null,
        val number: Int? = null,
        val range: Int? = null,
    )
}
