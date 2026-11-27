@file:OptIn(
    androidx.tv.material3.ExperimentalTvMaterial3Api::class,
    androidx.tv.foundation.ExperimentalTvFoundationApi::class,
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.LazyRow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.ui.ScheduleUiState
import com.devstdio.animeviewer.ui.components.CardSurface
import com.devstdio.animeviewer.ui.components.Chip
import com.devstdio.animeviewer.ui.components.EmptyPanel
import com.devstdio.animeviewer.ui.components.ErrorPanel
import com.devstdio.animeviewer.ui.components.LoadingPanel
import com.devstdio.animeviewer.ui.components.RemoteImage
import com.devstdio.animeviewer.ui.theme.Accent
import com.devstdio.animeviewer.ui.theme.Ink
import com.devstdio.animeviewer.ui.theme.TextMuted
import com.devstdio.animeviewer.ui.theme.TextPrimary
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ScheduleScreen(
    state: ScheduleUiState,
    onRetry: () -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
) {
    when {
        state.loading && state.feed == null -> Box(Modifier.fillMaxSize().padding(top = 76.dp)) {
            LoadingPanel("Consultando horario", "Leyendo la programación semanal…")
        }
        state.error != null && state.feed == null -> Box(Modifier.fillMaxSize().padding(top = 76.dp)) {
            ErrorPanel(state.error, onRetry)
        }
        state.feed == null -> Box(Modifier.fillMaxSize())
        else -> {
            val feed = state.feed
            val today = LocalDate.now().dayOfWeek.getDisplayName(TextStyle.FULL, Locale("es", "ES"))
            var selected by remember(feed) {
                mutableStateOf(feed.days.firstOrNull { it.day.equals(today, true) }?.day ?: feed.days.firstOrNull()?.day)
            }
            val day = feed.days.firstOrNull { it.day == selected } ?: feed.days.firstOrNull()
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = 76.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Horario",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = feed.season.ifBlank { "Programación semanal" },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = Accent,
                            modifier = Modifier.padding(end = 7.dp),
                        )
                        Text(
                            text = "JkAnime",
                            style = MaterialTheme.typography.labelSmall,
                            color = Accent,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(feed.days.size) { index ->
                        val scheduleDay = feed.days[index]
                        Chip(
                            text = scheduleDay.day,
                            selected = scheduleDay.day == selected,
                            onClick = { selected = scheduleDay.day },
                            modifier = if (index == 0 && focusRequester != null) {
                                Modifier.focusRequester(focusRequester)
                            } else {
                                Modifier
                            },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (day == null || day.items.isEmpty()) {
                    EmptyPanel(
                        title = "Sin estrenos este día",
                        subtitle = "La programación se actualiza durante la semana.",
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.CalendarMonth,
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 2.dp, bottom = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        items(
                            count = day.items.size,
                            key = { index -> day.items[index].url },
                        ) { index ->
                            val anime = day.items[index]
                            ScheduleCard(anime = anime, onClick = { onOpenAnime(anime) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleCard(anime: AnimeSummary, onClick: () -> Unit) {
    CardSurface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shapeRadius = 12) {
        Column {
            Box {
                RemoteImage(
                    url = anime.poster,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f),
                    targetWidthPx = 320,
                    targetHeightPx = 480,
                    crossfadeMs = 0,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Ink.copy(alpha = 0.9f)))),
                )
                if (!anime.timeLabel.isNullOrBlank()) {
                    Text(
                        text = anime.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Accent.copy(alpha = 0.9f))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }
            Column(Modifier.padding(3.dp)) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = anime.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!anime.episodeLabel.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = anime.episodeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
