package com.devstdio.animeviewer.data

import android.util.Base64
import android.util.LruCache
import com.devstdio.animeviewer.data.model.AnimeDetail
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.data.model.DirectoryFilters
import com.devstdio.animeviewer.data.model.DirectoryPage
import com.devstdio.animeviewer.data.model.DownloadLink
import com.devstdio.animeviewer.data.model.Episode
import com.devstdio.animeviewer.data.model.HeroSlide
import com.devstdio.animeviewer.data.model.HomeFeed
import com.devstdio.animeviewer.data.model.PlaybackInfo
import com.devstdio.animeviewer.data.model.PlaybackServer
import com.devstdio.animeviewer.data.model.RelatedAnime
import com.devstdio.animeviewer.data.model.ScheduleDay
import com.devstdio.animeviewer.data.model.ScheduleFeed
import com.devstdio.animeviewer.data.model.SearchResult
import java.io.IOException
import java.net.URLEncoder
import java.time.OffsetDateTime
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.util.concurrent.TimeUnit

/**
 * Scraper de JkAnime. Convierte el HTML público del sitio en modelos serializables a JSON.
 * No requiere login ni cookies de usuario: solo mantiene la cookie de sesión para el
 * endpoint interno de episodios (Laravel CSRF).
 */
class JkAnimeScraper {

    @Volatile
    var baseUrl: String = "https://jkanime.net"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val cookieJar = MemoryCookieJar()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .cookieJar(cookieJar)
        .build()

    private val pageCache = LruCache<String, String>(30)
    private val detailCache = ConcurrentHashMap<String, AnimeDetail>()

    private val userAgent =
        "Mozilla/5.0 (Linux; Android 12; Smart TV) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"

    // ------------------------------------------------------------------ home

    suspend fun fetchHome(force: Boolean = false): HomeFeed = io {
        val root = baseUrl.trimEnd('/')
        val html = get("$root/", force)
        val doc = Jsoup.parse(html, root)

        val hero = doc.select(".hero__slider .hero__items, .hero__items")
            .mapNotNull { parseHero(it) }
            .distinctBy { it.title }
            .take(8)

        val latest = parseCards(doc.select("#animes .card"), "Serie")
        val donghuas = parseCards(doc.select("#donghuas .card"), "Donghua")
        val ovas = parseCards(doc.select("#ovas .card"), "OVA")

        val recent = doc.select(".home-widgets .p-3.d-flex")
            .mapNotNull { parseRecentWidget(it) }
            .distinctBy { it.url }
            .take(18)

        HomeFeed(
            generatedAt = OffsetDateTime.now().toString(),
            hero = hero,
            latestEpisodes = latest,
            donghuas = donghuas,
            ovas = ovas,
            recentAnimes = recent,
            topAnimes = emptyList(),
        )
    }

    suspend fun fetchTop(): List<AnimeSummary> = io { fetchTopSync() }

    private fun fetchTopSync(): List<AnimeSummary> {        val root = baseUrl.trimEnd('/')
        val doc = Jsoup.parse(get("$root/top"), root)
        return doc.select(".toplist .card").mapNotNull { card ->
            val link = card.selectFirst("a[href]") ?: return@mapNotNull null
            val href = absolute(link.attr("href"))
            val title = card.selectFirst("h5.card-title")?.text()?.trim()
                ?: link.selectFirst("img")?.attr("alt")?.trim()
                ?: return@mapNotNull null
            val rank = card.selectFirst("div.ranking span")?.text()
                ?.filter(Char::isDigit)?.toIntOrNull()
            val votes = card.selectFirst(".card-badge")?.text()
                ?.filter(Char::isDigit)?.toIntOrNull()
            AnimeSummary(
                title = title,
                url = href,
                slug = slugOf(href),
                poster = card.selectFirst("img.card-img-top")?.absUrl("src")
                    ?.ifBlank { card.selectFirst("img.card-img-top")?.attr("src") },
                type = null,
                status = null,
                synopsis = card.selectFirst(".card-synopsis")?.text()?.trim()?.takeIf { it.isNotBlank() },
                rank = rank,
                votes = votes,
            )
        }.distinctBy { it.url }
    }

