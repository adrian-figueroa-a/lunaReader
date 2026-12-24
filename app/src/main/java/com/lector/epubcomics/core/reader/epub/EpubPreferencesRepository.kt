package com.lector.epubcomics.core.reader.epub

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Color as ReadiumColor
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.TextAlign
import org.readium.r2.navigator.preferences.Theme
import javax.inject.Inject
import javax.inject.Singleton

private val Context.epubDataStore: DataStore<Preferences> by preferencesDataStore(name = "epub_prefs")

enum class ReaderFontOption(val label: String, val fontFamily: FontFamily?) {
    ORIGINAL("Original", null),
    SERIF("Serif", FontFamily.SERIF),
    SANS_SERIF("Sans Serif", FontFamily.SANS_SERIF),
    MONOSPACE("Monospace", FontFamily.MONOSPACE),
    IA_WRITER("iA Writer", FontFamily.IA_WRITER_DUOSPACE),
    OPEN_DYSLEXIC("OpenDyslexic", FontFamily.OPEN_DYSLEXIC)
}

enum class PageAnimationMode(val label: String) {
    BOOK_3D("Hoja de libro"),
    SLIDE("Deslizar"),
    NONE("Sin animación")
}

enum class OrientationLock(val label: String) {
    AUTO("Auto"),
    PORTRAIT("Vertical"),
    LANDSCAPE("Horizontal")
}

enum class ReaderTextAlignOption(val label: String, val textAlign: TextAlign?) {
    ORIGINAL("Original", null),
    JUSTIFY("Justificado", TextAlign.JUSTIFY),
    LEFT("Izquierda", TextAlign.LEFT)
}

enum class ProgressDisplayMode(val label: String) {
    PERCENTAGE("Porcentaje (%)"),
    PAGE_NUMBER("Página del libro"),
    REMAINING_PAGES("Páginas restantes"),
    REMAINING_TIME("Tiempo restante")
}

data class ReaderSettingsState(
    val epubPreferences: EpubPreferences = EpubPreferences(),
    val fontOption: ReaderFontOption = ReaderFontOption.ORIGINAL,
    val textAlignOption: ReaderTextAlignOption = ReaderTextAlignOption.ORIGINAL,
    val pageAnimation: PageAnimationMode = PageAnimationMode.BOOK_3D,
    val pageAnimationDurationMs: Int = 850,
    val progressDisplayMode: ProgressDisplayMode = ProgressDisplayMode.PERCENTAGE,
    val orientationLock: OrientationLock = OrientationLock.AUTO,
    val keepScreenOn: Boolean = false,
    val volumeKeysTurnPage: Boolean = true,
    val brightness: Float = -1f // -1f = brillo del sistema
)

