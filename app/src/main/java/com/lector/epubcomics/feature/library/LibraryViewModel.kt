package com.lector.epubcomics.feature.library

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lector.epubcomics.core.database.AuthorizedFolderDao
import com.lector.epubcomics.core.database.BookDao
import com.lector.epubcomics.core.database.BookEntity
import com.lector.epubcomics.core.files.BookImporter
import com.lector.epubcomics.core.files.LibraryBackupManager
import com.lector.epubcomics.core.files.OnlineMetadataCandidate
import com.lector.epubcomics.core.files.OnlineMetadataService
import com.lector.epubcomics.core.files.SafFileRepository
import com.lector.epubcomics.core.model.BookItem
import com.lector.epubcomics.core.model.ContentCategory
import com.lector.epubcomics.core.ui.theme.AppColorPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import kotlin.random.Random

enum class LibrarySort(val label: String) {
    RECENT("Recientes"),
    TITLE("Nombre"),
    AUTHOR("Autor"),
    PROGRESS("% lectura")
}

data class RecommendedItem(
    val book: BookItem,
    val reason: String
)

data class BookCollection(
    val key: String,          // ruta relativa completa, ej. "DC/Absolute Batman"
    val name: String,         // nombre visible de la colección, ej. "Absolute Batman"
    val parentPath: String?,  // carpeta padre si existe, ej. "DC" o "Varios"
    val coverPath: String?,
    val items: List<BookItem>,
    val unreadCount: Int
)

data class FolderNode(
    val path: String,         // ruta relativa completa, ej. "DC" o "DC/Absolute Batman"
    val name: String,         // nombre de esta carpeta, ej. "DC"
    val coverPath: String?,
    val subfolderCount: Int,
    val totalItems: Int,
    val unreadCount: Int
)

