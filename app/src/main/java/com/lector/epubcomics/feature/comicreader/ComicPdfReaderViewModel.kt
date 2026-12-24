package com.lector.epubcomics.feature.comicreader

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lector.epubcomics.core.database.BookDao
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.model.ContentCategory
import com.lector.epubcomics.core.reader.comic.ComicArchiveExtractor
import com.lector.epubcomics.core.reader.comic.ComicAutoCropper
import com.lector.epubcomics.core.reader.comic.PdfPageRenderer
import com.lector.epubcomics.core.reader.epub.ProgressDisplayMode
import com.lector.epubcomics.core.reader.epub.VolumeKeyAction
import com.lector.epubcomics.core.reader.epub.VolumeKeyDispatcher
import com.lector.epubcomics.feature.library.ComicScrollSpeed
import com.lector.epubcomics.feature.library.HomePreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

enum class ComicReadingMode(val label: String) {
    LTR("Izq → Der"),
    RTL("Manga (Der → Izq)"),
    VERTICAL("Vertical (Webtoon)")
}

sealed interface ComicPdfUiState {
    data object Loading : ComicPdfUiState
    data class Error(val message: String) : ComicPdfUiState
    data class Ready(
        val bookId: String,
        val title: String,
        val format: BookFormat,
        val category: ContentCategory,
        val totalPages: Int,
        val initialPage: Int,
        val readingMode: ComicReadingMode,
        val archivePages: List<File> = emptyList(), // para CBR / CBZ
        val pdfUri: Uri? = null,                     // para PDF
        val nextIssueId: String? = null,
        val nextIssueTitle: String? = null
    ) : ComicPdfUiState
}

