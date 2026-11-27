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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.LazyRow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.ui.LoadState
import com.devstdio.animeviewer.ui.components.Chip
import com.devstdio.animeviewer.ui.components.EmptyPanel
import com.devstdio.animeviewer.ui.components.ErrorPanel
import com.devstdio.animeviewer.ui.components.LoadingPanel
import com.devstdio.animeviewer.ui.components.PosterCard
import com.devstdio.animeviewer.ui.theme.Accent
import com.devstdio.animeviewer.ui.theme.Ink
import com.devstdio.animeviewer.ui.theme.Line
import com.devstdio.animeviewer.ui.theme.SurfaceRaised
import com.devstdio.animeviewer.ui.theme.TextMuted
import com.devstdio.animeviewer.ui.theme.TextPrimary
import com.devstdio.animeviewer.ui.theme.TextSecondary

private val POPULAR_QUERIES = listOf(
    "One Piece",
    "Solo Leveling",
    "Jujutsu Kaisen",
    "Demon Slayer",
    "Frieren",
    "Dandadan",
    "Blue Lock",
    "Naruto",
    "Dragon Ball",
    "Chainsaw Man",
)

@Composable
fun SearchScreen(
    state: LoadState<com.devstdio.animeviewer.data.model.SearchResult>,
    recentSearches: List<String>,
    onSearch: (String) -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
    onRetry: () -> Unit,
    onClearHistory: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var fieldHadFocus by remember { mutableStateOf(false) }
    var providerFilter by remember { mutableStateOf<String?>(null) }
    val fallbackFocus = remember { FocusRequester() }
    // focusRequester apunta a la caja de búsqueda: siempre existe, así la barra superior
    // (flecha abajo) y la entrada a la pestaña siempre tienen dónde poner el foco.
    val focusRequester = focusRequester ?: fallbackFocus
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val hasQuery = query.isNotBlank()

    fun stopEditing() {
        keyboard?.hide()
        editing = false
        runCatching { focusRequester.requestFocus() }
    }

    fun submit(value: String = query) {
        val clean = value.trim()
        if (clean.isNotBlank()) {
            query = clean
            stopEditing()
            onSearch(clean)
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(editing) {
        if (editing) {
            runCatching { fieldFocus.requestFocus() }
            keyboard?.show()
        }
    }

    val resultQuery = (state as? LoadState.Success)?.data?.query
    LaunchedEffect(resultQuery) {
        if (resultQuery != null) {
            providerFilter = null
            if (!editing) query = resultQuery
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 76.dp),
    ) {
        Text(
            text = "Buscar",
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shape = RoundedCornerShape(14.dp)
            androidx.tv.material3.Surface(
                onClick = { editing = true },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape),
                colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                    containerColor = SurfaceRaised,
                    contentColor = TextPrimary,
                    focusedContainerColor = SurfaceRaised,
                    focusedContentColor = TextPrimary,
                ),
                border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                    border = androidx.tv.material3.Border(
                        androidx.compose.foundation.BorderStroke(1.dp, Line),
                        shape = shape,
                    ),
                    focusedBorder = androidx.tv.material3.Border(
                        androidx.compose.foundation.BorderStroke(3.dp, TextPrimary),
                        shape = shape,
                    ),
                ),
                scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1.01f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (editing) Accent else TextMuted,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    if (editing) {
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(fieldFocus)
                                .onFocusChanged {
                                    // onFocusChanged se dispara al montarse sin foco: solo
                                    // salimos de edición si el campo llegó a tener foco.
                                    if (it.hasFocus) {
                                        fieldHadFocus = true
                                    } else if (fieldHadFocus) {
                                        fieldHadFocus = false
                                        editing = false
                                    }
                                }
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown &&
                                        (event.key == Key.DirectionDown || event.key == Key.DirectionUp || event.key == Key.Back)
                                    ) {
                                        stopEditing()
                                        if (event.key == Key.DirectionDown) {
                                            focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.headlineSmall.copy(color = TextPrimary),
                            cursorBrush = SolidColor(Accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submit() }),
                        )
                    } else {
                        Text(
                            text = query.ifBlank { "Pulsa OK para escribir el título de un anime" },
                            style = if (hasQuery) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge,
                            color = if (hasQuery) TextPrimary else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (hasQuery && !editing) {
                Spacer(Modifier.width(10.dp))
                Chip(
                    text = "Borrar",
                    selected = false,
                    onClick = {
                        query = ""
                        editing = true
                    },
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        if (!hasQuery && state is LoadState.Idle) {
            Column(Modifier.fillMaxSize()) {
                if (recentSearches.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.History,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Búsquedas recientes",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                        Spacer(Modifier.weight(1f))
                        Chip(text = "Limpiar", selected = false, onClick = onClearHistory)
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(recentSearches.size) { index ->
                            val value = recentSearches[index]
                            Chip(text = value, selected = false, onClick = { submit(value) })
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
                Row(
                    modifier = Modifier.padding(horizontal = 32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .width(18.dp)
                            .height(2.dp)
                            .background(Accent),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "POPULARES",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(POPULAR_QUERIES.size) { index ->
                        val value = POPULAR_QUERIES[index]
                        Chip(text = value, selected = false, onClick = { submit(value) })
                    }
                }
            }
        } else {
            when (state) {
                is LoadState.Loading -> LoadingPanel(
                    title = "Buscando",
                    subtitle = "Consultando JkAnime y AnimeFLV…",
                )
                is LoadState.Error -> ErrorPanel(state.message, onRetry, Modifier.fillMaxSize())
                is LoadState.Success -> {
                    val all = state.data.items
                    if (all.isEmpty()) {
                        EmptyPanel(
                            title = "Sin resultados para “${state.data.query}”",
                            subtitle = "Prueba con otro título o revisa la ortografía.",
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        val filtered = all.filter {
                            providerFilter == null || it.provider == providerFilter
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${filtered.size} resultados para “${state.data.query}”",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 32.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                Chip(
                                    text = "Todas (${all.size})",
                                    selected = providerFilter == null,
                                    onClick = { providerFilter = null },
                                )
                            }
                            item {
                                Chip(
                                    text = "JkAnime (${all.count { it.provider == "jkanime" }})",
                                    selected = providerFilter == "jkanime",
                                    onClick = { providerFilter = "jkanime" },
                                )
                            }
                            item {
                                Chip(
                                    text = "AnimeFLV (${all.count { it.provider == "animeflv" }})",
                                    selected = providerFilter == "animeflv",
                                    onClick = { providerFilter = "animeflv" },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (filtered.isEmpty()) {
                            EmptyPanel(
                                title = "Sin resultados en esta fuente",
                                subtitle = "Prueba con “Todas” o con otra búsqueda.",
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(6),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(start = 32.dp, end = 32.dp, bottom = 40.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                items(
                                    count = filtered.size,
                                    key = { index -> "${filtered[index].provider}-${filtered[index].url}" },
                                ) { index ->
                                    val anime = filtered[index]
                                    PosterCard(anime = anime, onClick = { onOpenAnime(anime) }, width = null)
                                }
                            }
                        }
                    }
                }
                LoadState.Idle -> EmptyPanel(
                    title = "Escribe un título",
                    subtitle = "También puedes elegir una búsqueda popular.",
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