    private fun parseHero(element: Element): HeroSlide? {
        val title = element.selectFirst("h2")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: return null
        val links = element.select("a.slider-show[href]")
        val details = links.firstOrNull { it.text().contains("detalle", true) } ?: links.firstOrNull()
        val href = absolute(details?.attr("href").orEmpty())
        if (href.isBlank()) return null
        val backdrop = element.attr("data-setbg").ifBlank {
            Regex("""url\(["']?(.*?)["']?\)""").find(element.attr("style"))?.groupValues?.getOrNull(1)
        }.orEmpty()
        val meta = element.select(".hero__text .ainfo span").map { it.text().trim() }
        val watch = links.firstOrNull { it.text().contains("ver ahora", true) || it.text().contains("ver", true) }
        val watchUrl = watch?.attr("href")?.let(::absolute)?.takeIf { it.isNotBlank() }
        return HeroSlide(
            title = title,
            url = href,
            slug = slugOf(href),
            backdrop = backdrop.takeIf { it.isNotBlank() },
            synopsis = element.selectFirst(".hero__text p")?.text()?.trim().orEmpty(),
            type = meta.getOrNull(0).orEmpty(),
            status = meta.getOrNull(1).orEmpty(),
            latestEpisodeUrl = watchUrl,
            latestEpisodeLabel = watchUrl?.trimEnd('/')?.substringAfterLast('/')
                ?.takeIf { it.all(Char::isDigit) }?.let { "EP $it" },
        )
    }

    private fun parseCards(cards: List<Element>, fallbackType: String): List<AnimeSummary> =
        cards.mapNotNull { card ->
            val link = card.selectFirst("a[href]") ?: return@mapNotNull null
            val href = absolute(link.attr("href"))
            if (!href.contains("jkanime") && !href.startsWith(baseUrl)) return@mapNotNull null
            val img = card.selectFirst("img")
            val badges = card.select(".badge").map { it.text().trim() }.filter { it.isNotBlank() }
            val title = card.selectFirst("h5.card-title")?.text()?.trim()
                ?: img?.attr("alt")?.trim()?.substringBefore(" - ")
                ?: return@mapNotNull null
            val episodeBadge = badges.firstOrNull { it.startsWith("Ep", true) }
            val type = badges.firstOrNull { it.equals("TV", true) || it.equals("ONA", true) || it.equals("OVA", true) || it.equals("Movie", true) || it.contains("Pelicula", true) }
                ?: fallbackType
            AnimeSummary(
                title = title,
                url = href,
                slug = slugOf(href),
                poster = img?.attr("data-animepic")?.takeIf { it.isNotBlank() }
                    ?: img?.absUrl("src")?.takeIf { it.isNotBlank() }
                    ?: img?.attr("src"),
                wideImage = img?.absUrl("src")?.takeIf { it.isNotBlank() } ?: img?.attr("src"),
                type = type,
                status = badges.firstOrNull { it.contains("emisi", true) || it.equals("Concluido", true) || it.equals("Finalizado", true) },
                episodeLabel = episodeBadge,
                timeLabel = badges.firstOrNull { it != episodeBadge && it != type && !it.contains("emisi", true) },
            )
        }.distinctBy { it.url }

    private fun parseRecentWidget(element: Element): AnimeSummary? {
        val link = element.selectFirst("h5 a[href]") ?: element.selectFirst("a[href]") ?: return null
        val href = absolute(link.attr("href"))
        val img = element.selectFirst("img")
        val badges = element.select(".badge").map { it.text().trim() }.filter { it.isNotBlank() }
        return AnimeSummary(
            title = link.text().trim().ifBlank { img?.attr("alt").orEmpty() }.ifBlank { return null },
            url = href,
            slug = slugOf(href),
            poster = img?.absUrl("src")?.ifBlank { img.attr("src") },
            type = badges.getOrNull(1)?.takeIf { it.length < 18 },
            status = badges.firstOrNull(),
            timeLabel = element.selectFirst(".card-text.ep")?.text()?.trim(),
        )
    }

