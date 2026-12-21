package com.lector.epubcomics.core.reader.comic

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfPageRenderer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val renderMutex = Mutex()

    suspend fun getPageCount(uri: Uri): Int = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        renderer.pageCount
                    }
                } ?: 0
            }.getOrDefault(0)
        }
    }

    suspend fun extractCover(uri: Uri, bookId: String): String? = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            runCatching {
                val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
                val targetFile = File(coversDir, "$bookId.jpg")
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount <= 0) return@withLock null
                        renderer.openPage(0).use { page ->
                            val rawW = page.width.coerceAtLeast(1)
                            val rawH = page.height.coerceAtLeast(1)
                            val scale = minOf(
                                (420f / rawW).coerceIn(0.25f, 2f),
                                840f / rawH
                            ).coerceAtLeast(0.1f)
                            val w = (rawW * scale).toInt().coerceIn(1, 640)
                            val h = (rawH * scale).toInt().coerceIn(1, 960)
                            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bitmap).drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            targetFile.outputStream().use { out ->
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                            }
                            bitmap.recycle()
                            targetFile.absolutePath
                        }
                    }
                }
            }.getOrNull()
        }
    }

    suspend fun renderPage(uri: Uri, bookId: String, pageIndex: Int): File? = withContext(Dispatchers.IO) {
        val pdfCacheRoot = File(context.cacheDir, "pdf").apply { mkdirs() }
        val cacheDir = File(pdfCacheRoot, bookId).apply { mkdirs() }
        val cachedFile = File(cacheDir, "page_%05d.jpg".format(pageIndex))
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            cacheDir.setLastModified(System.currentTimeMillis())
            return@withContext cachedFile
        }

        renderMutex.withLock {
            if (cachedFile.exists() && cachedFile.length() > 0L) {
                return@withLock cachedFile
            }
            pruneCacheIfNeeded(pdfCacheRoot, excludeDirName = bookId)
            runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex !in 0 until renderer.pageCount) return@withLock null
                        renderer.openPage(pageIndex).use { page ->
                            val rawW = page.width.coerceAtLeast(1)
                            val rawH = page.height.coerceAtLeast(1)
                            // Resolución adaptativa según pantalla y RAM disponible (ideal para e-readers)
                            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                            val isLowRam = am?.isLowRamDevice == true
                            val screenW = context.resources.displayMetrics.widthPixels.coerceAtLeast(720)
                            val maxTargetW = if (isLowRam) 1080f else 1600f
                            val targetWidth = screenW.toFloat().coerceIn(720f, maxTargetW)
                            val maxH = if (isLowRam) 2400f else 4096f

                            val scaleByW = (targetWidth / rawW).coerceIn(0.25f, 3f)
                            val scaleByH = maxH / rawH
                            val scale = minOf(scaleByW, scaleByH).coerceAtLeast(0.1f)
                            val w = (rawW * scale).toInt().coerceIn(1, maxTargetW.toInt())
                            val h = (rawH * scale).toInt().coerceIn(1, maxH.toInt())

                            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bitmap).drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            // JPEG 88% ocupa ~10x menos espacio que PNG y escribe mucho más rápido en eMMC
                            cachedFile.outputStream().use { out ->
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                            }
                            bitmap.recycle()
                            cachedFile
                        }
                    }
                }
            }.getOrNull()
        }
    }

    private fun pruneCacheIfNeeded(cacheRoot: File, excludeDirName: String) {
        runCatching {
            val dirs = cacheRoot.listFiles()?.filter { it.isDirectory } ?: return
            var totalBytes = dirs.sumOf { dirSize(it) }
            if (totalBytes <= MAX_PDF_CACHE_BYTES) return
            val ordered = dirs
                .filter { it.name != excludeDirName }
                .sortedBy { it.lastModified() }
            for (dir in ordered) {
                if (totalBytes <= MAX_PDF_CACHE_BYTES * 0.7) break
                val size = dirSize(dir)
                dir.deleteRecursively()
                totalBytes -= size
            }
        }
    }

    private fun dirSize(dir: File): Long {
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    companion object {
        private const val MAX_PDF_CACHE_BYTES = 150L * 1024 * 1024 // 150 MB
    }
}
