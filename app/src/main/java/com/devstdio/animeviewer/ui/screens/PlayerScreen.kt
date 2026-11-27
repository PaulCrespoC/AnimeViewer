@file:OptIn(
    androidx.tv.material3.ExperimentalTvMaterial3Api::class,
    androidx.tv.foundation.ExperimentalTvFoundationApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.media3.common.util.UnstableApi::class,
)

package com.devstdio.animeviewer.ui.screens

import android.app.Activity
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import com.devstdio.animeviewer.data.model.Episode
import com.devstdio.animeviewer.data.model.PlaybackInfo
import com.devstdio.animeviewer.data.model.PlaybackServer
import com.devstdio.animeviewer.data.model.WatchProgress
import com.devstdio.animeviewer.ui.PlaybackState
import com.devstdio.animeviewer.ui.components.AppButton
import com.devstdio.animeviewer.ui.components.BackButton
import com.devstdio.animeviewer.ui.components.ErrorPanel
import com.devstdio.animeviewer.ui.components.OrbitalLoader
import com.devstdio.animeviewer.ui.components.RemoteImage
import com.devstdio.animeviewer.ui.theme.Accent
import com.devstdio.animeviewer.ui.theme.AccentBright
import com.devstdio.animeviewer.ui.theme.Ink
import com.devstdio.animeviewer.ui.theme.TextMuted
import com.devstdio.animeviewer.ui.theme.TextPrimary
import com.devstdio.animeviewer.ui.theme.TextSecondary
import kotlinx.coroutines.delay

data class PlayRequest(
    val animeTitle: String,
    val animeUrl: String,
    val episode: Episode,
    val poster: String?,
    val episodes: List<Episode> = emptyList(),
)

@Composable
fun PlayerScreen(
    request: PlayRequest,
    playbackState: PlaybackState,
    savedProgress: WatchProgress?,
    watched: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onNext: (Episode) -> Unit,
    onSaveProgress: (WatchProgress) -> Unit,
    onToggleWatched: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var retryToken by remember { mutableIntStateOf(0) }
    var webUrl by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    if (webUrl != null) {
        ExternalWebPlayer(
            url = webUrl.orEmpty(),
            title = request.animeTitle,
            onClose = { webUrl = null },
            onBack = onBack,
        )
        return
    }

    when (playbackState) {
        is PlaybackState.Idle, is PlaybackState.Loading -> PlayerLoading(
            request = request,
            onBack = onBack,
        )
        is PlaybackState.Error -> Box(Modifier.fillMaxSize()) {
            RemoteImage(
                url = request.poster ?: request.episode.thumbnail,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                targetWidthPx = 1280,
                targetHeightPx = 720,
                crossfadeMs = 0,
            )
            Box(Modifier.fillMaxSize().background(Ink.copy(alpha = 0.86f)))
            BackButton(onClick = onBack, modifier = Modifier.padding(24.dp))
            ErrorPanel(
                message = playbackState.message,
                onRetry = {
                    retryToken++
                    onRetry()
                },
                secondaryLabel = "Abrir navegador",
                onSecondary = { webUrl = playbackState.episodeUrl },
            )
        }
        is PlaybackState.Ready -> VideoPlayer(
            request = request,
            info = playbackState.info,
            savedProgress = savedProgress,
            watched = watched,
            retryToken = retryToken,
            onBack = onBack,
            onRetry = {
                retryToken++
                onRetry()
            },
            onNext = onNext,
            onSaveProgress = onSaveProgress,
            onToggleWatched = onToggleWatched,
            onOpenWeb = { webUrl = it },
        )
    }
}

