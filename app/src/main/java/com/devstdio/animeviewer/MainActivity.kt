package com.devstdio.animeviewer

import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.tv.material3.ExperimentalTvMaterial3Api
import com.devstdio.animeviewer.ui.AnimeViewerApp
import com.devstdio.animeviewer.ui.theme.AnimeViewerTheme

class MainActivity : ComponentActivity() {

    /** Búsqueda que llega desde el asistente o la búsqueda global de la TV. */
    val externalQuery = mutableStateOf<String?>(null)

    /** Lo registra la UI: el botón de búsqueda del control abre la pantalla Buscar. */
    var onSearchKey: (() -> Unit)? = null

    @OptIn(ExperimentalTvMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        handleSearchIntent(intent)
        setContent {
            AnimeViewerTheme {
                AnimeViewerApp(
                    initialEpisodeUrl = intent.getStringExtra("episode_url"),
                    initialAnimeUrl = intent.getStringExtra("anime_url"),
                    initialAnimeTitle = intent.getStringExtra("anime_title"),
                    initialProvider = intent.getStringExtra("provider"),
                    initialScreen = intent.getStringExtra("screen"),
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSearchIntent(intent)
    }

    private fun handleSearchIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEARCH) {
            intent.getStringExtra(SearchManager.QUERY)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { externalQuery.value = it }
        }
    }

    /** Botón de búsqueda del control remoto: abre Buscar dentro de la app. */
    override fun onSearchRequested(): Boolean {
        val search = onSearchKey ?: return super.onSearchRequested()
        search()
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_SEARCH) {
            val search = onSearchKey
            if (search != null) {
                if (event?.repeatCount == 0) search()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
