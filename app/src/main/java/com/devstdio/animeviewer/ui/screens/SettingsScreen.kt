@file:OptIn(
    androidx.tv.material3.ExperimentalTvMaterial3Api::class,
    androidx.tv.foundation.ExperimentalTvFoundationApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

package com.devstdio.animeviewer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import com.devstdio.animeviewer.ui.components.AppButton
import com.devstdio.animeviewer.ui.components.BackButton
import com.devstdio.animeviewer.ui.components.CardSurface
import com.devstdio.animeviewer.ui.components.SectionHeader
import com.devstdio.animeviewer.ui.theme.Accent
import com.devstdio.animeviewer.ui.theme.Ink
import com.devstdio.animeviewer.ui.theme.Line
import com.devstdio.animeviewer.ui.theme.SurfaceRaised
import com.devstdio.animeviewer.ui.theme.TextMuted
import com.devstdio.animeviewer.ui.theme.TextPrimary
import com.devstdio.animeviewer.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    baseUrl: String,
    cacheSize: String,
    exportPath: String?,
    onBack: () -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onExport: () -> Unit,
    onClearCache: () -> Unit,
    onOpenJson: () -> Unit,
    onClearHistory: () -> Unit,
) {
    var urlValue by remember(baseUrl) { mutableStateOf(baseUrl) }
    val keyboard = LocalSoftwareKeyboardController.current

    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Ajustes", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                Text(
                    "Fuente, caché y datos JSON",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                SettingsCard(
                    title = "Fuente de contenido",
                    subtitle = "La app lee HTML público de JkAnime y lo convierte a JSON en el dispositivo.",
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Ink.copy(alpha = 0.55f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = TextMuted)
                        Spacer(Modifier.width(10.dp))
                        BasicTextField(
                            value = urlValue,
                            onValueChange = { urlValue = it },
                            modifier = Modifier
                                .weight(1f)
                                .onKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyUp &&
                                        (event.key == Key.DirectionCenter || event.key == Key.Enter)
                                    ) {
                                        keyboard?.show()
                                        true
                                    } else {
                                        false
                                    }
                                },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                            cursorBrush = SolidColor(Accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppButton(
                            text = "Guardar y recargar",
                            onClick = {
                                keyboard?.hide()
                                onBaseUrlChange(urlValue)
                            },
                        )
                        AppButton(
                            text = "Restaurar",
                            onClick = {
                                urlValue = "https://jkanime.net"
                                onBaseUrlChange(urlValue)
                            },
                            icon = Icons.Rounded.RestartAlt,
                            primary = false,
                        )
                    }
                }
            }
            item {
                SettingsCard(
                    title = "Datos y caché",
                    subtitle = "El catálogo raspado se guarda como JSON para arrancar sin conexión.",
                ) {
                    Text(
                        text = "Caché JSON: $cacheSize",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    if (!exportPath.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = exportPath,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppButton(
                            text = "Exportar JSON",
                            onClick = onExport,
                            icon = Icons.Rounded.FileDownload,
                        )
                        AppButton(
                            text = "Ver JSON",
                            onClick = onOpenJson,
                            icon = Icons.Rounded.Code,
                            primary = false,
                        )
                        AppButton(
                            text = "Limpiar caché",
                            onClick = onClearCache,
                            icon = Icons.Rounded.Delete,
                            primary = false,
                        )
                    }
                }
            }
            item {
                SettingsCard(
                    title = "Preferencias",
                    subtitle = "Historial local de búsquedas y progreso de reproducción.",
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppButton(
                            text = "Borrar búsquedas",
                            onClick = onClearHistory,
                            icon = Icons.Rounded.History,
                            primary = false,
                        )
                        AppButton(
                            text = "Actualizar catálogo",
                            onClick = { onBaseUrlChange(urlValue) },
                            icon = Icons.Rounded.History,
                            primary = false,
                        )
                    }
                }
            }
            item {
                SettingsCard(
                    title = "Acerca de AnimeViewer",
                    subtitle = "Cliente no oficial para Android TV.",
                ) {
                    Text(
                        text = "AnimeViewer no aloja ni distribuye video. Muestra enlaces y metadatos públicos de JkAnime. Todo el contenido pertenece a sus respectivos autores. Si un título no está disponible en tu región, la app mostrará el error del servidor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Versión 1.0 · Hecho para TV con Kotlin + Compose + Media3",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(SurfaceRaised.copy(alpha = 0.8f), Ink.copy(alpha = 0.55f)),
                ),
            )
            .padding(18.dp),
    ) {
        Column {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
fun JsonScreen(
    exportPath: String?,
    onBack: () -> Unit,
    onExport: () -> Unit,
) {
    val lines = remember(exportPath) {
        exportPath?.let { path ->
            runCatching {
                java.io.File(path).readText().lineSequence().take(700).toList()
            }.getOrDefault(emptyList())
        } ?: emptyList()
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Catálogo JSON", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                Text(
                    text = exportPath ?: "Aún no se ha exportado ningún catálogo",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppButton("Exportar de nuevo", onExport, primary = false)
        }
        if (lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Abre Inicio o Directorio para generar el primer JSON.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0B0B10)),
                contentPadding = PaddingValues(16.dp),
            ) {
                val chunks = lines.chunked(20)
                items(chunks.size) { index ->
                    JsonBlock(
                        lines = chunks[index],
                        startLine = index * 20,
                    )
                }
            }
        }
    }
}

@Composable
private fun JsonBlock(lines: List<String>, startLine: Int) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) Accent.copy(alpha = 0.10f) else Color.Transparent)
            .focusable()
            .onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Text(
            text = lines.mapIndexed { i, line -> "%4d  %s".format(startLine + i + 1, line) }
                .joinToString("\n"),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 15.sp,
            ),
            color = TextSecondary,
        )
    }
}
