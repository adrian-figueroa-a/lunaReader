package com.lector.epubcomics

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.allowRgb565
import coil3.request.crossfade
import dagger.hilt.android.HiltAndroidApp
import java.io.File

@HiltAndroidApp
class LectorApplication : Application(), SingletonImageLoader.Factory {

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    // Acotar caché en RAM al 15% para funcionar fluido en e-readers de 2-3 GB
                    .maxSizePercent(context, 0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(128L * 1024 * 1024) // 128 MB máximo
                    .build()
            }
            // RGB_565 reduce a la mitad el consumo de RAM por portada/página
            .allowRgb565(true)
            .crossfade(false)
            .build()
    }
}
