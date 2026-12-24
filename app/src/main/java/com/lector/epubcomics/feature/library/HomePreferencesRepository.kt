package com.lector.epubcomics.feature.library

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lector.epubcomics.core.database.DailyReadingDao
import com.lector.epubcomics.core.model.ContentCategory
import com.lector.epubcomics.core.reader.epub.ProgressDisplayMode
import com.lector.epubcomics.core.ui.theme.AppColorPalette
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val Context.homeDataStore: DataStore<Preferences> by preferencesDataStore(name = "home_prefs")

enum class HomeLayoutMode(val label: String) {
    GALLERY("Galería"),
    GRID("Cuadrícula")
}

enum class BibliotecaViewMode(val label: String) {
    COLLECTIONS("Colecciones"),
    FOLDERS("Carpetas"),
    GRID("Cuadrícula"),
    LIST("Lista"),
    CAROUSEL("Carrusel")
}

enum class ThumbnailSize(val label: String, val columns: Int) {
    SMALL("Pequeño", 4),
    MEDIUM("Mediano", 3),
    LARGE("Grande", 2)
}

enum class AppThemeMode(val label: String) {
    SYSTEM("Automático"),
    LIGHT("Claro"),
    DARK("Oscuro"),
    AMOLED("AMOLED")
}

enum class AppLanguage(val label: String, val tag: String) {
    SPANISH("Español", "es"),
    ENGLISH("English", "en")
}

enum class ComicScrollSpeed(val label: String, val durationMs: Int) {
    SLOW("Lenta", 750),
    NORMAL("Normal", 420),
    FAST("Rápida", 200)
}

data class HomeSettings(
    val readingLimit: Int = 10, // 0 = Todos
    val layoutMode: HomeLayoutMode = HomeLayoutMode.GALLERY,
    val homeGridColumns: Int = 3,
    val homeCoverSize: ThumbnailSize = ThumbnailSize.MEDIUM,
    val bookViewMode: BibliotecaViewMode = BibliotecaViewMode.LIST,
    val comicViewMode: BibliotecaViewMode = BibliotecaViewMode.COLLECTIONS,
    val mangaViewMode: BibliotecaViewMode = BibliotecaViewMode.COLLECTIONS,
    val bookThumbnailSize: ThumbnailSize = ThumbnailSize.MEDIUM,
    val comicThumbnailSize: ThumbnailSize = ThumbnailSize.MEDIUM,
    val mangaThumbnailSize: ThumbnailSize = ThumbnailSize.MEDIUM,
    val bookSort: LibrarySort = LibrarySort.RECENT,
    val comicSort: LibrarySort = LibrarySort.RECENT,
    val mangaSort: LibrarySort = LibrarySort.RECENT,
    val appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val appColorPalette: AppColorPalette = AppColorPalette.LUNA_INDIGO,
    val appLanguage: AppLanguage = AppLanguage.SPANISH,
    val showRecommendations: Boolean = true,
    val showRecent: Boolean = true,
    val showFavorites: Boolean = false,
    val comicKeepScreenOn: Boolean = false,
    val comicScrollSpeed: ComicScrollSpeed = ComicScrollSpeed.NORMAL,
    val comicProgressDisplayMode: ProgressDisplayMode = ProgressDisplayMode.PERCENTAGE,
    val comicDoublePageLandscape: Boolean = false,
    val comicAutoCrop: Boolean = false,
    val comicInvertColors: Boolean = false,
    val comicContrast: Float = 1.0f,
    val comicBrightness: Float = 0f,
    val mangaReminderSeen: Boolean = false,
    val eInkMode: Boolean = false,
    val dailyGoalMinutes: Int = 20,
    val readingStreakDays: Int = 0,
    val lastReadingDayKey: String = "",
    val todayReadingMinutes: Int = 0,
    val customFontPath: String? = null,
    val customFontName: String? = null,
    val privatePinHash: String? = null
) {
    fun viewModeFor(category: ContentCategory): BibliotecaViewMode = when (category) {
        ContentCategory.BOOK -> bookViewMode
        ContentCategory.COMIC -> comicViewMode
        ContentCategory.MANGA -> mangaViewMode
    }

    fun thumbnailSizeFor(category: ContentCategory): ThumbnailSize = when (category) {
        ContentCategory.BOOK -> bookThumbnailSize
        ContentCategory.COMIC -> comicThumbnailSize
        ContentCategory.MANGA -> mangaThumbnailSize
    }

    fun sortFor(category: ContentCategory): LibrarySort = when (category) {
        ContentCategory.BOOK -> bookSort
        ContentCategory.COMIC -> comicSort
        ContentCategory.MANGA -> mangaSort
    }
}

