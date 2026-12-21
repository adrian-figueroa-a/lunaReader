package com.lector.epubcomics.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import com.lector.epubcomics.MainActivity
import com.lector.epubcomics.R
import com.lector.epubcomics.core.database.BookDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

class CurrentReadingWidgetProvider : AppWidgetProvider() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun bookDao(): BookDao
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    WidgetEntryPoint::class.java
                )
                val latestBook = runCatching { entryPoint.bookDao().getMostRecentBook() }.getOrNull()

                for (appWidgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_current_reading)
                    if (latestBook != null) {
                        val pct = (latestBook.progressPercent * 100f).roundToInt()
                        views.setTextViewText(R.id.widget_title, latestBook.title)
                        views.setTextViewText(
                            R.id.widget_subtitle,
                            "${latestBook.format.name} · $pct% leído"
                        )
                        val coverBmp = latestBook.coverPath?.let { decodeSmallCover(it) }
                        if (coverBmp != null) {
                            views.setImageViewBitmap(R.id.widget_cover, coverBmp)
                        } else {
                            views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)
                        }

                        val openIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(MainActivity.EXTRA_WIDGET_BOOK_ID, latestBook.id)
                            putExtra(MainActivity.EXTRA_WIDGET_BOOK_FORMAT, latestBook.format.name)
                        }
                        val pi = PendingIntent.getActivity(
                            context,
                            appWidgetId,
                            openIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.widget_root, pi)
                    } else {
                        views.setTextViewText(R.id.widget_title, "lunaReader")
                        views.setTextViewText(R.id.widget_subtitle, "Toca para abrir tu biblioteca")
                        views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)

                        val openIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        val pi = PendingIntent.getActivity(
                            context,
                            appWidgetId,
                            openIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.widget_root, pi)
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun decodeSmallCover(path: String): Bitmap? {
        return runCatching {
            val f = File(path)
            if (!f.exists()) return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 160) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(path, opts)
        }.getOrNull()
    }

    companion object {
        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, CurrentReadingWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                val intent = Intent(context, CurrentReadingWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
