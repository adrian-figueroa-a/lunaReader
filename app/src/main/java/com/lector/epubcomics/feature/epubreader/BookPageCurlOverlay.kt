package com.lector.epubcomics.feature.epubreader

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.lector.epubcomics.core.reader.epub.PageAnimationMode
import org.readium.r2.navigator.preferences.Theme
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

fun captureViewSnapshot(view: View?, backgroundColorArgb: Int): ImageBitmap? {
    if (view == null || view.width <= 0 || view.height <= 0) return null
    return runCatching {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        canvas.drawColor(backgroundColorArgb)
        view.draw(canvas)
        bitmap.asImageBitmap()
    }.getOrNull()
}

@Composable
fun BookPageCurlOverlay(
    snapshot: ImageBitmap,
    progress: Float,
    forward: Boolean,
    mode: PageAnimationMode,
    theme: Theme?,
    contentTopOffsetPx: Int = 0,
    readerBgColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val p = progress.coerceIn(0f, 1f)
    val paperBackColor = when (theme) {
        Theme.DARK -> Color(0xFF262626)
        Theme.SEPIA -> Color(0xFFE7DCC1)
        else -> Color(0xFFF3F1EC)
    }
    val highlightColor = when (theme) {
        Theme.DARK -> Color.White.copy(alpha = 0.14f)
        else -> Color.White.copy(alpha = 0.65f)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val snapSize = IntSize(snapshot.width, snapshot.height)

        if (mode == PageAnimationMode.SLIDE) {
            val offsetX = if (forward) (-w * p).roundToInt() else (w * p).roundToInt()
            drawRect(
                color = readerBgColor,
                topLeft = Offset(offsetX.toFloat(), 0f),
                size = Size(w, h)
            )
            drawImage(
                image = snapshot,
                dstOffset = IntOffset(offsetX, contentTopOffsetPx),
                dstSize = snapSize
            )
            // Sombra suave en el borde de la página que se desliza
            val shadowW = w * 0.08f
            val shadowLeft = if (forward) (w + offsetX) else (offsetX - shadowW)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = if (forward) {
                        listOf(Color.Black.copy(alpha = 0.25f * (1f - p)), Color.Transparent)
                    } else {
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f * (1f - p)))
                    },
                    startX = shadowLeft,
                    endX = shadowLeft + shadowW
                ),
                topLeft = Offset(shadowLeft, 0f),
                size = Size(shadowW, h)
            )
            return@Canvas
        }

        // Efecto tipo Google Play Books (hoja curvándose sobre la página siguiente)
        val curveBell = sin(p * PI).toFloat().coerceIn(0f, 1f)
        val foldWidth = (w * 0.14f * curveBell + w * 0.03f).coerceAtLeast(16f)
        val shadowWidth = foldWidth * 1.45f
        val castAlpha = 0.36f * (1f - p * 0.45f)

        if (forward) {
            // La hoja actual se levanta de derecha a izquierda descubriendo la página siguiente
            val curlX = (w + foldWidth) * (1f - p) - foldWidth

            // 1) Parte aún visible de la hoja anterior (sin estirar el snapshot)
            if (curlX > 0f) {
                clipRect(left = 0f, top = 0f, right = curlX.coerceAtMost(w), bottom = h) {
                    drawRect(color = readerBgColor, size = Size(w, h))
                    drawImage(
                        image = snapshot,
                        dstOffset = IntOffset(0, contentTopOffsetPx),
                        dstSize = snapSize
                    )
                }
            }

            // 2) Sombra proyectada sobre la nueva página debajo
            val shadowStart = curlX.coerceAtLeast(0f)
            val shadowEnd = (curlX + shadowWidth).coerceAtMost(w)
            if (shadowEnd > shadowStart) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = castAlpha),
                            Color.Black.copy(alpha = castAlpha * 0.35f),
                            Color.Transparent
                        ),
                        startX = curlX,
                        endX = curlX + shadowWidth
                    ),
                    topLeft = Offset(shadowStart, 0f),
                    size = Size(shadowEnd - shadowStart, h)
                )
            }

            // 3) Reverso curvado de la hoja que gira (cilindro de papel con brillo y pliegue)
            val foldLeft = (curlX - foldWidth).coerceAtLeast(0f)
            val foldRight = curlX.coerceAtMost(w)
            if (foldRight > foldLeft) {
                // Base del reverso del papel
                drawRect(
                    color = paperBackColor,
                    topLeft = Offset(foldLeft, 0f),
                    size = Size(foldRight - foldLeft, h)
                )
                // Iluminación cilíndrica de hoja doblada
                drawRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.22f),
                            0.35f to highlightColor,
                            0.72f to Color.Black.copy(alpha = 0.08f),
                            1.0f to Color.Black.copy(alpha = 0.30f)
                        ),
                        startX = curlX - foldWidth,
                        endX = curlX
                    ),
                    topLeft = Offset(foldLeft, 0f),
                    size = Size(foldRight - foldLeft, h)
                )
            }
        } else {
            // Retroceso: la hoja actual se despega de izquierda a derecha descubriendo la anterior
            val curlX = (w + foldWidth) * p

            // 1) Parte aún visible de la hoja actual (a la derecha del pliegue, sin estirar)
            if (curlX < w) {
                clipRect(left = curlX.coerceAtLeast(0f), top = 0f, right = w, bottom = h) {
                    drawRect(color = readerBgColor, size = Size(w, h))
                    drawImage(
                        image = snapshot,
                        dstOffset = IntOffset(0, contentTopOffsetPx),
                        dstSize = snapSize
                    )
                }
            }

            // 2) Sombra proyectada a la izquierda sobre la página anterior
            val shadowStart = (curlX - shadowWidth).coerceAtLeast(0f)
            val shadowEnd = curlX.coerceAtMost(w)
            if (shadowEnd > shadowStart) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = castAlpha * 0.35f),
                            Color.Black.copy(alpha = castAlpha)
                        ),
                        startX = curlX - shadowWidth,
                        endX = curlX
                    ),
                    topLeft = Offset(shadowStart, 0f),
                    size = Size(shadowEnd - shadowStart, h)
                )
            }

            // 3) Reverso curvado de la hoja
            val foldLeft = curlX.coerceAtLeast(0f)
            val foldRight = (curlX + foldWidth).coerceAtMost(w)
            if (foldRight > foldLeft) {
                drawRect(
                    color = paperBackColor,
                    topLeft = Offset(foldLeft, 0f),
                    size = Size(foldRight - foldLeft, h)
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.30f),
                            0.28f to Color.Black.copy(alpha = 0.08f),
                            0.65f to highlightColor,
                            1.0f to Color.Black.copy(alpha = 0.22f)
                        ),
                        startX = curlX,
                        endX = curlX + foldWidth
                    ),
                    topLeft = Offset(foldLeft, 0f),
                    size = Size(foldRight - foldLeft, h)
                )
            }
        }
    }
}
