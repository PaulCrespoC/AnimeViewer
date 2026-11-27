package com.devstdio.animeviewer

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

/**
 * Configura Coil para TVs de gama baja (2 GB de RAM, GPU Mali):
 * - RGB_565 en imágenes opacas: la mitad de memoria y de ancho de banda al subir texturas.
 * - Sin crossfade global: cada fundido obliga a dibujar dos imágenes por tarjeta.
 * - Caché en disco generosa para que volver a una pantalla no vuelva a descargar.
 */
class AnimeViewerApplication : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .allowRgb565(true)
        .crossfade(false)
        .respectCacheHeaders(false)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.20)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(160L * 1024 * 1024)
                .build()
        }
        .build()
}