data class LibraryUiState(
    val readingBooks: List<BookItem> = emptyList(),
    val readingComics: List<BookItem> = emptyList(),
    val readingManga: List<BookItem> = emptyList(),
    val recentBooks: List<BookItem> = emptyList(),
    val recentComics: List<BookItem> = emptyList(),
    val recentManga: List<BookItem> = emptyList(),
    val favoriteItems: List<BookItem> = emptyList(),
    val recommendedItems: List<RecommendedItem> = emptyList(),
    val libraryItems: List<BookItem> = emptyList(),
    val libraryCollections: List<BookCollection> = emptyList(),
    val rootLibraryItems: List<BookItem> = emptyList(),
    val currentFolderPath: String? = null,
    val folderNodes: List<FolderNode> = emptyList(),
    val currentFolderItems: List<BookItem> = emptyList(),
    val selectedCategory: ContentCategory = ContentCategory.BOOK,
    val selectedTag: String? = null,
    val availableTags: List<String> = emptyList(),
    val onlyReading: Boolean = false,
    val searchQuery: String = "",
    val selectedSort: LibrarySort = LibrarySort.RECENT,
    val readingLimit: Int = 10,
    val layoutMode: HomeLayoutMode = HomeLayoutMode.GALLERY,
    val bibliotecaViewMode: BibliotecaViewMode = BibliotecaViewMode.COLLECTIONS,
    val thumbnailSize: ThumbnailSize = ThumbnailSize.MEDIUM,
    val appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val appColorPalette: AppColorPalette = AppColorPalette.LUNA_INDIGO,
    val appLanguage: AppLanguage = AppLanguage.SPANISH,
    val showRecommendations: Boolean = true,
    val showRecent: Boolean = true,
    val showFavorites: Boolean = false,
    val eInkMode: Boolean = false,
    val isLoading: Boolean = true,
    val isEmpty: Boolean = false
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bookDao: BookDao,
    private val authorizedFolderDao: AuthorizedFolderDao,
    private val safFileRepository: SafFileRepository,
    private val bookImporter: BookImporter,
    private val homePreferencesRepository: HomePreferencesRepository,
    private val onlineMetadataService: OnlineMetadataService,
    private val backupManager: LibraryBackupManager
) : ViewModel() {

    init {
        syncLinkedFoldersInBackground()
    }

    private fun syncLinkedFoldersInBackground() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val folders = authorizedFolderDao.observeAll().first()
                if (folders.isEmpty()) return@runCatching
                val allExisting = bookDao.observeAllBooks().first()
                val knownUris = allExisting.mapTo(HashSet()) { it.uri }
                val coversDir = File(context.filesDir, "covers").canonicalPath + File.separator

                for (folder in folders) {
                    val files = runCatching {
                        safFileRepository.listBooksRecursively(folder.treeUri.toUri())
                    }.getOrNull() ?: continue

                    val liveUris = files.mapTo(HashSet()) { it.uri }

                    // 1. Importar archivos nuevos
                    for (file in files) {
                        if (file.uri !in knownUris) {
                            val imported = runCatching {
                                bookImporter.importFromUri(
                                    uri = file.uri.toUri(),
                                    fileNameHint = file.name,
                                    formatHint = file.format,
                                    categoryHint = folder.defaultCategory,
                                    folderNameHint = file.parentFolderName
                                )
                            }.getOrNull()
                            if (imported != null) {
                                knownUris.add(file.uri)
                            }
                        }
                    }

                    // 2. Detectar y limpiar archivos eliminados del almacenamiento dentro de esta carpeta
                    val treePrefix = folder.treeUri.substringBefore("/document/")
                    val staleBooks = allExisting.filter { book ->
                        book.uri.startsWith(treePrefix) && book.uri !in liveUris
                    }
                    for (stale in staleBooks) {
                        bookDao.deleteById(stale.id)
                        runCatching {
                            stale.coverPath?.let { path ->
                                val f = File(path)
                                if (f.canonicalPath.startsWith(coversDir)) f.delete()
                            }
                            File(context.cacheDir, "comics/${stale.id}").deleteRecursively()
                            File(context.cacheDir, "pdf/${stale.id}").deleteRecursively()
                        }
                    }
                }
            }
        }
    }

    private val selectedCategory = MutableStateFlow(ContentCategory.BOOK)
    private val selectedTag = MutableStateFlow<String?>(null)
    private val onlyReading = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val currentFolderPath = MutableStateFlow<String?>(null)
    private val recommendationSeed = MutableStateFlow(0)

    private val _onlineResults = MutableStateFlow<List<OnlineMetadataCandidate>>(emptyList())
    val onlineResults: StateFlow<List<OnlineMetadataCandidate>> = _onlineResults.asStateFlow()

    private val _isSearchingOnline = MutableStateFlow(false)
    val isSearchingOnline: StateFlow<Boolean> = _isSearchingOnline.asStateFlow()

    val uiState: StateFlow<LibraryUiState> = combine(
        bookDao.observeAllBooks(),
        selectedCategory,
        onlyReading,
        searchQuery,
        homePreferencesRepository.settings,
        recommendationSeed,
        currentFolderPath,
        selectedTag
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val entities = values[0] as List<BookEntity>
        val category = values[1] as ContentCategory
        val reading = values[2] as Boolean
        val query = values[3] as String
        val homeSettings = values[4] as HomeSettings
        val seed = values[5] as Int
        val activeFolder = values[6] as String?
        val activeTag = values[7] as String?
        val sort = homeSettings.sortFor(category)

        val items = deduplicateByTitle(entities.map { it.toDomain() })
        val limit = homeSettings.readingLimit

        fun readingFor(cat: ContentCategory): List<BookItem> {
            val list = items
                .filter { it.category == cat && it.lastReadAt != null }
                .sortedByDescending { it.lastReadAt }
            return if (limit > 0) list.take(limit) else list
        }

        fun recentFor(cat: ContentCategory): List<BookItem> = items
            .filter { it.category == cat && it.lastReadAt == null }
            .sortedByDescending { it.addedAt }
            .take(10)

        val availableTags = items
            .filter { it.category == category }
            .flatMap { it.tags }
            .distinct()
            .sortedBy { it.lowercase() }

        val q = query.trim().lowercase()
        val filteredLibrary = items.filter { item ->
            item.category == category &&
                (activeTag == null || item.tags.any { it.equals(activeTag, ignoreCase = true) }) &&
                (!reading || item.lastReadAt != null) &&
                (q.isEmpty() ||
                    item.title.lowercase().contains(q) ||
                    (item.author?.lowercase()?.contains(q) == true) ||
                    (item.series?.lowercase()?.contains(q) == true) ||
                    (item.folderName?.lowercase()?.contains(q) == true) ||
                    item.tags.any { it.lowercase().contains(q) })
        }

        val sortedLibrary = when (sort) {
            LibrarySort.RECENT -> filteredLibrary.sortedByDescending { it.lastReadAt ?: it.addedAt }
            LibrarySort.TITLE -> filteredLibrary.sortedBy { it.title.lowercase() }
            LibrarySort.AUTHOR -> filteredLibrary.sortedWith(
                compareBy<BookItem> { it.author?.trim()?.lowercase()?.ifBlank { null } ?: "zzz" }
                    .thenBy { it.title.lowercase() }
            )
            LibrarySort.PROGRESS -> filteredLibrary.sortedByDescending { it.progressPercent }
        }

        val collections = filteredLibrary
            .filter { !it.folderName.isNullOrBlank() }
            .groupBy { it.folderName!! }
            .entries
            .map { (fullPath, groupItems) ->
                val ordered = groupItems.sortedBy { it.title.lowercase() }
                val displayName = fullPath.substringAfterLast('/')
                val parent = fullPath.substringBeforeLast('/', "").takeIf { it.isNotBlank() }
                BookCollection(
                    key = fullPath,
                    name = displayName,
                    parentPath = parent,
                    coverPath = ordered.firstOrNull { !it.coverPath.isNullOrBlank() }?.coverPath,
                    items = ordered,
                    unreadCount = ordered.count { it.progressPercent < 0.99f }
                )
            }
            .sortedBy { it.name.lowercase() }

        val rootLibraryItems = sortedLibrary.filter { it.folderName.isNullOrBlank() }

        // Árbol jerárquico de carpetas para la vista "Carpetas" (ej. DC -> Absolute Batman -> 01.cbr)
        val folderPrefix = activeFolder?.let { "$it/" }
        val currentFolderItems = if (activeFolder == null) {
            sortedLibrary.filter { it.folderName.isNullOrBlank() }
        } else {
            sortedLibrary.filter { it.folderName == activeFolder }
        }
        val childFolderGroups = linkedMapOf<String, MutableList<BookItem>>()
        for (item in filteredLibrary) {
            val path = item.folderName?.takeIf { it.isNotBlank() } ?: continue
            val remainder = if (folderPrefix == null) {
                path
            } else if (path.startsWith(folderPrefix)) {
                path.removePrefix(folderPrefix)
            } else {
                continue
            }
            val nextSegment = remainder.substringBefore('/').takeIf { it.isNotBlank() } ?: continue
            val childPath = if (activeFolder == null) nextSegment else "$activeFolder/$nextSegment"
            childFolderGroups.getOrPut(childPath) { mutableListOf() }.add(item)
        }
        val folderNodes = childFolderGroups.entries
            .map { (childPath, groupItems) ->
                val ordered = groupItems.sortedBy { it.title.lowercase() }
                val childPrefix = "$childPath/"
                val nestedSubfolders = groupItems
                    .mapNotNull { it.folderName?.takeIf { p -> p.startsWith(childPrefix) }?.removePrefix(childPrefix)?.substringBefore('/') }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .size
                FolderNode(
                    path = childPath,
                    name = childPath.substringAfterLast('/'),
                    coverPath = ordered.firstOrNull { !it.coverPath.isNullOrBlank() }?.coverPath,
                    subfolderCount = nestedSubfolders,
                    totalItems = ordered.size,
                    unreadCount = ordered.count { it.progressPercent < 0.99f }
                )
            }
            .sortedBy { it.name.lowercase() }

        val favoriteItems = items
            .filter { item -> item.tags.any { it.equals("Favoritos", ignoreCase = true) } }
            .sortedByDescending { it.lastReadAt ?: it.addedAt }

        LibraryUiState(
            readingBooks = readingFor(ContentCategory.BOOK),
            readingComics = readingFor(ContentCategory.COMIC),
            readingManga = readingFor(ContentCategory.MANGA),
            recentBooks = recentFor(ContentCategory.BOOK),
            recentComics = recentFor(ContentCategory.COMIC),
            recentManga = recentFor(ContentCategory.MANGA),
            favoriteItems = favoriteItems,
            recommendedItems = if (homeSettings.showRecommendations) buildRecommendations(items, seed) else emptyList(),
            libraryItems = sortedLibrary,
            libraryCollections = collections,
            rootLibraryItems = rootLibraryItems,
            currentFolderPath = activeFolder,
            folderNodes = folderNodes,
            currentFolderItems = currentFolderItems,
            selectedCategory = category,
            selectedTag = activeTag?.takeIf { tag -> availableTags.any { it.equals(tag, ignoreCase = true) } },
            availableTags = availableTags,
            onlyReading = reading,
            searchQuery = query,
            selectedSort = sort,
            readingLimit = limit,
            layoutMode = homeSettings.layoutMode,
            bibliotecaViewMode = homeSettings.viewModeFor(category),
            thumbnailSize = homeSettings.thumbnailSizeFor(category),
            appThemeMode = homeSettings.appThemeMode,
            appColorPalette = homeSettings.appColorPalette,
            appLanguage = homeSettings.appLanguage,
            showRecommendations = homeSettings.showRecommendations,
            showRecent = homeSettings.showRecent,
            showFavorites = homeSettings.showFavorites,
            eInkMode = homeSettings.eInkMode,
            isLoading = false,
            isEmpty = items.isEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun setCategory(category: ContentCategory) {
        selectedCategory.value = category
        currentFolderPath.value = null
        selectedTag.value = null
    }

    fun setSelectedTag(tag: String?) {
        selectedTag.value = if (selectedTag.value == tag) null else tag
    }

    fun updateBookTags(bookId: String, tags: List<String>) {
        val cleaned = tags.map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .joinToString(",")
        viewModelScope.launch {
            bookDao.updateTags(bookId, cleaned)
        }
    }

    fun markCollectionFinished(collectionKey: String) {
        viewModelScope.launch {
            bookDao.markCollectionFinished(collectionKey, selectedCategory.value, System.currentTimeMillis())
        }
    }

    fun markCollectionUnread(collectionKey: String) {
        viewModelScope.launch {
            bookDao.markCollectionUnread(collectionKey, selectedCategory.value)
        }
    }

    fun openFolder(path: String) {
        currentFolderPath.value = path
    }

    fun navigateToFolderPath(path: String?) {
        currentFolderPath.value = path
    }

    fun navigateFolderUp() {
        val current = currentFolderPath.value ?: return
        currentFolderPath.value = current.substringBeforeLast('/', "").takeIf { it.isNotBlank() }
    }

    fun setOnlyReading(enabled: Boolean) {
        onlyReading.value = enabled
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSort(sort: LibrarySort) = viewModelScope.launch {
        homePreferencesRepository.updateSort(selectedCategory.value, sort)
    }

    fun updateReadingLimit(limit: Int) = viewModelScope.launch { homePreferencesRepository.updateReadingLimit(limit) }
    fun updateLayoutMode(mode: HomeLayoutMode) = viewModelScope.launch { homePreferencesRepository.updateLayoutMode(mode) }
    fun updateBibliotecaViewMode(mode: BibliotecaViewMode) = viewModelScope.launch {
        currentFolderPath.value = null
        homePreferencesRepository.updateBibliotecaViewMode(selectedCategory.value, mode)
    }

    fun renameCollection(oldKey: String, newDisplayName: String) {
        val clean = newDisplayName.trim()
        if (clean.isBlank()) return
        val parent = oldKey.substringBeforeLast('/', "")
        val newKey = if (parent.isNotBlank()) "$parent/$clean" else clean
        if (newKey == oldKey) return
        viewModelScope.launch {
            bookDao.renameCollection(oldKey, newKey, selectedCategory.value)
        }
    }
    fun updateThumbnailSize(size: ThumbnailSize) = viewModelScope.launch {
        homePreferencesRepository.updateThumbnailSize(selectedCategory.value, size)
    }
    fun updateAppThemeMode(mode: AppThemeMode) = viewModelScope.launch { homePreferencesRepository.updateAppThemeMode(mode) }
    fun updateAppColorPalette(palette: AppColorPalette) = viewModelScope.launch { homePreferencesRepository.updateAppColorPalette(palette) }
    fun updateAppLanguage(language: AppLanguage) = viewModelScope.launch { homePreferencesRepository.updateAppLanguage(language) }
    fun updateShowRecommendations(show: Boolean) = viewModelScope.launch { homePreferencesRepository.updateShowRecommendations(show) }
    fun updateShowRecent(show: Boolean) = viewModelScope.launch { homePreferencesRepository.updateShowRecent(show) }
    fun updateShowFavorites(show: Boolean) = viewModelScope.launch { homePreferencesRepository.updateShowFavorites(show) }
    fun updateEInkMode(enabled: Boolean) = viewModelScope.launch { homePreferencesRepository.updateEInkMode(enabled) }

    fun exportBackup(uri: Uri, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            val result = backupManager.exportToUri(uri)
            onComplete(
                result.fold(
                    onSuccess = { count -> "Respaldo guardado ($count archivos)" },
                    onFailure = { "Error al exportar respaldo" }
                )
            )
        }
    }

    fun importBackup(uri: Uri, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            val result = backupManager.importFromUri(uri)
            onComplete(
                result.fold(
                    onSuccess = { count -> "Respaldo restaurado ($count archivos)" },
                    onFailure = { "Error al restaurar respaldo" }
                )
            )
        }
    }

    fun exportHighlightsMarkdown(uri: Uri, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            val result = backupManager.exportHighlightsToMarkdown(uri)
            onComplete(
                result.fold(
                    onSuccess = { count -> "Notas exportadas ($count frases)" },
                    onFailure = { "Error al exportar notas" }
                )
            )
        }
    }

    fun searchOnlineMetadata(query: String) {
        viewModelScope.launch {
            _isSearchingOnline.value = true
            _onlineResults.value = onlineMetadataService.searchMetadata(query)
            _isSearchingOnline.value = false
        }
    }

    fun clearOnlineResults() {
        _onlineResults.value = emptyList()
    }

    fun updateBookMetadata(
        bookId: String,
        title: String,
        author: String?,
        rating: Int,
        coverUrl: String? = null
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        val cleanAuthor = author?.trim()?.ifBlank { null }
        val clampedRating = rating.coerceIn(0, 5)
        viewModelScope.launch {
            if (!coverUrl.isNullOrBlank()) {
                val downloaded = onlineMetadataService.downloadCover(coverUrl, bookId)
                if (downloaded != null) {
                    bookDao.updateMetadataWithCover(bookId, cleanTitle, cleanAuthor, clampedRating, downloaded)
                    return@launch
                }
            }
            bookDao.updateMetadata(bookId, cleanTitle, cleanAuthor, clampedRating)
        }
    }

    fun markFinished(bookId: String) {
        viewModelScope.launch { bookDao.markFinished(bookId, System.currentTimeMillis()) }
    }

    fun markUnread(bookId: String) {
        viewModelScope.launch { bookDao.markUnread(bookId) }
    }

    fun deleteFromLibrary(bookId: String) {
        viewModelScope.launch {
            val existing = bookDao.getById(bookId)
            bookDao.deleteById(bookId)
            withContext(Dispatchers.IO) {
                runCatching {
                    val coversDir = File(context.filesDir, "covers").canonicalPath + File.separator
                    existing?.coverPath?.let { path ->
                        val coverFile = File(path)
                        if (coverFile.canonicalPath.startsWith(coversDir)) {
                            coverFile.delete()
                        }
                    }
                    File(context.cacheDir, "comics/$bookId").deleteRecursively()
                    File(context.cacheDir, "pdf/$bookId").deleteRecursively()
                }
            }
        }
    }

    fun refreshRecommendations() {
        recommendationSeed.value += 1
    }

    private fun deduplicateByTitle(items: List<BookItem>): List<BookItem> {
        return items
            .groupBy { it.category to it.title.trim().lowercase() }
            .values
            .map { group ->
                if (group.size == 1) {
                    group.first()
                } else {
                    group.maxWith(
                        compareBy<BookItem> { it.progressPercent }
                            .thenBy { it.lastReadAt ?: Long.MIN_VALUE }
                            .thenBy { if (!it.coverPath.isNullOrBlank()) 1 else 0 }
                            .thenBy { if (!it.folderName.isNullOrBlank()) 1 else 0 }
                            .thenBy { it.addedAt }
                    )
                }
            }
    }

    private fun buildRecommendations(items: List<BookItem>, seed: Int): List<RecommendedItem> {
        val unread = items.filter { it.lastReadAt == null }
        if (unread.isEmpty()) return emptyList()

        val activeAuthors = items
            .filter { it.lastReadAt != null }
            .mapNotNull { it.author?.trim()?.lowercase()?.ifBlank { null } }
            .toSet()

        val rng = Random(seed + 42)

        val sameAuthor = unread
            .filter { book ->
                val authorKey = book.author?.trim()?.lowercase()?.ifBlank { null }
                authorKey != null && authorKey in activeAuthors
            }
            .shuffled(rng)
            .map { book ->
                RecommendedItem(
                    book = book,
                    reason = "Porque lees a ${book.author?.trim()}"
                )
            }

        val sameAuthorIds = sameAuthor.mapTo(HashSet()) { it.book.id }
        val others = unread
            .filter { it.id !in sameAuthorIds }
            .shuffled(rng)
            .map { book ->
                RecommendedItem(
                    book = book,
                    reason = "Pendiente en tu biblioteca"
                )
            }

        return (sameAuthor + others).take(8)
    }
}

private fun BookEntity.toDomain(): BookItem = BookItem(
    id = id,
    uri = uri,
    title = title,
    author = author,
    format = format,
    category = category,
    coverPath = coverPath,
    folderName = folderName,
    series = series,
    rating = rating,
    tags = tags.split(',').map { it.trim() }.filter { it.isNotBlank() },
    progressPercent = progressPercent,
    currentPage = currentPage,
    totalPages = totalPages,
    locatorJson = locatorJson,
    lastReadAt = lastReadAt,
    addedAt = addedAt
)