@Composable
private fun PlayerLoading(request: PlayRequest, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Ink)) {
        RemoteImage(
            url = request.poster ?: request.episode.thumbnail,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            targetWidthPx = 1280,
            targetHeightPx = 720,
            crossfadeMs = 0,
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Ink.copy(alpha = 0.55f), Ink.copy(alpha = 0.94f), Ink),
                    ),
                ),
        )
        BackButton(onClick = onBack, modifier = Modifier.padding(24.dp))
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OrbitalLoader(size = 72.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                text = request.animeTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Episodio ${request.episode.number} · preparando stream HLS",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
private fun VideoPlayer(
    request: PlayRequest,
    info: PlaybackInfo,
    savedProgress: WatchProgress?,
    watched: Boolean,
    retryToken: Int,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onNext: (Episode) -> Unit,
    onSaveProgress: (WatchProgress) -> Unit,
    onToggleWatched: () -> Unit,
    onOpenWeb: (String) -> Unit,
) {
    val context = LocalContext.current
    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val serverFocus = remember { FocusRequester() }
    val exoPlayer = remember { ExoPlayer.Builder(context).build() }

    var isPlaying by remember { mutableStateOf(false) }
    var playWhenReady by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var ended by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsTick by remember { mutableIntStateOf(0) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var nextCountdown by remember { mutableIntStateOf(8) }
    var activeStream by remember(info.streamUrl) { mutableStateOf(info.streamUrl) }
    var activeServerName by remember(info.streamUrl) { mutableStateOf(info.server) }
    var activeReferer by remember(info.referer) { mutableStateOf(info.referer) }
    var serverPanelVisible by remember { mutableStateOf(false) }
    var pendingResume by remember { mutableLongStateOf(-1L) }

    val servers = remember(info) {
        info.servers.ifEmpty {
            listOf(PlaybackServer(info.server, streamUrl = info.streamUrl, detail = "HLS"))
        }
    }

    val currentRequest by rememberUpdatedState(request)
    val currentInfo by rememberUpdatedState(info)

    val currentIndex = request.episodes.indexOfFirst { it.url == request.episode.url }
    val nextEpisode = if (currentIndex >= 0) request.episodes.getOrNull(currentIndex + 1) else null

    fun save() {
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val durationNow = exoPlayer.duration.takeIf { it > 0L } ?: duration
        if (durationNow <= 0L) return
        onSaveProgress(
            WatchProgress(
                episodeUrl = currentRequest.episode.url,
                animeUrl = currentRequest.animeUrl,
                animeTitle = currentRequest.animeTitle,
                episodeNumber = currentRequest.episode.number,
                poster = currentRequest.poster,
                thumbnail = currentRequest.episode.thumbnail,
                positionMs = pos.coerceIn(0L, durationNow),
                durationMs = durationNow,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) runCatching { save() }
            }

            override fun onPlayWhenReadyChanged(playWhenReadyNow: Boolean, reason: Int) {
                playWhenReady = playWhenReadyNow
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                ended = state == Player.STATE_ENDED
                if (ended) {
                    position = duration
                    save()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                android.util.Log.e("AnimeViewer", "ExoPlayer error: ${error.errorCodeName}", error)
                playerError = error.message ?: "No se pudo reproducir el stream."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            runCatching { save() }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(activeStream, retryToken) {
        playerError = null
        isBuffering = true
        ended = false
        exoPlayer.stop()
        exoPlayer.clearMediaItems()

        val cookie = runCatching { CookieManager.getInstance().getCookie(activeStream) }
            .getOrNull()
        val origin = runCatching {
            java.net.URI(activeReferer).let { uri -> "${uri.scheme}://${uri.host}" }
        }.getOrDefault(activeReferer)
        val headers = buildMap {
            put("Referer", activeReferer)
            put("Origin", origin)
            put(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 12; Smart TV) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36",
            )
            if (!cookie.isNullOrBlank()) put("Cookie", cookie)
        }
        val dataSource = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(headers)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(25_000)
        val mediaItem = MediaItem.fromUri(activeStream)
        val source: MediaSource = if (activeStream.contains(".m3u8", true)) {
            HlsMediaSource.Factory(dataSource)
                .setAllowChunklessPreparation(true)
                .setLoadErrorHandlingPolicy(
                    androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(1),
                )
                .createMediaSource(mediaItem)
        } else {
            androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(dataSource)
                .setLoadErrorHandlingPolicy(
                    androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(1),
                )
                .createMediaSource(mediaItem)
        }
        exoPlayer.setMediaSource(source)
        exoPlayer.prepare()

        val resume = if (pendingResume >= 0L) pendingResume else savedProgress?.positionMs ?: 0L
        pendingResume = -1L
        if (resume > 5_000L) {
            exoPlayer.seekTo(resume)
        }
        position = resume
        exoPlayer.playWhenReady = true
    }

    // Solo refrescamos la posición mientras se ven los controles: con ellos ocultos,
    // recomponer el reproductor 2 veces por segundo solo roba CPU al decodificador.
    LaunchedEffect(exoPlayer, controlsVisible) {
        while (true) {
            position = exoPlayer.currentPosition.coerceAtLeast(0L)
            duration = exoPlayer.duration.coerceAtLeast(0L)
            if (!controlsVisible) break
            delay(500)
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            delay(5_000)
            if (exoPlayer.isPlaying) save()
        }
    }

    LaunchedEffect(controlsVisible, controlsTick, isPlaying, serverPanelVisible) {
        if (controlsVisible && isPlaying && !serverPanelVisible) {
            delay(6_500)
            controlsVisible = false
        }
    }

    LaunchedEffect(controlsVisible, serverPanelVisible) {
        delay(60)
        runCatching {
            when {
                serverPanelVisible -> serverFocus.requestFocus()
                controlsVisible -> playFocus.requestFocus()
                else -> rootFocus.requestFocus()
            }
        }
    }

    BackHandler(enabled = serverPanelVisible) {
        serverPanelVisible = false
    }

    LaunchedEffect(ended, nextEpisode?.url) {
        if (ended && nextEpisode != null) {
            nextCountdown = 8
            while (nextCountdown > 0 && ended) {
                delay(1_000)
                nextCountdown--
            }
            if (ended && nextCountdown == 0) {
                onNext(nextEpisode)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (serverPanelVisible) {
                    false
                } else if (event.type == KeyEventType.KeyDown) {
                    controlsTick++
                    // Teclas multimedia del control: funcionan siempre, con o sin controles.
                    val media = when (event.key) {
                        Key.MediaPlayPause -> {
                            exoPlayer.playWhenReady = !exoPlayer.playWhenReady; true
                        }
                        Key.MediaPlay -> {
                            exoPlayer.playWhenReady = true; true
                        }
                        Key.MediaPause, Key.MediaStop -> {
                            exoPlayer.playWhenReady = false; true
                        }
                        Key.MediaFastForward -> {
                            exoPlayer.seekTo(exoPlayer.currentPosition + 10_000); true
                        }
                        Key.MediaRewind -> {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000).coerceAtLeast(0L)); true
                        }
                        Key.MediaNext -> {
                            nextEpisode?.let(onNext); nextEpisode != null
                        }
                        else -> false
                    }
                    if (media) {
                        controlsVisible = true
                        return@onPreviewKeyEvent true
                    }
                    when {
                        !controlsVisible -> {
                            when (event.key) {
                                Key.DirectionCenter, Key.Enter -> {
                                    exoPlayer.playWhenReady = !exoPlayer.playWhenReady
                                    controlsVisible = true
                                    true
                                }
                                Key.DirectionLeft -> {
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000).coerceAtLeast(0L))
                                    controlsVisible = true
                                    true
                                }
                                Key.DirectionRight -> {
                                    exoPlayer.seekTo(exoPlayer.currentPosition + 10_000)
                                    controlsVisible = true
                                    true
                                }
                                Key.DirectionUp, Key.DirectionDown -> {
                                    controlsVisible = true
                                    true
                                }
                                else -> false
                            }
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        AndroidView(
            factory = { ctx ->
                (android.view.LayoutInflater.from(ctx)
                    .inflate(com.devstdio.animeviewer.R.layout.view_player, null) as PlayerView).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    player = exoPlayer
                }
            },
            update = { view -> view.player = exoPlayer },
            modifier = Modifier.fillMaxSize(),
        )

        if (isBuffering && !ended && playerError == null) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(68.dp),
                contentAlignment = Alignment.Center,
            ) {
                OrbitalLoader(size = 56.dp)
            }
        }

        if (playerError != null) {
            Box(Modifier.fillMaxSize().background(Ink.copy(alpha = 0.92f))) {
                ErrorPanel(
                    message = playerError ?: "Error de reproducción",
                    onRetry = onRetry,
                    secondaryLabel = "Servidores",
                    onSecondary = {
                        controlsVisible = true
                        serverPanelVisible = true
                    },
                )
                BackButton(onClick = onBack, modifier = Modifier.padding(24.dp))
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize()) {
                // Dos franjas (arriba/abajo) en vez de un degradado sobre todo el video.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Ink.copy(alpha = 0.85f), Color.Transparent))),
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Ink.copy(alpha = 0.94f)))),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackButton(onClick = onBack)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = request.animeTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Episodio ${request.episode.number}  ·  $activeServerName",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                    Text(
                        text = "${formatTime(position)}  /  ${formatTime(duration)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 36.dp, vertical = 26.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatTime(position),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.width(12.dp))
                        Box(
                            Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.22f)),
                        ) {
                            val fraction = if (duration > 0) position.toFloat() / duration else 0f
                            Box(
                                Modifier
                                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                    .height(5.dp)
                                    .background(Accent),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = formatTime(duration),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ControlButton(
                            icon = if (playWhenReady) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            description = if (playWhenReady) "Pausar" else "Reproducir",
                            modifier = Modifier.focusRequester(playFocus),
                            filled = true,
                            onClick = {
                                exoPlayer.playWhenReady = !exoPlayer.playWhenReady
                                controlsTick++
                            },
                        )
                        ControlButton(
                            icon = Icons.Rounded.Replay10,
                            description = "Retroceder 10 segundos",
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000).coerceAtLeast(0L))
                                controlsTick++
                            },
                        )
                        ControlButton(
                            icon = Icons.Rounded.Forward10,
                            description = "Avanzar 10 segundos",
                            onClick = {
                                exoPlayer.seekTo(exoPlayer.currentPosition + 10_000)
                                controlsTick++
                            },
                        )
                        AppButton(
                            text = "Intro +1:30",
                            onClick = {
                                val target = exoPlayer.currentPosition + 90_000L
                                val limit = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                exoPlayer.seekTo(target.coerceAtMost(limit))
                                controlsTick++
                            },
                            icon = Icons.Rounded.FastForward,
                            primary = false,
                            scrollOnFocus = false,
                        )
                        AppButton(
                            text = if (watched) "Visto" else "Marcar visto",
                            onClick = onToggleWatched,
                            icon = Icons.Rounded.CheckCircle,
                            primary = watched,
                            scrollOnFocus = false,
                        )
                        AppButton(
                            text = "Servidores",
                            onClick = {
                                controlsVisible = true
                                serverPanelVisible = true
                            },
                            icon = Icons.Rounded.Dns,
                            primary = false,
                            scrollOnFocus = false,
                        )
                        if (nextEpisode != null) {
                            ControlButton(
                                icon = Icons.Rounded.SkipNext,
                                description = "Siguiente episodio",
                                onClick = { onNext(nextEpisode) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "OK · ◀▶ 10 s",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                    }
                }

                if (ended) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Ink.copy(alpha = 0.92f))
                            .padding(28.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (nextEpisode != null) "Siguiente episodio" else "Fin del episodio",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (nextEpisode != null) {
                                    "Episodio ${nextEpisode.number} en $nextCountdown s"
                                } else {
                                    "Has terminado este episodio."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (nextEpisode != null) {
                                    AppButton(
                                        text = "Ver ahora",
                                        onClick = { onNext(nextEpisode) },
                                        icon = Icons.Rounded.PlayArrow,
                                    )
                                }
                                AppButton(
                                    text = "Volver",
                                    onClick = onBack,
                                    primary = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = serverPanelVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Ink.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .width(480.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF121219))
                        .padding(20.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Servidores",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${servers.size} opciones",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(
                        modifier = Modifier.height(350.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(servers.size) { index ->
                            val server = servers[index]
                            val isActive = !server.isExternal && server.name == activeServerName
                            AppButton(
                                text = buildString {
                                    append(server.name)
                                    server.detail?.let { append("  ·  ").append(it) }
                                    if (server.isExternal) append("  ·  navegador")
                                },
                                onClick = {
                                    if (server.isExternal) {
                                        serverPanelVisible = false
                                        onOpenWeb(server.externalUrl.orEmpty())
                                    } else {
                                        pendingResume = exoPlayer.currentPosition
                                        activeStream = server.streamUrl.orEmpty()
                                        activeServerName = server.name
                                        activeReferer = server.referer ?: info.referer
                                        serverPanelVisible = false
                                        controlsVisible = true
                                    }
                                },
                                primary = isActive,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (index == 0) Modifier.focusRequester(serverFocus) else Modifier,
                                    ),
                                scrollOnFocus = false,
                            )
                        }
                        item {
                            AppButton(
                                text = "Abrir página del episodio",
                                onClick = {
                                    serverPanelVisible = false
                                    onOpenWeb(info.pageUrl)
                                },
                                primary = false,
                                modifier = Modifier.fillMaxWidth(),
                                scrollOnFocus = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
) {
    androidx.tv.material3.Surface(
        onClick = onClick,
        modifier = modifier,
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(CircleShape),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
            containerColor = if (filled) Accent else Color.White.copy(alpha = 0.14f),
            contentColor = TextPrimary,
            focusedContainerColor = TextPrimary,
            focusedContentColor = Ink,
        ),
        scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        glow = androidx.tv.material3.ClickableSurfaceDefaults.glow(
            focusedGlow = androidx.tv.material3.Glow.None,
        ),
    ) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            Icon(icon, description, Modifier.size(22.dp))
        }
    }
}

@Composable
private fun ExternalWebPlayer(
    url: String,
    title: String,
    onClose: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }

    BackHandler { onClose() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 12; Smart TV) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
                    webViewClient = WebViewClient()
                    webChromeClient = WebChromeClient()
                    setBackgroundColor(android.graphics.Color.BLACK)
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    loadUrl(url)
                    webView = this
                }
            },
            update = { webView = it },
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Ink.copy(alpha = 0.96f), Ink.copy(alpha = 0.72f), Color.Transparent),
                    ),
                )
                .padding(horizontal = 24.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackButton(onClick = onClose)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Navegador · $title",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Servidor externo. Atrás vuelve al reproductor.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
                AppButton(
                    text = "Volver al player",
                    onClick = onClose,
                    primary = false,
                    scrollOnFocus = false,
                )
            }
        }
        Text(
            text = url,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted.copy(alpha = 0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Ink.copy(alpha = 0.65f))
                .padding(horizontal = 18.dp, vertical = 6.dp),
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
        }
    }
}

private fun formatTime(millis: Long): String {
    val total = (millis / 1000).coerceAtLeast(0)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