    // ------------------------------------------------------------- directory

    suspend fun fetchDirectory(filters: DirectoryFilters, page: Int): DirectoryPage = io {
        val root = baseUrl.trimEnd('/')
        val url = buildDirectoryUrl(root, filters, page)
        val html = get(url)
        val fromJson = parseDirectoryJson(html, page)
        fromJson ?: run {
            val doc = Jsoup.parse(html, root)
            val items = parseDirectoryCards(doc)
            val hasNext = doc.selectFirst("a[href*=\"?p=${page + 1}\"]") != null
            DirectoryPage(
                items = items,
                page = page,
                hasNext = hasNext,
                total = 0,
                generatedAt = OffsetDateTime.now().toString(),
            )
        }
    }

    private fun buildDirectoryUrl(root: String, filters: DirectoryFilters, page: Int): String {
        val sb = StringBuilder("$root/directorio?p=$page")
        fun add(key: String, value: String?) {
            if (!value.isNullOrBlank()) sb.append('&').append(key).append('=').append(enc(value))
        }
        add("filtro", filters.sort)
        add("genero", filters.genre)
        add("tipo", filters.type)
        add("estado", filters.status)
        add("letra", filters.letter)
        add("categoria", filters.category)
        add("q", filters.query)
        return sb.toString()
    }

