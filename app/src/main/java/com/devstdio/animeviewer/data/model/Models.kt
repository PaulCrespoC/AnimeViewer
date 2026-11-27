package com.devstdio.animeviewer.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
data class AnimeSummary(
    val title: String,
    val url: String,
    val slug: String,
    val poster: String? = null,
    val wideImage: String? = null,
    val type: String? = null,
    val status: String? = null,
    val episodeLabel: String? = null,
    val timeLabel: String? = null,
    val synopsis: String? = null,
    val rank: Int? = null,
    val votes: Int? = null,
    val provider: String = "jkanime",
) {
    val sourceName: String
        get() = if (provider == "animeflv") "AnimeFLV" else "JkAnime"
}

@Serializable
@Immutable
data class HeroSlide(
    val title: String,
    val url: String,
    val slug: String,
    val backdrop: String? = null,
    val synopsis: String = "",
    val type: String = "",
    val status: String = "",
    val latestEpisodeUrl: String? = null,
    val latestEpisodeLabel: String? = null,
)

@Serializable
@Immutable
data class Episode(
    val number: Int,
    val id: Long? = null,
    val title: String,
    val url: String,
    val thumbnail: String? = null,
    val airDate: String? = null,
)

@Serializable
@Immutable
data class RelatedAnime(
    val title: String,
    val url: String,
    val relation: String? = null,
    val type: String? = null,
)

@Serializable
@Immutable
data class AnimeDetail(
    val title: String,
    val altTitle: String? = null,
    val url: String,
    val slug: String,
    val synopsis: String = "",
    val poster: String? = null,
    val wideImage: String? = null,
    val type: String? = null,
    val status: String? = null,
    val genres: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val demographic: String? = null,
    val languages: List<String> = emptyList(),
    val episodeCountLabel: String? = null,
    val duration: String? = null,
    val aired: String? = null,
    val quality: String? = null,
    val rating: String? = null,
    val animeId: Long? = null,
    val episodes: List<Episode> = emptyList(),
    val episodesTotal: Int = 0,
    val episodesPage: Int = 1,
    val hasMoreEpisodes: Boolean = false,
    val related: List<RelatedAnime> = emptyList(),
    val trailerYoutubeId: String? = null,
    val provider: String = "jkanime",
) {
    val sourceName: String
        get() = if (provider == "animeflv") "AnimeFLV" else "JkAnime"
}

@Serializable
@Immutable
data class HomeFeed(
    val generatedAt: String,
    val hero: List<HeroSlide>,
    val latestEpisodes: List<AnimeSummary>,
    val donghuas: List<AnimeSummary>,
    val ovas: List<AnimeSummary>,
    val recentAnimes: List<AnimeSummary>,
    val topAnimes: List<AnimeSummary>,
)

@Serializable
@Immutable
data class DirectoryPage(
    val items: List<AnimeSummary>,
    val page: Int,
    val hasNext: Boolean,
    val total: Int = 0,
    val generatedAt: String = "",
)

@Serializable
@Immutable
data class SearchResult(
    val query: String,
    val items: List<AnimeSummary>,
    val generatedAt: String = "",
)

@Serializable
@Immutable
data class DownloadLink(
    val server: String,
    val quality: String? = null,
    val size: String? = null,
    val url: String? = null,
)

@Serializable
@Immutable
data class PlaybackServer(
    val name: String,
    val streamUrl: String? = null,
    val externalUrl: String? = null,
    val detail: String? = null,
    val referer: String? = null,
) {
    val isExternal: Boolean get() = !externalUrl.isNullOrBlank()
}

@Serializable
@Immutable
data class PlaybackInfo(
    val streamUrl: String,
    val pageUrl: String,
    val referer: String = "https://jkanime.net/",
    val server: String = "Principal",
    val quality: String? = null,
    val poster: String? = null,
    val downloadLinks: List<DownloadLink> = emptyList(),
    val servers: List<PlaybackServer> = emptyList(),
)

@Serializable
@Immutable
data class WatchProgress(
    val episodeUrl: String,
    val animeUrl: String,
    val animeTitle: String,
    val episodeNumber: Int,
    val poster: String? = null,
    val thumbnail: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val fraction: Float
        get() = if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
}

@Serializable
@Immutable
data class ScheduleDay(
    val day: String,
    val items: List<AnimeSummary>,
)

@Serializable
@Immutable
data class ScheduleFeed(
    val season: String,
    val days: List<ScheduleDay>,
    val generatedAt: String = "",
)

@Serializable
@Immutable
data class DirectoryFilters(
    val genre: String? = null,
    val type: String? = null,
    val status: String? = null,
    val letter: String? = null,
    val sort: String? = null,
    val category: String? = null,
    val query: String? = null,
) {
    fun isEmpty(): Boolean =
        genre == null && type == null && status == null && letter == null &&
            sort == null && category == null
}

data class DirectoryOption(val label: String, val value: String?)

val GENRES: List<DirectoryOption> = listOf(
    DirectoryOption("Todos", null),
    DirectoryOption("Acción", "accion"),
    DirectoryOption("Aventura", "aventura"),
    DirectoryOption("Comedia", "comedia"),
    DirectoryOption("Drama", "drama"),
    DirectoryOption("Fantasía", "fantasia"),
    DirectoryOption("Romance", "romance"),
    DirectoryOption("Shonen", "shounen"),
    DirectoryOption("Seinen", "seinen"),
    DirectoryOption("Isekai", "isekai"),
    DirectoryOption("Sci-Fi", "sci-fi"),
    DirectoryOption("Sobrenatural", "sobrenatural"),
    DirectoryOption("Slice of life", "cosas-de-la-vida"),
    DirectoryOption("Mecha", "mecha"),
    DirectoryOption("Terror", "terror"),
    DirectoryOption("Misterio", "misterio"),
    DirectoryOption("Deportes", "deportes"),
)

val TYPES: List<DirectoryOption> = listOf(
    DirectoryOption("Todo", null),
    DirectoryOption("Animes", "animes"),
    DirectoryOption("Películas", "peliculas"),
    DirectoryOption("OVAs", "ovas"),
    DirectoryOption("ONAs", "onas"),
    DirectoryOption("Especiales", "especiales"),
)

val STATUSES: List<DirectoryOption> = listOf(
    DirectoryOption("Cualquiera", null),
    DirectoryOption("En emisión", "emision"),
    DirectoryOption("Finalizados", "finalizados"),
    DirectoryOption("Por estrenar", "estrenos"),
)

val SORTS: List<DirectoryOption> = listOf(
    DirectoryOption("Recientes", null),
    DirectoryOption("Popularidad", "popularidad"),
    DirectoryOption("Nombre", "nombre"),
)