@HiltViewModel
class ComicPdfReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val bookDao: BookDao,
    private val comicArchiveExtractor: ComicArchiveExtractor,
    private val comicAutoCropper: ComicAutoCropper,
    private val pdfPageRenderer: PdfPageRenderer,
    private val volumeKeyDispatcher: VolumeKeyDispatcher,
    private val homePreferencesRepository: HomePreferencesRepository
) : ViewModel() {

    private val bookId: String = checkNotNull(savedStateHandle["bookId"])
    private val sessionStartedAt = System.currentTimeMillis()

    private val _uiState = MutableStateFlow<ComicPdfUiState>(ComicPdfUiState.Loading)
    val uiState: StateFlow<ComicPdfUiState> = _uiState.asStateFlow()

    private val _renderedPdfPages = MutableStateFlow<Map<Int, File>>(emptyMap())
    val renderedPdfPages: StateFlow<Map<Int, File>> = _renderedPdfPages.asStateFlow()

    private val _croppedPages = MutableStateFlow<Map<String, File>>(emptyMap())
    val croppedPages: StateFlow<Map<String, File>> = _croppedPages.asStateFlow()

    val keepScreenOn: StateFlow<Boolean> = homePreferencesRepository.settings
        .map { it.comicKeepScreenOn }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val scrollSpeed: StateFlow<ComicScrollSpeed> = homePreferencesRepository.settings
        .map { it.comicScrollSpeed }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ComicScrollSpeed.NORMAL)

    val progressDisplayMode: StateFlow<ProgressDisplayMode> = homePreferencesRepository.settings
        .map { it.comicProgressDisplayMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressDisplayMode.PERCENTAGE)

    val doublePageLandscape: StateFlow<Boolean> = homePreferencesRepository.settings
        .map { it.comicDoublePageLandscape }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val autoCrop: StateFlow<Boolean> = homePreferencesRepository.settings
        .map { it.comicAutoCrop }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val invertColors: StateFlow<Boolean> = homePreferencesRepository.settings
        .map { it.comicInvertColors }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val contrast: StateFlow<Float> = homePreferencesRepository.settings
        .map { it.comicContrast }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1.0f)

    val brightness: StateFlow<Float> = homePreferencesRepository.settings
        .map { it.comicBrightness }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0f)

    val mangaReminderSeen: StateFlow<Boolean> = homePreferencesRepository.settings
        .map { it.mangaReminderSeen }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val eInkMode: StateFlow<Boolean> = homePreferencesRepository.settings
        .map { it.eInkMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val volumeKeyEvents: SharedFlow<VolumeKeyAction> = volumeKeyDispatcher.events

    init {
        openDocument()
    }

    fun setVolumeInterception(enabled: Boolean) {
        volumeKeyDispatcher.interceptVolumeKeys = enabled
    }

    private fun openDocument() {
        viewModelScope.launch {
            _uiState.value = ComicPdfUiState.Loading
            val book = bookDao.getById(bookId)
            if (book == null) {
                _uiState.value = ComicPdfUiState.Error("No se encontró el archivo en la biblioteca.")
                return@launch
            }

            val uri = book.uri.toUri()
            val defaultMode = if (book.category == ContentCategory.MANGA) {
                ComicReadingMode.RTL
            } else {
                ComicReadingMode.LTR
            }

            // Buscar siguiente número dentro de la misma carpeta/colección
            val nextIssue = book.folderName?.takeIf { it.isNotBlank() }?.let { folder ->
                val siblings = bookDao.getBooksInFolder(folder, book.category)
                    .sortedBy { it.title.lowercase() }
                val idx = siblings.indexOfFirst { it.id == book.id }
                if (idx >= 0 && idx + 1 < siblings.size) siblings[idx + 1] else null
            }

            when (book.format) {
                BookFormat.PDF -> {
                    val count = pdfPageRenderer.getPageCount(uri)
                    if (count <= 0) {
                        _uiState.value = ComicPdfUiState.Error("No se pudo abrir el archivo PDF.")
                        return@launch
                    }
                    val startPage = book.currentPage.coerceIn(0, count - 1)
                    _uiState.value = ComicPdfUiState.Ready(
                        bookId = book.id,
                        title = book.title,
                        format = book.format,
                        category = book.category,
                        totalPages = count,
                        initialPage = startPage,
                        readingMode = defaultMode,
                        pdfUri = uri,
                        nextIssueId = nextIssue?.id,
                        nextIssueTitle = nextIssue?.title
                    )
                    requestPdfPage(startPage)
                }
                BookFormat.CBR, BookFormat.CBZ -> {
                    val pages = runCatching {
                        comicArchiveExtractor.extractAllPages(uri, book.id)
                    }.getOrDefault(emptyList())
                    if (pages.isEmpty()) {
                        _uiState.value = ComicPdfUiState.Error("No se encontraron imágenes dentro del archivo ${book.format.name}.")
                        return@launch
                    }
                    // Si el cómic/manga no tenía portada guardada, usar la primera página extraída
                    val hasCover = !book.coverPath.isNullOrBlank() && File(book.coverPath).exists()
                    if (!hasCover) {
                        val savedCover = comicArchiveExtractor.saveCoverFromPageFile(book.id, pages.first())
                        if (!savedCover.isNullOrBlank()) {
                            bookDao.updateCoverPath(book.id, savedCover)
                        }
                    }
                    val startPage = book.currentPage.coerceIn(0, pages.lastIndex)
                    _uiState.value = ComicPdfUiState.Ready(
                        bookId = book.id,
                        title = book.title,
                        format = book.format,
                        category = book.category,
                        totalPages = pages.size,
                        initialPage = startPage,
                        readingMode = defaultMode,
                        archivePages = pages,
                        nextIssueId = nextIssue?.id,
                        nextIssueTitle = nextIssue?.title
                    )
                }
                BookFormat.EPUB, BookFormat.TXT, BookFormat.FB2, BookFormat.HTML -> {
                    _uiState.value = ComicPdfUiState.Error("Este formato se abre con el lector de libros.")
                }
            }
        }
    }

    fun requestPdfPage(pageIndex: Int) {
        val state = _uiState.value as? ComicPdfUiState.Ready ?: return
        val uri = state.pdfUri ?: return
        val toLoad = listOf(pageIndex, pageIndex + 1, pageIndex - 1)
            .filter { it in 0 until state.totalPages }
            .filter { it !in _renderedPdfPages.value }

        toLoad.forEach { idx ->
            viewModelScope.launch {
                val file = pdfPageRenderer.renderPage(uri, state.bookId, idx)
                if (file != null) {
                    _renderedPdfPages.value = _renderedPdfPages.value + (idx to file)
                }
            }
        }
    }

    fun onPageChanged(pageIndex: Int) {
        val state = _uiState.value as? ComicPdfUiState.Ready ?: return
        val clamped = pageIndex.coerceIn(0, (state.totalPages - 1).coerceAtLeast(0))
        val progress = if (state.totalPages <= 1) {
            1f
        } else {
            ((clamped + 1).toFloat() / state.totalPages.toFloat()).coerceIn(0f, 1f)
        }
        if (state.format == BookFormat.PDF) {
            requestPdfPage(clamped)
        }
        viewModelScope.launch {
            bookDao.updatePageProgress(
                bookId = bookId,
                progress = progress,
                page = clamped,
                totalPages = state.totalPages,
                locatorJson = null,
                timestamp = System.currentTimeMillis()
            )
        }
    }

    fun setReadingMode(mode: ComicReadingMode) {
        val current = _uiState.value as? ComicPdfUiState.Ready ?: return
        _uiState.value = current.copy(readingMode = mode)
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            homePreferencesRepository.updateComicKeepScreenOn(enabled)
        }
    }

    fun setScrollSpeed(speed: ComicScrollSpeed) {
        viewModelScope.launch {
            homePreferencesRepository.updateComicScrollSpeed(speed)
        }
    }

    fun setProgressDisplayMode(mode: ProgressDisplayMode) {
        viewModelScope.launch {
            homePreferencesRepository.updateComicProgressDisplayMode(mode)
        }
    }

    fun markMangaReminderSeen() {
        viewModelScope.launch {
            homePreferencesRepository.updateMangaReminderSeen(true)
        }
    }

    fun setDoublePageLandscape(enabled: Boolean) {
        viewModelScope.launch {
            homePreferencesRepository.updateComicDoublePageLandscape(enabled)
        }
    }

    fun setAutoCrop(enabled: Boolean) {
        viewModelScope.launch {
            homePreferencesRepository.updateComicAutoCrop(enabled)
        }
    }

    fun setInvertColors(enabled: Boolean) {
        viewModelScope.launch {
            homePreferencesRepository.updateComicInvertColors(enabled)
        }
    }

    fun setContrast(value: Float) {
        viewModelScope.launch {
            homePreferencesRepository.updateComicContrast(value)
        }
    }

    fun setBrightness(value: Float) {
        viewModelScope.launch {
            homePreferencesRepository.updateComicBrightness(value)
        }
    }

    fun resetImageFilters() {
        viewModelScope.launch {
            homePreferencesRepository.updateComicInvertColors(false)
            homePreferencesRepository.updateComicContrast(1.0f)
            homePreferencesRepository.updateComicBrightness(0f)
        }
    }

    fun requestAutoCrop(sourceFile: File) {
        val key = sourceFile.absolutePath
        if (key in _croppedPages.value) return
        viewModelScope.launch {
            val cropped = comicAutoCropper.getCroppedFile(sourceFile)
            _croppedPages.value = _croppedPages.value + (key to cropped)
        }
    }

    fun recordSessionMinutes() {
        val elapsedMin = ((System.currentTimeMillis() - sessionStartedAt) / 60_000L).toInt().coerceAtLeast(1)
        viewModelScope.launch {
            homePreferencesRepository.recordReadingMinutes(elapsedMin)
        }
    }

    override fun onCleared() {
        super.onCleared()
        volumeKeyDispatcher.interceptVolumeKeys = false
    }
}