    private fun parseDirectoryJson(html: String, page: Int): DirectoryPage? {
        val raw = extractBalanced(html, "var animes =") ?: return null
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            val data = obj["data"]?.jsonArray ?: JsonArray(emptyList())
            val items = data.mapNotNull { element ->
                val item = element.jsonObject
                val url = item.string("url") ?: return@mapNotNull null
                AnimeSummary(
                    title = item.string("title") ?: return@mapNotNull null,
                    url = absolute(url),
                    slug = item.string("slug") ?: slugOf(url),
                    poster = item.string("image"),
                    type = item.string("tipo") ?: item.string("type"),
                    status = item.string("estado"),
                    synopsis = item.string("synopsis")?.replace(Regex("\\s+"), " ")?.trim(),
                )
            }
            val lastPage = obj["last_page"]?.jsonPrimitive?.intOrNull ?: page
            DirectoryPage(
                items = items,
                page = page,
                hasNext = page < lastPage,
                total = obj["total"]?.jsonPrimitive?.intOrNull ?: items.size,
                generatedAt = OffsetDateTime.now().toString(),
            )
        }.getOrNull()
    }

    private fun parseDirectoryCards(doc: Document): List<AnimeSummary> =
        doc.select("div.card:has(.card-img-top)").mapNotNull { card ->
            val link = card.selectFirst("a[href]") ?: return@mapNotNull null
            val href = absolute(link.attr("href"))
            if (slugOf(href).isBlank()) return@mapNotNull null
            val img = card.selectFirst("img.card-img-top")
            val badges = card.select(".badge").map { it.text().trim() }
            AnimeSummary(
                title = card.selectFirst("h5.card-title")?.text()?.trim()
                    ?: img?.attr("alt")?.trim() ?: return@mapNotNull null,
                url = href,
                slug = slugOf(href),
                poster = img?.absUrl("src")?.ifBlank { img.attr("src") },
                type = badges.firstOrNull()?.takeIf { !it.startsWith("Ep", true) },
                status = badges.getOrNull(1),
            )
        }.distinctBy { it.url }

    // ---------------------------------------------------------------- search

    suspend fun search(query: String): SearchResult = io {
        val root = baseUrl.trimEnd('/')
        val clean = query.trim()
        if (clean.isBlank()) {
            return@io SearchResult(clean, emptyList(), OffsetDateTime.now().toString())
        }
        val html = get("$root/buscar/${encPath(clean)}")
        val doc = Jsoup.parse(html, root)
        val items = doc.select(".anime__item").mapNotNull { item ->
            val link = item.selectFirst("h5 a[href]") ?: item.selectFirst("a[href]") ?: return@mapNotNull null
            val href = absolute(link.attr("href"))
            val img = item.selectFirst(".anime__item__pic")
            val poster = img?.attr("data-setbg")?.ifBlank {
                Regex("""url\(["']?(.*?)["']?\)""").find(img.attr("style"))?.groupValues?.getOrNull(1)
            }?.ifBlank { item.selectFirst("img")?.absUrl("src") }
            val lis = item.select(".anime__item__text li").map { it.text().trim() }.filter { it.isNotBlank() }
            AnimeSummary(
                title = link.text().trim().ifBlank { return@mapNotNull null },
                url = href,
                slug = slugOf(href),
                poster = poster,
                type = lis.getOrNull(1),
                status = lis.getOrNull(0),
            )
        }.distinctBy { it.url }
        SearchResult(clean, items, OffsetDateTime.now().toString())
    }

    // ---------------------------------------------------------------- detail

    suspend fun fetchAnime(url: String): AnimeDetail = io {
        val absoluteUrl = absolute(url)
        if (!absoluteUrl.startsWith("http")) throw IOException("URL inválida")
        val cached = detailCache[absoluteUrl]
        if (cached != null) return@io cached
        val doc = Jsoup.parse(get(absoluteUrl), absoluteUrl)
        detailCache[absoluteUrl] = parseDetail(doc, absoluteUrl)
        detailCache[absoluteUrl]!!
    }

    suspend fun fetchEpisodes(detail: AnimeDetail, page: Int): AnimeDetail = io {
        if (detail.animeId == null) return@io detail
        val root = baseUrl.trimEnd('/')
        try {
            val doc = Jsoup.parse(get(detail.url, force = true), detail.url)
            val token = doc.selectFirst("meta[name=csrf-token]")?.attr("content")
                ?: throw IOException("No se encontró el token de sesión")
            val body = FormBody.Builder().add("_token", token).build()
            val request = Request.Builder()
                .url("$root/ajax/episodes/${detail.animeId}/$page")
                .header("User-Agent", userAgent)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("X-CSRF-TOKEN", token)
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.7")
                .header("Origin", root)
                .header("Referer", detail.url)
                .post(body)
                .build()
            val response = client.newCall(request).execute()
            response.use {
                val text = it.body?.string().orEmpty()
                if (!it.isSuccessful) throw IOException("HTTP ${it.code} al cargar episodios")
                val pageData = parseEpisodeJson(text, detail)
                val merged = (detail.episodes + pageData.first).distinctBy { it.number }.sortedBy { it.number }
                val updated = detail.copy(
                    episodes = merged,
                    episodesPage = page,
                    episodesTotal = pageData.second,
                    hasMoreEpisodes = page < pageData.third,
                )
                detailCache[detail.url] = updated
                return@io updated
            }
        } catch (error: Throwable) {
            android.util.Log.e("AnimeViewer", "No se pudo cargar la lista de episodios", error)
            fallbackEpisodes(detail) ?: throw error
        }
    }

    /**
     * Si el endpoint privado de episodios falla (CSRF, timeout), reconstruye la lista
     * completa a partir del contador y del último episodio visibles en la ficha.
     */
    private fun fallbackEpisodes(detail: AnimeDetail): AnimeDetail? {
        val declared = detail.episodeCountLabel
            ?.filter(Char::isDigit)
            ?.toIntOrNull()
            ?.takeIf { it > 0 }
        val latest = detail.episodes.maxOfOrNull { it.number } ?: 0
        val total = maxOf(declared ?: 0, latest)
        if (total <= detail.episodes.size || total <= 0) return null
        val base = detail.url.trimEnd('/')
        val generated = (1..total).map { number ->
            Episode(
                number = number,
                title = "${detail.title} - $number",
                url = "$base/$number/",
                thumbnail = detail.poster,
            )
        }
        val updated = detail.copy(
            episodes = generated,
            episodesTotal = total,
            episodesPage = 1,
            hasMoreEpisodes = false,
        )
        detailCache[detail.url] = updated
        return updated
    }

    private fun parseEpisodeJson(text: String, detail: AnimeDetail): Triple<List<Episode>, Int, Int> {
        val obj = json.parseToJsonElement(text).jsonObject
        val data = obj["data"]?.jsonArray ?: JsonArray(emptyList())
        val items = data.mapNotNull { element ->
            val item = element.jsonObject
            val number = item["number"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val image = item.string("image")
            Episode(
                number = number,
                id = item["id"]?.jsonPrimitive?.contentOrNull?.toLongOrNull(),
                title = item.string("title") ?: "${detail.title} - $number",
                url = "${detail.url.trimEnd('/')}/$number/",
                thumbnail = image?.takeIf { it.length > 5 }?.let { "${CDN_IMAGE}$it" },
                airDate = item.string("timestamp")?.substringBefore(' '),
            )
        }.sortedBy { it.number }
        return Triple(
            items,
            obj["total"]?.jsonPrimitive?.intOrNull ?: items.size,
            obj["last_page"]?.jsonPrimitive?.intOrNull ?: 1,
        )
    }

    private fun parseDetail(doc: Document, url: String): AnimeDetail {
        val info = doc.selectFirst(".anime__details__content") ?: doc
        val title = info.selectFirst(".anime_info h3")?.text()?.trim()
            ?: doc.title().substringBefore(" - anime").trim()
        val altTitle = info.selectFirst(".anime_info > span")?.text()?.trim()
        val synopsis = info.selectFirst(".anime_info p.scroll")?.text()?.trim().orEmpty()
        val poster = info.selectFirst(".anime_pic img")?.absUrl("src")?.ifBlank {
            info.selectFirst(".anime_pic img")?.attr("src")
        } ?: doc.selectFirst("meta[property=og:image]")?.attr("content")

        val data = info.select(".anime_data li").map { li ->
            val label = li.selectFirst("span")?.text()?.trim()?.trimEnd(':')?.lowercase() ?: ""
            label to li
        }
        fun textOf(vararg keys: String): String? = data.firstOrNull { entry ->
            keys.any { entry.first.startsWith(it) }
        }?.second?.let { li ->
            li.clone().also { it.selectFirst("span")?.remove() }.text().trim().ifBlank { null }
        }
        fun linksOf(key: String): List<String> = data.firstOrNull { it.first.startsWith(key) }
            ?.second?.select("a")?.map { it.text().trim() }?.filter { it.isNotBlank() }.orEmpty()

        val animeId = info.selectFirst("#guardar-anime[data-anime]")?.attr("data-anime")?.toLongOrNull()
            ?: info.selectFirst("div.svea[data-anime]")?.attr("data-anime")?.toLongOrNull()
            ?: doc.selectFirst("#guardar-anime[data-anime]")?.attr("data-anime")?.toLongOrNull()

        val episodes = doc.select("#proxep a[href]").mapNotNull { a ->
            val href = absolute(a.attr("href"))
            val number = href.trimEnd('/').substringAfterLast('/').toIntOrNull() ?: return@mapNotNull null
            Episode(number, title = "${title} - $number", url = href)
        }.distinctBy { it.number }

        val trailerId = doc.selectFirst("[data-yt]")?.attr("data-yt")
            ?.takeIf { it.length in 6..20 }
            ?: Regex("""youtube\.com/embed/([A-Za-z0-9_-]{6,20})""").find(doc.html())
                ?.groupValues?.getOrNull(1)

        return AnimeDetail(
            title = title,
            altTitle = altTitle?.takeIf { it.isNotBlank() && it != title },
            url = url,
            slug = slugOf(url),
            synopsis = synopsis,
            poster = poster,
            wideImage = poster,
            type = textOf("tipo"),
            status = info.selectFirst(".enemision, .finished")?.text()?.trim()?.ifBlank { textOf("estado") },
            genres = linksOf("genero"),
            studios = linksOf("studio"),
            demographic = linksOf("demografia").firstOrNull() ?: textOf("demografia"),
            languages = linksOf("idioma"),
            episodeCountLabel = textOf("episodio"),
            duration = textOf("duracion"),
            aired = textOf("emitido"),
            quality = textOf("calidad"),
            rating = textOf("puntuaci"),
            animeId = animeId,
            episodes = episodes,
            episodesTotal = episodes.size,
            episodesPage = 0,
            hasMoreEpisodes = false,
            related = parseRelated(doc),
            trailerYoutubeId = trailerId,
        )
    }

    private fun parseRelated(doc: Document): List<RelatedAnime> {
        val header = doc.select("h3").firstOrNull { it.text().contains("relacionados", true) } ?: return emptyList()
        val result = mutableListOf<RelatedAnime>()
        var relation: String? = null
        var node: Element? = header.parent()
        var guard = 0
        while (node != null && guard++ < 40) {
            var child = node.firstElementChild()
            while (child != null) {
                if (child.tagName() == "h5") relation = child.text().trim()
                if (child.tagName() == "a" && child.hasAttr("href")) {
                    val href = absolute(child.attr("href"))
                    if (href.contains("jkanime")) {
                        val label = child.text().trim()
                        if (label.isNotBlank()) {
                            result += RelatedAnime(
                                title = label.removeSuffix(" (Serie)").removeSuffix(" (Pelicula)").trim(),
                                url = href,
                                relation = relation,
                                type = Regex("""\((Serie|Pelicula|OVA|ONA|Especial)\)""")
                                    .find(label)?.groupValues?.getOrNull(1),
                            )
                        }
                    }
                }
                child = child.nextElementSibling()
            }
            node = node.nextElementSibling()
            if (result.size >= 12) break
        }
        return result.distinctBy { it.url }
    }

    // --------------------------------------------------------------- playback

    suspend fun fetchPlayback(episodeUrl: String): PlaybackInfo = io {
        val pageUrl = absolute(episodeUrl)
        val pageHtml = get(pageUrl, force = true)
        val pageDoc = Jsoup.parse(pageHtml, pageUrl)

        val iframes = Regex("""video\[(\d+)]\s*=\s*'<iframe[^>]*src="([^"]+)"""")
            .findAll(pageHtml)
            .mapNotNull { match ->
                val index = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                index to Parser.unescapeEntities(match.groupValues[2], false)
            }
            .toList()

        val ordered = iframes.sortedBy { (_, url) ->
            when {
                url.contains("/umv") -> 0
                url.contains("/um?") -> 1
                else -> 2
            }
        }.take(5)
        if (ordered.isEmpty()) throw IOException("No se encontró ningún reproductor")

        val serverNames = pageDoc.select(".bg-servers a.servers")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }
        val hlsServers = mutableListOf<PlaybackServer>()
        var poster: String? = null
        var lastError: Throwable? = null
        for ((index, rawUrl) in ordered) {
            val playerUrl = if (rawUrl.startsWith("http")) rawUrl else "$baseUrl$rawUrl"
            val playerHtml = try {
                get(playerUrl, force = true)
            } catch (error: Throwable) {
                lastError = error
                continue
            }
            val stream = extractStreamUrl(playerHtml) ?: continue
            val reachable = isStreamReachable(stream)
            if (!reachable) {
                lastError = IOException("El servidor de video devolvió 404 para este episodio")
                continue
            }
            if (poster == null) {
                poster = Regex("""poster=['"]([^'"]+)['"]""")
                    .find(playerHtml)?.groupValues?.getOrNull(1)
                    ?.let { Parser.unescapeEntities(it, false) }
                    ?: pageDoc.selectFirst("meta[property=og:image]")?.attr("content")
            }
            val fallbackName = if (rawUrl.contains("/umv")) "Magi" else "Desu"
            val name = serverNames.getOrNull(index) ?: fallbackName
            if (hlsServers.none { it.name == name }) {
                hlsServers += PlaybackServer(
                    name = name,
                    streamUrl = stream,
                    detail = "HLS directo",
                )
            }
        }
        if (hlsServers.isEmpty()) {
            throw lastError ?: IOException("Ningún servidor HLS respondió para este episodio")
        }

        val downloads = parseDownloadLinks(pageHtml)
        val externalNames = setOf("Mediafire", "Mega", "1Fichier")
        val externalServers = downloads
            .filter { it.server !in externalNames }
            .mapNotNull { link ->
                val url = link.url?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
                PlaybackServer(
                    name = link.server,
                    externalUrl = url,
                    detail = link.size?.let { "Externo · $it" } ?: "Externo",
                )
            }
        val servers = (hlsServers + externalServers).distinctBy { it.name }
        val primary = hlsServers.first()
        return@io PlaybackInfo(
            streamUrl = primary.streamUrl.orEmpty(),
            pageUrl = pageUrl,
            referer = "$baseUrl/",
            server = primary.name,
            quality = pageDoc.selectFirst(".lang_def")?.text()?.trim(),
            poster = poster,
            downloadLinks = downloads,
            servers = servers,
        )
    }

    private fun isStreamReachable(url: String): Boolean = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Referer", "$baseUrl/")
            .header("Accept", "*/*")
            .get()
            .build()
        client.newCall(request).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    private fun extractStreamUrl(html: String): String? {
        val doc = Jsoup.parse(html, baseUrl)
        val fromSource = doc.select("video source[src], source[src]")
            .map { it.attr("src") }
            .firstOrNull { it.contains(".m3u8", true) }
        if (!fromSource.isNullOrBlank()) return Parser.unescapeEntities(fromSource, false)
        val patterns = listOf(
            Regex("""https?://[^'"\s<>]+\.m3u8[^'"\s<>]*"""),
            Regex("""(?:loadSource|url|file)\s*[:=]\s*['"]([^'"]+\.m3u8[^'"]*)['"]"""),
        )
        for (pattern in patterns) {
            val match = pattern.find(html) ?: continue
            val value = if (match.groupValues.size > 1 && match.groupValues[1].isNotBlank()) {
                match.groupValues[1]
            } else {
                match.value
            }
            if (value.isNotBlank()) return Parser.unescapeEntities(value, false)
        }
        return null
    }

    private fun parseDownloadLinks(html: String): List<DownloadLink> {
        val raw = extractBalanced(html, "var servers =", open = '[', close = ']') ?: return emptyList()
        return runCatching {
            json.parseToJsonElement(raw).jsonArray.mapNotNull { element ->
                val obj = element.jsonObject
                val server = obj.string("server") ?: return@mapNotNull null
                val remote = obj.string("remote")?.let { encoded ->
                    runCatching {
                        String(Base64.decode(encoded.trim(), Base64.DEFAULT)).trim()
                    }.getOrNull()
                }
                val slug = obj.string("slug")
                DownloadLink(
                    server = server,
                    quality = "HD",
                    size = obj.string("size"),
                    url = remote ?: slug?.let { "$baseUrl/jkdownload/$it/" },
                )
            }
        }.getOrDefault(emptyList())
    }

    // -------------------------------------------------------------- schedule

    suspend fun fetchSchedule(): ScheduleFeed = io {
        val root = baseUrl.trimEnd('/')
        val doc = Jsoup.parse(get("$root/horario"), root)
        val season = doc.selectFirst("h2.horarioh2")?.text()?.trim().orEmpty()
        val days = doc.select("div.box.semana").mapNotNull { block ->
            val day = block.selectFirst("h2")?.text()?.trim() ?: return@mapNotNull null
            val items = block.select(".cajas .box.img").mapNotNull { item ->
                val link = item.selectFirst("a[href]") ?: return@mapNotNull null
                val href = absolute(link.attr("href"))
                val title = item.selectFirst("h3")?.text()?.trim()
                    ?: item.selectFirst("img")?.attr("title")?.trim()
                    ?: return@mapNotNull null
                AnimeSummary(
                    title = title,
                    url = href,
                    slug = slugOf(href),
                    poster = item.selectFirst("img")?.absUrl("src")?.ifBlank { item.selectFirst("img")?.attr("src") },
                    type = item.selectFirst(".svea")?.attr("data-tipo"),
                    status = null,
                    episodeLabel = item.selectFirst(".last span")?.text()?.trim(),
                    timeLabel = item.selectFirst(".last time")?.text()?.trim(),
                )
            }.distinctBy { it.url }
            ScheduleDay(day, items)
        }
        ScheduleFeed(season, days, OffsetDateTime.now().toString())
    }

    // ----------------------------------------------------------------- utils

    private fun get(url: String, force: Boolean = false): String {
        val normalized = if (url.startsWith("http")) url else absolute(url)
        if (!force) pageCache.get(normalized)?.let { return it }
        val request = Request.Builder()
            .url(normalized)
            .header("User-Agent", userAgent)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
            .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.7")
            .header("Cache-Control", "no-cache")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} al conectar con ${response.request.url.host}")
            }
            val body = response.body?.string().orEmpty()
            if (body.length < 200) throw IOException("Respuesta vacía del servidor")
            pageCache.put(normalized, body)
            return body
        }
    }

    private fun absolute(href: String): String {
        if (href.isBlank()) return ""
        if (href.startsWith("http")) return href
        if (href.startsWith("//")) return "https:$href"
        val base = baseUrl.trimEnd('/')
        return when {
            href.startsWith("/") -> base + href
            else -> "$base/$href"
        }
    }

    private fun slugOf(url: String): String = url.trimEnd('/')
        .substringAfterLast('/')
        .substringBefore('?')
        .ifBlank { url.trimEnd('/').substringAfterLast('/') }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun encPath(value: String): String = enc(value).replace("+", "%20")

    private fun JsonObject.string(key: String): String? = this[key]
        ?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun extractBalanced(
        source: String,
        marker: String,
        open: Char = '{',
        close: Char = '}',
    ): String? {
        val start = source.indexOf(marker)
        if (start < 0) return null
        var i = source.indexOf(open, start + marker.length)
        if (i < 0) return null
        val begin = i
        var depth = 0
        var inString = false
        var escape = false
        while (i < source.length) {
            val c = source[i]
            if (inString) {
                when {
                    escape -> escape = false
                    c == '\\' -> escape = true
                    c == '"' -> inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    open -> depth++
                    close -> {
                        depth--
                        if (depth == 0) return source.substring(begin, i + 1)
                    }
                }
            }
            i++
        }
        return null
    }

    private suspend fun <T> io(block: () -> T): T =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { block() }

    private class MemoryCookieJar : CookieJar {
        private val store = mutableMapOf<String, MutableMap<String, Cookie>>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(store) {
                val host = store.getOrPut(url.host) { mutableMapOf() }
                cookies.forEach { host[it.name] = it }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            synchronized(store) {
                val now = System.currentTimeMillis()
                return store[url.host].orEmpty().values.filter { it.expiresAt > now }
            }
        }
    }

    private companion object {
        const val CDN_IMAGE = "https://cdn.jkdesa.com/assets/images/animes/video/image/"
    }
}