@Singleton
class HomePreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dailyReadingDao: DailyReadingDao
) {
    private object Keys {
        val READING_LIMIT = intPreferencesKey("reading_limit")
        val LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val HOME_GRID_COLUMNS = intPreferencesKey("home_grid_columns")
        val HOME_COVER_SIZE = stringPreferencesKey("home_cover_size")
        val BOOK_VIEW_MODE = stringPreferencesKey("book_view_mode")
        val COMIC_VIEW_MODE = stringPreferencesKey("comic_view_mode")
        val MANGA_VIEW_MODE = stringPreferencesKey("manga_view_mode")
        val THUMBNAIL_SIZE = stringPreferencesKey("thumbnail_size")
        val BOOK_THUMBNAIL_SIZE = stringPreferencesKey("book_thumbnail_size")
        val COMIC_THUMBNAIL_SIZE = stringPreferencesKey("comic_thumbnail_size")
        val MANGA_THUMBNAIL_SIZE = stringPreferencesKey("manga_thumbnail_size")
        val BOOK_SORT = stringPreferencesKey("book_sort")
        val COMIC_SORT = stringPreferencesKey("comic_sort")
        val MANGA_SORT = stringPreferencesKey("manga_sort")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val APP_COLOR_PALETTE = stringPreferencesKey("app_color_palette")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val SHOW_RECOMMENDATIONS = booleanPreferencesKey("show_recommendations")
        val SHOW_RECENT = booleanPreferencesKey("show_recent")
        val SHOW_FAVORITES = booleanPreferencesKey("show_favorites")
        val COMIC_KEEP_SCREEN_ON = booleanPreferencesKey("comic_keep_screen_on")
        val COMIC_SCROLL_SPEED = stringPreferencesKey("comic_scroll_speed")
        val COMIC_PROGRESS_DISPLAY = stringPreferencesKey("comic_progress_display")
        val COMIC_DOUBLE_PAGE = booleanPreferencesKey("comic_double_page")
        val COMIC_AUTO_CROP = booleanPreferencesKey("comic_auto_crop")
        val COMIC_INVERT_COLORS = booleanPreferencesKey("comic_invert_colors")
        val COMIC_CONTRAST = floatPreferencesKey("comic_contrast")
        val COMIC_BRIGHTNESS = floatPreferencesKey("comic_brightness")
        val MANGA_REMINDER_SEEN = booleanPreferencesKey("manga_reminder_seen")
        val E_INK_MODE = booleanPreferencesKey("e_ink_mode")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val READING_STREAK_DAYS = intPreferencesKey("reading_streak_days")
        val LAST_READING_DAY_KEY = stringPreferencesKey("last_reading_day_key")
        val TODAY_READING_MINUTES = intPreferencesKey("today_reading_minutes")
        val CUSTOM_FONT_PATH = stringPreferencesKey("custom_font_path")
        val CUSTOM_FONT_NAME = stringPreferencesKey("custom_font_name")
        val PRIVATE_PIN_HASH = stringPreferencesKey("private_pin_hash")
    }

    val settings: Flow<HomeSettings> = context.homeDataStore.data.map { prefs ->
        val limit = prefs[Keys.READING_LIMIT] ?: 10
        val mode = prefs[Keys.LAYOUT_MODE]?.let { name ->
            HomeLayoutMode.entries.firstOrNull { it.name == name }
        } ?: HomeLayoutMode.GALLERY
        val homeGridCols = (prefs[Keys.HOME_GRID_COLUMNS] ?: 3).coerceIn(2, 4)
        val homeCoverSize = prefs[Keys.HOME_COVER_SIZE]?.let { name ->
            ThumbnailSize.entries.firstOrNull { it.name == name }
        } ?: ThumbnailSize.MEDIUM
        val bookView = prefs[Keys.BOOK_VIEW_MODE]?.let { name ->
            BibliotecaViewMode.entries.firstOrNull { it.name == name }
        } ?: BibliotecaViewMode.LIST
        val comicView = prefs[Keys.COMIC_VIEW_MODE]?.let { name ->
            BibliotecaViewMode.entries.firstOrNull { it.name == name }
        } ?: BibliotecaViewMode.COLLECTIONS
        val mangaView = prefs[Keys.MANGA_VIEW_MODE]?.let { name ->
            BibliotecaViewMode.entries.firstOrNull { it.name == name }
        } ?: BibliotecaViewMode.COLLECTIONS
        val fallbackThumb = prefs[Keys.THUMBNAIL_SIZE]?.let { name ->
            ThumbnailSize.entries.firstOrNull { it.name == name }
        } ?: ThumbnailSize.MEDIUM
        val bookThumb = prefs[Keys.BOOK_THUMBNAIL_SIZE]?.let { n -> ThumbnailSize.entries.firstOrNull { it.name == n } } ?: fallbackThumb
        val comicThumb = prefs[Keys.COMIC_THUMBNAIL_SIZE]?.let { n -> ThumbnailSize.entries.firstOrNull { it.name == n } } ?: fallbackThumb
        val mangaThumb = prefs[Keys.MANGA_THUMBNAIL_SIZE]?.let { n -> ThumbnailSize.entries.firstOrNull { it.name == n } } ?: fallbackThumb
        val bookSort = prefs[Keys.BOOK_SORT]?.let { n -> LibrarySort.entries.firstOrNull { it.name == n } } ?: LibrarySort.RECENT
        val comicSort = prefs[Keys.COMIC_SORT]?.let { n -> LibrarySort.entries.firstOrNull { it.name == n } } ?: LibrarySort.RECENT
        val mangaSort = prefs[Keys.MANGA_SORT]?.let { n -> LibrarySort.entries.firstOrNull { it.name == n } } ?: LibrarySort.RECENT
        val themeMode = prefs[Keys.APP_THEME_MODE]?.let { name ->
            AppThemeMode.entries.firstOrNull { it.name == name }
        } ?: AppThemeMode.SYSTEM
        val colorPalette = prefs[Keys.APP_COLOR_PALETTE]?.let { name ->
            AppColorPalette.entries.firstOrNull { it.name == name }
        } ?: AppColorPalette.LUNA_INDIGO
        val language = prefs[Keys.APP_LANGUAGE]?.let { name ->
            AppLanguage.entries.firstOrNull { it.name == name }
        } ?: AppLanguage.SPANISH
        val showRecs = prefs[Keys.SHOW_RECOMMENDATIONS] ?: true
        val showRecent = prefs[Keys.SHOW_RECENT] ?: true
        val showFavorites = prefs[Keys.SHOW_FAVORITES] ?: false
        val comicKeepScreenOn = prefs[Keys.COMIC_KEEP_SCREEN_ON] ?: false
        val comicScrollSpeed = prefs[Keys.COMIC_SCROLL_SPEED]?.let { name ->
            ComicScrollSpeed.entries.firstOrNull { it.name == name }
        } ?: ComicScrollSpeed.NORMAL
        val comicProgressDisplay = prefs[Keys.COMIC_PROGRESS_DISPLAY]?.let { name ->
            ProgressDisplayMode.entries.firstOrNull { it.name == name }
        } ?: ProgressDisplayMode.PERCENTAGE
        val comicDoublePage = prefs[Keys.COMIC_DOUBLE_PAGE] ?: false
        val comicAutoCrop = prefs[Keys.COMIC_AUTO_CROP] ?: false
        val comicInvertColors = prefs[Keys.COMIC_INVERT_COLORS] ?: false
        val comicContrast = (prefs[Keys.COMIC_CONTRAST] ?: 1.0f).coerceIn(0.6f, 1.8f)
        val comicBrightness = (prefs[Keys.COMIC_BRIGHTNESS] ?: 0f).coerceIn(-0.4f, 0.4f)
        val mangaReminderSeen = prefs[Keys.MANGA_REMINDER_SEEN] ?: false
        val eInkMode = prefs[Keys.E_INK_MODE] ?: false
        val dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 20
        val todayKey = LocalDate.now().toString()
        val lastDayKey = prefs[Keys.LAST_READING_DAY_KEY].orEmpty()
        val storedStreak = prefs[Keys.READING_STREAK_DAYS] ?: 0
        val effectiveStreak = if (lastDayKey == todayKey || lastDayKey == LocalDate.now().minusDays(1).toString()) {
            storedStreak
        } else {
            0
        }
        val todayMinutes = if (lastDayKey == todayKey) (prefs[Keys.TODAY_READING_MINUTES] ?: 0) else 0
        val customFontPath = prefs[Keys.CUSTOM_FONT_PATH]
        val customFontName = prefs[Keys.CUSTOM_FONT_NAME]
        val privatePinHash = prefs[Keys.PRIVATE_PIN_HASH]

        HomeSettings(
            readingLimit = limit,
            layoutMode = mode,
            homeGridColumns = homeGridCols,
            homeCoverSize = homeCoverSize,
            bookViewMode = bookView,
            comicViewMode = comicView,
            mangaViewMode = mangaView,
            bookThumbnailSize = bookThumb,
            comicThumbnailSize = comicThumb,
            mangaThumbnailSize = mangaThumb,
            bookSort = bookSort,
            comicSort = comicSort,
            mangaSort = mangaSort,
            appThemeMode = themeMode,
            appColorPalette = colorPalette,
            appLanguage = language,
            showRecommendations = showRecs,
            showRecent = showRecent,
            showFavorites = showFavorites,
            comicKeepScreenOn = comicKeepScreenOn,
            comicScrollSpeed = comicScrollSpeed,
            comicProgressDisplayMode = comicProgressDisplay,
            comicDoublePageLandscape = comicDoublePage,
            comicAutoCrop = comicAutoCrop,
            comicInvertColors = comicInvertColors,
            comicContrast = comicContrast,
            comicBrightness = comicBrightness,
            mangaReminderSeen = mangaReminderSeen,
            eInkMode = eInkMode,
            dailyGoalMinutes = dailyGoalMinutes,
            readingStreakDays = effectiveStreak,
            lastReadingDayKey = lastDayKey,
            todayReadingMinutes = todayMinutes,
            customFontPath = customFontPath,
            customFontName = customFontName,
            privatePinHash = privatePinHash
        )
    }

    suspend fun updateReadingLimit(limit: Int) {
        context.homeDataStore.edit { it[Keys.READING_LIMIT] = limit }
    }

    suspend fun updateLayoutMode(mode: HomeLayoutMode) {
        context.homeDataStore.edit { it[Keys.LAYOUT_MODE] = mode.name }
    }

    suspend fun updateHomeGridColumns(columns: Int) {
        context.homeDataStore.edit { it[Keys.HOME_GRID_COLUMNS] = columns.coerceIn(2, 4) }
    }

    suspend fun updateHomeCoverSize(size: ThumbnailSize) {
        context.homeDataStore.edit { it[Keys.HOME_COVER_SIZE] = size.name }
    }

    suspend fun updateBibliotecaViewMode(category: ContentCategory, mode: BibliotecaViewMode) {
        val key = when (category) {
            ContentCategory.BOOK -> Keys.BOOK_VIEW_MODE
            ContentCategory.COMIC -> Keys.COMIC_VIEW_MODE
            ContentCategory.MANGA -> Keys.MANGA_VIEW_MODE
        }
        context.homeDataStore.edit { it[key] = mode.name }
    }

    suspend fun updateThumbnailSize(category: ContentCategory, size: ThumbnailSize) {
        val key = when (category) {
            ContentCategory.BOOK -> Keys.BOOK_THUMBNAIL_SIZE
            ContentCategory.COMIC -> Keys.COMIC_THUMBNAIL_SIZE
            ContentCategory.MANGA -> Keys.MANGA_THUMBNAIL_SIZE
        }
        context.homeDataStore.edit { it[key] = size.name }
    }

    suspend fun updateSort(category: ContentCategory, sort: LibrarySort) {
        val key = when (category) {
            ContentCategory.BOOK -> Keys.BOOK_SORT
            ContentCategory.COMIC -> Keys.COMIC_SORT
            ContentCategory.MANGA -> Keys.MANGA_SORT
        }
        context.homeDataStore.edit { it[key] = sort.name }
    }

    suspend fun updateAppThemeMode(mode: AppThemeMode) {
        context.homeDataStore.edit { it[Keys.APP_THEME_MODE] = mode.name }
    }

    suspend fun updateAppColorPalette(palette: AppColorPalette) {
        context.homeDataStore.edit { it[Keys.APP_COLOR_PALETTE] = palette.name }
    }

    suspend fun updateAppLanguage(language: AppLanguage) {
        context.homeDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun updateShowRecommendations(show: Boolean) {
        context.homeDataStore.edit { it[Keys.SHOW_RECOMMENDATIONS] = show }
    }

    suspend fun updateShowRecent(show: Boolean) {
        context.homeDataStore.edit { it[Keys.SHOW_RECENT] = show }
    }

    suspend fun updateShowFavorites(show: Boolean) {
        context.homeDataStore.edit { it[Keys.SHOW_FAVORITES] = show }
    }

    suspend fun updateComicKeepScreenOn(enabled: Boolean) {
        context.homeDataStore.edit { it[Keys.COMIC_KEEP_SCREEN_ON] = enabled }
    }

    suspend fun updateComicScrollSpeed(speed: ComicScrollSpeed) {
        context.homeDataStore.edit { it[Keys.COMIC_SCROLL_SPEED] = speed.name }
    }

    suspend fun updateComicProgressDisplayMode(mode: ProgressDisplayMode) {
        context.homeDataStore.edit { it[Keys.COMIC_PROGRESS_DISPLAY] = mode.name }
    }

    suspend fun updateComicDoublePageLandscape(enabled: Boolean) {
        context.homeDataStore.edit { it[Keys.COMIC_DOUBLE_PAGE] = enabled }
    }

    suspend fun updateComicAutoCrop(enabled: Boolean) {
        context.homeDataStore.edit { it[Keys.COMIC_AUTO_CROP] = enabled }
    }

    suspend fun updateComicInvertColors(enabled: Boolean) {
        context.homeDataStore.edit { it[Keys.COMIC_INVERT_COLORS] = enabled }
    }

    suspend fun updateComicContrast(contrast: Float) {
        context.homeDataStore.edit { it[Keys.COMIC_CONTRAST] = contrast.coerceIn(0.6f, 1.8f) }
    }

    suspend fun updateComicBrightness(brightness: Float) {
        context.homeDataStore.edit { it[Keys.COMIC_BRIGHTNESS] = brightness.coerceIn(-0.4f, 0.4f) }
    }

    suspend fun updatePrivatePinHash(hash: String?) {
        context.homeDataStore.edit { prefs ->
            if (hash.isNullOrBlank()) prefs.remove(Keys.PRIVATE_PIN_HASH)
            else prefs[Keys.PRIVATE_PIN_HASH] = hash
        }
    }

    suspend fun updateMangaReminderSeen(seen: Boolean) {
        context.homeDataStore.edit { it[Keys.MANGA_REMINDER_SEEN] = seen }
    }

    suspend fun updateEInkMode(enabled: Boolean) {
        context.homeDataStore.edit { it[Keys.E_INK_MODE] = enabled }
    }

    suspend fun updateDailyGoalMinutes(minutes: Int) {
        context.homeDataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(5, 180) }
    }

    suspend fun recordReadingMinutes(addedMinutes: Int) {
        if (addedMinutes <= 0) return
        val today = LocalDate.now()
        val todayKey = today.toString()
        val yesterdayKey = today.minusDays(1).toString()
        context.homeDataStore.edit { prefs ->
            val lastKey = prefs[Keys.LAST_READING_DAY_KEY].orEmpty()
            val prevStreak = prefs[Keys.READING_STREAK_DAYS] ?: 0
            val newStreak = when (lastKey) {
                todayKey -> prevStreak.coerceAtLeast(1)
                yesterdayKey -> prevStreak + 1
                else -> 1
            }
            val prevToday = if (lastKey == todayKey) (prefs[Keys.TODAY_READING_MINUTES] ?: 0) else 0
            prefs[Keys.LAST_READING_DAY_KEY] = todayKey
            prefs[Keys.READING_STREAK_DAYS] = newStreak
            prefs[Keys.TODAY_READING_MINUTES] = prevToday + addedMinutes
        }
        runCatching { dailyReadingDao.addMinutes(todayKey, addedMinutes) }
    }

    suspend fun updateCustomFont(path: String?, name: String?) {
        context.homeDataStore.edit { prefs ->
            if (path.isNullOrBlank() || name.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_FONT_PATH)
                prefs.remove(Keys.CUSTOM_FONT_NAME)
            } else {
                prefs[Keys.CUSTOM_FONT_PATH] = path
                prefs[Keys.CUSTOM_FONT_NAME] = name
            }
        }
    }
}