@Singleton
class EpubPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val FONT_SIZE = doublePreferencesKey("font_size")
        val SCROLL = booleanPreferencesKey("scroll")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val LINE_HEIGHT = doublePreferencesKey("line_height")
        val PAGE_MARGINS = doublePreferencesKey("page_margins")
        val TEXT_ALIGN = stringPreferencesKey("text_align")
        val HYPHENS = booleanPreferencesKey("hyphens")
        val PAGE_ANIMATION = stringPreferencesKey("page_animation")
        val PAGE_ANIMATION_DURATION = intPreferencesKey("page_animation_duration")
        val PROGRESS_DISPLAY_MODE = stringPreferencesKey("progress_display_mode")
        val ORIENTATION_LOCK = stringPreferencesKey("orientation_lock")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val VOLUME_KEYS = booleanPreferencesKey("volume_keys")
        val BRIGHTNESS = floatPreferencesKey("brightness")
    }

    val settings: Flow<ReaderSettingsState> = context.epubDataStore.data.map { prefs ->
        val theme = when (prefs[Keys.THEME]) {
            Theme.DARK.name -> Theme.DARK
            Theme.SEPIA.name -> Theme.SEPIA
            else -> Theme.LIGHT
        }
        val fontSize = prefs[Keys.FONT_SIZE] ?: 1.0
        val scroll = prefs[Keys.SCROLL] ?: false
        val fontOption = prefs[Keys.FONT_FAMILY]?.let { name ->
            ReaderFontOption.entries.firstOrNull { it.name == name }
        } ?: ReaderFontOption.ORIGINAL
        val lineHeight = prefs[Keys.LINE_HEIGHT] ?: 1.3
        val pageMargins = prefs[Keys.PAGE_MARGINS] ?: 1.0
        val textAlignOption = prefs[Keys.TEXT_ALIGN]?.let { name ->
            ReaderTextAlignOption.entries.firstOrNull { it.name == name }
        } ?: ReaderTextAlignOption.ORIGINAL
        val hyphens = prefs[Keys.HYPHENS]
        val pageAnimation = prefs[Keys.PAGE_ANIMATION]?.let { name ->
            PageAnimationMode.entries.firstOrNull { it.name == name }
        } ?: PageAnimationMode.BOOK_3D
        val pageAnimationDurationMs = (prefs[Keys.PAGE_ANIMATION_DURATION] ?: 850).coerceIn(250, 1400)
        val progressDisplayMode = prefs[Keys.PROGRESS_DISPLAY_MODE]?.let { name ->
            ProgressDisplayMode.entries.firstOrNull { it.name == name }
        } ?: ProgressDisplayMode.PERCENTAGE
        val orientationLock = prefs[Keys.ORIENTATION_LOCK]?.let { name ->
            OrientationLock.entries.firstOrNull { it.name == name }
        } ?: OrientationLock.AUTO
        val keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false
        val volumeKeys = prefs[Keys.VOLUME_KEYS] ?: true
        val brightness = prefs[Keys.BRIGHTNESS] ?: -1f

        val needsCustomStyles = fontOption.fontFamily != null ||
            textAlignOption.textAlign != null ||
            hyphens != null

        val bgColor = when (theme) {
            Theme.DARK -> ReadiumColor(0xFF000000.toInt())
            Theme.SEPIA -> ReadiumColor(0xFFF4ECD8.toInt())
            else -> ReadiumColor(0xFFFFFFFF.toInt())
        }

        val epubPrefs = EpubPreferences(
            theme = theme,
            backgroundColor = bgColor,
            fontSize = fontSize,
            scroll = scroll,
            fontFamily = fontOption.fontFamily,
            lineHeight = lineHeight,
            pageMargins = pageMargins,
            textAlign = textAlignOption.textAlign,
            hyphens = hyphens,
            publisherStyles = if (needsCustomStyles) false else null
        )

        ReaderSettingsState(
            epubPreferences = epubPrefs,
            fontOption = fontOption,
            textAlignOption = textAlignOption,
            pageAnimation = pageAnimation,
            pageAnimationDurationMs = pageAnimationDurationMs,
            progressDisplayMode = progressDisplayMode,
            orientationLock = orientationLock,
            keepScreenOn = keepScreenOn,
            volumeKeysTurnPage = volumeKeys,
            brightness = brightness
        )
    }

    suspend fun updateTheme(theme: Theme) {
        context.epubDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun updateFontSize(fontSize: Double) {
        context.epubDataStore.edit { it[Keys.FONT_SIZE] = fontSize.coerceIn(0.6, 2.5) }
    }

    suspend fun updateScroll(scroll: Boolean) {
        context.epubDataStore.edit { it[Keys.SCROLL] = scroll }
    }

    suspend fun updateFontOption(option: ReaderFontOption) {
        context.epubDataStore.edit { it[Keys.FONT_FAMILY] = option.name }
    }

    suspend fun updateLineHeight(lineHeight: Double) {
        context.epubDataStore.edit { it[Keys.LINE_HEIGHT] = lineHeight.coerceIn(1.0, 2.2) }
    }

    suspend fun updatePageMargins(margins: Double) {
        context.epubDataStore.edit { it[Keys.PAGE_MARGINS] = margins.coerceIn(0.4, 2.5) }
    }

    suspend fun updateTextAlign(option: ReaderTextAlignOption) {
        context.epubDataStore.edit { it[Keys.TEXT_ALIGN] = option.name }
    }

    suspend fun updateHyphens(enabled: Boolean) {
        context.epubDataStore.edit { it[Keys.HYPHENS] = enabled }
    }

    suspend fun updatePageAnimation(mode: PageAnimationMode) {
        context.epubDataStore.edit { it[Keys.PAGE_ANIMATION] = mode.name }
    }

    suspend fun updatePageAnimationDuration(durationMs: Int) {
        context.epubDataStore.edit { it[Keys.PAGE_ANIMATION_DURATION] = durationMs.coerceIn(250, 1400) }
    }

    suspend fun updateProgressDisplayMode(mode: ProgressDisplayMode) {
        context.epubDataStore.edit { it[Keys.PROGRESS_DISPLAY_MODE] = mode.name }
    }

    suspend fun updateOrientationLock(lock: OrientationLock) {
        context.epubDataStore.edit { it[Keys.ORIENTATION_LOCK] = lock.name }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.epubDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun updateVolumeKeys(enabled: Boolean) {
        context.epubDataStore.edit { it[Keys.VOLUME_KEYS] = enabled }
    }

    suspend fun updateBrightness(brightness: Float) {
        context.epubDataStore.edit { it[Keys.BRIGHTNESS] = brightness }
    }
}
