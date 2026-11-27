@file:OptIn(
    androidx.tv.material3.ExperimentalTvMaterial3Api::class,
    androidx.tv.foundation.ExperimentalTvFoundationApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

package com.devstdio.animeviewer.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.devstdio.animeviewer.data.model.AnimeSummary
import com.devstdio.animeviewer.ui.components.AppButton
import com.devstdio.animeviewer.ui.components.PosterCard
import com.devstdio.animeviewer.ui.theme.Accent
import com.devstdio.animeviewer.ui.theme.TextMuted
import com.devstdio.animeviewer.ui.theme.TextPrimary

@Composable
fun LibraryScreen(
    favorites: List<AnimeSummary>,
    onOpenAnime: (AnimeSummary) -> Unit,
    onRemove: (String) -> Unit,
    onExplore: () -> Unit,
    focusRequester: FocusRequester? = null,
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
                    text = "Mi lista",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (favorites.isEmpty()) {
                        "Guarda animes para encontrarlos rápido"
                    } else {
                        "${favorites.size} títulos guardados · mantén OK para quitar"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
            Text(
                text = "LOCAL",
                style = MaterialTheme.typography.labelSmall,
                color = Accent,
            )
        }
        Spacer(Modifier.height(16.dp))
        if (favorites.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                androidx.tv.material3.Icon(
                    Icons.Rounded.Bookmark,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(46.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Tu lista está vacía",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "En la ficha de un anime pulsa “Mi lista”.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                )
                Spacer(Modifier.height(20.dp))
                AppButton(
                    text = "Explorar catálogo",
                    onClick = onExplore,
                    modifier = if (focusRequester != null) {
                        Modifier.focusRequester(focusRequester)
                    } else {
                        Modifier
                    },
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 32.dp, end = 32.dp, bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                items(
                    count = favorites.size,
                    key = { index -> favorites[index].url },
                ) { index ->
                    val anime = favorites[index]
                    PosterCard(
                        anime = anime,
                        onClick = { onOpenAnime(anime) },
                        width = null,
                        onLongClick = { onRemove(anime.url) },
                        modifier = if (index == 0 && focusRequester != null) {
                            Modifier.focusRequester(focusRequester)
                        } else {
                            Modifier
                        },
                    )
                }
            }
        }
    }
}
