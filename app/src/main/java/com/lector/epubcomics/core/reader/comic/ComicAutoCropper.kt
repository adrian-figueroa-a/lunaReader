package com.lector.epubcomics.core.reader.comic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Recorta automáticamente los márgenes blancos sobrantes de páginas de cómics, manga y PDF
 * usando un muestreo rápido para no penalizar CPU/RAM.
 */
@Singleton
class ComicAutoCropper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun getCroppedFile(source: File): File = withContext(Dispatchers.IO) {
        if (!source.exists() || source.length() <= 0L) return@withContext source
        val cropCacheDir = File(context.cacheDir, "cropped").apply { mkdirs() }
        val key = "${source.parentFile?.name.orEmpty()}_${source.nameWithoutExtension}_${source.length()}"
        val cached = File(cropCacheDir, "$key.jpg")
        if (cached.exists() && cached.length() > 0L) return@withContext cached

        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            val fullW = bounds.outWidth
            val fullH = bounds.outHeight
            if (fullW < 100 || fullH < 100) return@runCatching source

            // Muestreo rápido 1/4 para localizar bordes sin consumir RAM
            val sample = 4
            val smallOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val small = BitmapFactory.decodeFile(source.absolutePath, smallOpts) ?: return@runCatching source
            val sw = small.width
            val sh = small.height

            var minX = sw
            var minY = sh
            var maxX = 0
            var maxY = 0
            var foundContent = false

            for (y in 0 until sh step 2) {
                for (x in 0 until sw step 2) {
                    val px = small.getPixel(x, y)
                    if (!isNearWhite(px)) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                        foundContent = true
                    }
                }
            }
            small.recycle()

            if (!foundContent || maxX <= minX || maxY <= minY) return@runCatching source

            val scaleX = fullW.toFloat() / sw.toFloat()
            val scaleY = fullH.toFloat() / sh.toFloat()
            val padX = (fullW * 0.015f).toInt()
            val padY = (fullH * 0.015f).toInt()

            val cropLeft = ((minX * scaleX).toInt() - padX).coerceIn(0, fullW - 1)
            val cropTop = ((minY * scaleY).toInt() - padY).coerceIn(0, fullH - 1)
            val cropRight = ((maxX * scaleX).toInt() + padX).coerceIn(cropLeft + 1, fullW)
            val cropBottom = ((maxY * scaleY).toInt() + padY).coerceIn(cropTop + 1, fullH)

            val cropW = cropRight - cropLeft
            val cropH = cropBottom - cropTop
            // Si el recorte ahorra menos de 5% en ancho y alto, devolver original
            if (cropW > fullW * 0.95f && cropH > fullH * 0.95f) return@runCatching source

            val fullOpts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
            val fullBmp = BitmapFactory.decodeFile(source.absolutePath, fullOpts) ?: return@runCatching source
            try {
                val safeW = cropW.coerceAtMost(fullBmp.width - cropLeft)
                val safeH = cropH.coerceAtMost(fullBmp.height - cropTop)
                if (safeW <= 50 || safeH <= 50) return@runCatching source
                val cropped = Bitmap.createBitmap(fullBmp, cropLeft, cropTop, safeW, safeH)
                try {
                    cached.outputStream().use { out ->
                        cropped.compress(Bitmap.CompressFormat.JPEG, 90, out)
                    }
                } finally {
                    cropped.recycle()
                }
            } finally {
                fullBmp.recycle()
            }

            if (cached.exists() && cached.length() > 0L) cached else source
        }.getOrDefault(source)
    }

    private fun isNearWhite(pixel: Int): Boolean {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        return r >= 240 && g >= 240 && b >= 240
    }
}
