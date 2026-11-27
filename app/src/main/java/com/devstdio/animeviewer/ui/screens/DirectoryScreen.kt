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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyRow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.data.model.DirectoryFilters
import com.devstdio.animeviewer.data.model.GENRES
import com.devstdio.animeviewer.data.model.SORTS
import com.devstdio.animeviewer.data.model.STATUSES
import com.devstdio.animeviewer.data.model.TYPES
import com.devstdio.animeviewer.ui.DirectoryUiState
import com.devstdio.animeviewer.ui.components.AppButton
import com.devstdio.animeviewer.ui.components.Chip
import com.devstdio.animeviewer.ui.components.EmptyPanel
import com.devstdio.animeviewer.ui.components.ErrorPanel
import com.devstdio.animeviewer.ui.components.LoadingPanel
import com.devstdio.animeviewer.ui.components.PosterCard
import com.devstdio.animeviewer.ui.theme.Accent
import com.devstdio.animeviewer.ui.theme.SurfaceRaised
import com.devstdio.animeviewer.ui.theme.TextMuted
import com.devstdio.animeviewer.ui.theme.TextPrimary
import com.devstdio.animeviewer.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DirectoryScreen(
    state: DirectoryUiState,
    onFiltersChange: (DirectoryFilters) -> Unit,
    onLoadMore: () -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
    onRetry: () -> Unit,
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
) {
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
                    text = "Directorio",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildString {
                        if (state.total > 0) {
                            append(NumberFormat.getIntegerInstance(Locale("es", "PE")).format(state.total))
                            append(" títulos")
                        } else {
                            append("Explora todo el catálogo")
                        }
                        if (state.page > 0) append("  ·  página ${state.page}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
            Text(
                text = "JKANIME",
                style = MaterialTheme.typography.labelSmall,
                color = Accent,
            )
        }
        Spacer(Modifier.height(16.dp))
        FilterRows(state.filters, onFiltersChange, focusRequester)
        Spacer(Modifier.height(12.dp))

        val gridState = rememberLazyGridState()
        when {
            state.loading && state.items.isEmpty() -> LoadingPanel(
                title = "Abriendo el directorio",
                subtitle = "Leyendo el catálogo de JkAnime…",
            )
            state.error != null && state.items.isEmpty() -> ErrorPanel(state.error, onRetry)
            state.items.isEmpty() -> EmptyPanel(
                title = "Sin resultados",
                subtitle = "Prueba con otro género o tipo de contenido.",
                modifier = Modifier.weight(1f),
            )
            else -> {
                Box(Modifier.weight(1f)) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 4.dp, bottom = 40.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        items(
                            count = state.items.size,
                            key = { index -> state.items[index].url },
                        ) { index ->
                            PosterCard(
                                anime = state.items[index],
                                onClick = { onOpenAnime(state.items[index]) },
                                width = null,
                            )
                        }
                        if (state.hasNext || state.loadingMore) {
                            item {
                                MoreCard(
                                    loading = state.loadingMore,
                                    onClick = onLoadMore,
                                )
                            }
                        }
                    }
                    if (state.error != null) {
                        Text(
                            text = state.error,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF351A20))
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterRows(
    filters: DirectoryFilters,
    onChange: (DirectoryFilters) -> Unit,
    firstFocus: androidx.compose.ui.focus.FocusRequester? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(TYPES.size) { index ->
                val option = TYPES[index]
                Chip(
                    text = option.label,
                    selected = filters.type == option.value && filters.category == null,
                    onClick = { onChange(filters.copy(type = option.value, category = null)) },
                    modifier = if (index == 0 && firstFocus != null) {
                        Modifier.focusRequester(firstFocus)
                    } else {
                        Modifier
                    },
                )
            }
            item {
                Chip(
                    text = "Donghuas",
                    selected = filters.category == "donghua",
                    onClick = {
                        onChange(
                            filters.copy(
                                category = if (filters.category == "donghua") null else "donghua",
                                type = null,
                            ),
                        )
                    },
                )
            }
            item { Spacer(Modifier.width(8.dp).height(1.dp).background(TextMuted.copy(alpha = 0.3f))) }
            items(SORTS.size) { index ->
                val option = SORTS[index]
                Chip(
                    text = option.label,
                    selected = filters.sort == option.value,
                    onClick = { onChange(filters.copy(sort = option.value)) },
                )
            }
            item {
                Chip(
                    text = "En emisión",
                    selected = filters.status == "emision",
                    onClick = {
                        onChange(filters.copy(status = if (filters.status == "emision") null else "emision"))
                    },
                )
            }
        }
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(GENRES.size) { index ->
                val option = GENRES[index]
                Chip(
                    text = option.label,
                    selected = filters.genre == option.value,
                    onClick = { onChange(filters.copy(genre = option.value)) },
                )
            }
        }
        if (!filters.isEmpty()) {
            Chip(
                text = "Quitar filtros",
                selected = false,
                onClick = { onChange(DirectoryFilters()) },
            )
        }
    }
}

@Composable
private fun MoreCard(loading: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(SurfaceRaised),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = if (loading) Accent else TextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            if (loading) {
                Text("Cargando…", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            } else {
                AppButton("Cargar más", onClick = onClick, primary = false)
            }
        }
    }
}
