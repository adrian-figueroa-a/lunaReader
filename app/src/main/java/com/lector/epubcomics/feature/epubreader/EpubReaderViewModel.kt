package com.lector.epubcomics.feature.epubreader

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lector.epubcomics.core.database.BookDao
import com.lector.epubcomics.core.database.BookmarkDao
import com.lector.epubcomics.core.database.BookmarkEntity
import com.lector.epubcomics.core.database.HighlightDao
import com.lector.epubcomics.core.database.HighlightEntity
import com.lector.epubcomics.core.files.TextToEpubConverter
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.reader.epub.EpubPreferencesRepository
import com.lector.epubcomics.core.reader.epub.EpubTtsManager
import com.lector.epubcomics.core.reader.epub.OrientationLock
import com.lector.epubcomics.core.reader.epub.PageAnimationMode
import com.lector.epubcomics.core.reader.epub.ProgressDisplayMode
import com.lector.epubcomics.core.reader.epub.ReaderFontOption
import com.lector.epubcomics.core.reader.epub.ReaderSettingsState
import com.lector.epubcomics.core.reader.epub.ReaderTextAlignOption
import com.lector.epubcomics.core.reader.epub.VolumeKeyAction
import com.lector.epubcomics.core.reader.epub.VolumeKeyDispatcher
import com.lector.epubcomics.feature.library.HomePreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import org.json.JSONObject
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.publication.services.search.search
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.toUrl
import org.readium.r2.streamer.PublicationOpener
import javax.inject.Inject

sealed interface EpubReaderUiState {
    data object Loading : EpubReaderUiState
    data class Error(val message: String) : EpubReaderUiState
    data class Ready(
        val title: String,
        val publication: Publication,
        val navigatorFactory: EpubNavigatorFactory,
        val initialLocator: Locator?,
        val tableOfContents: List<Link>,
        val positions: List<Locator>
    ) : EpubReaderUiState {
        val totalPages: Int get() = positions.size
    }
}

@HiltViewModel
class EpubReaderViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle,
    private val bookDao: BookDao,
    private val bookmarkDao: BookmarkDao,
    private val highlightDao: HighlightDao,
    private val assetRetriever: AssetRetriever,
    private val publicationOpener: PublicationOpener,
    private val preferencesRepository: EpubPreferencesRepository,
    private val homePreferencesRepository: HomePreferencesRepository,
    private val ttsManager: EpubTtsManager,
    private val volumeKeyDispatcher: VolumeKeyDispatcher
) : ViewModel() {

    private val bookId: String = checkNotNull(savedStateHandle["bookId"])
    private val sessionStartedAt = System.currentTimeMillis()

    private val _uiState = MutableStateFlow<EpubReaderUiState>(EpubReaderUiState.Loading)
    val uiState: StateFlow<EpubReaderUiState> = _uiState.asStateFlow()

    private val _currentLocator = MutableStateFlow<Locator?>(null)
    val currentLocator: StateFlow<Locator?> = _currentLocator.asStateFlow()

    val eInkMode: StateFlow<Boolean> = homePreferencesRepository.settings
        .map { it.eInkMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val customFontPath: StateFlow<String?> = homePreferencesRepository.settings
        .map { it.customFontPath }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val customFontName: StateFlow<String?> = homePreferencesRepository.settings
        .map { it.customFontName }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val settings: StateFlow<ReaderSettingsState> = preferencesRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReaderSettingsState()
    )

    val bookmarks: StateFlow<List<BookmarkEntity>> = bookmarkDao.observeForBook(bookId).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val highlights: StateFlow<List<HighlightEntity>> = highlightDao.observeForBook(bookId).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _searchResults = MutableStateFlow<List<Locator>>(emptyList())
    val searchResults: StateFlow<List<Locator>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    val isSpeaking: StateFlow<Boolean> = ttsManager.isSpeaking
    val speechRate: StateFlow<Float> = ttsManager.speechRate
    val volumeKeyEvents: SharedFlow<VolumeKeyAction> = volumeKeyDispatcher.events

    private val _sleepTimerMinutesLeft = MutableStateFlow<Int?>(null)
    val sleepTimerMinutesLeft: StateFlow<Int?> = _sleepTimerMinutesLeft.asStateFlow()
    private var sleepTimerJob: Job? = null

    fun setVolumeInterception(enabled: Boolean) {
        volumeKeyDispatcher.interceptVolumeKeys = enabled
    }

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var openedPublication: Publication? = null

    init {
        openBook()
    }

    private fun openBook() {
        viewModelScope.launch {
            _uiState.value = EpubReaderUiState.Loading
            val book = bookDao.getById(bookId)
            if (book == null) {
                _uiState.value = EpubReaderUiState.Error("No se encontró el libro en la biblioteca.")
                return@launch
            }

            val url: AbsoluteUrl? = if (book.format == BookFormat.EPUB) {
                book.uri.toUri().toUrl() as? AbsoluteUrl
            } else {
                val converted = TextToEpubConverter.getOrCreateEpub(
                    context = context,
                    uri = book.uri.toUri(),
                    bookId = book.id,
                    format = book.format,
                    title = book.title,
                    author = book.author
                )
                converted?.toUri()?.toUrl() as? AbsoluteUrl
            }
            if (url == null) {
                _uiState.value = EpubReaderUiState.Error("No se pudo preparar el archivo para lectura.")
                return@launch
            }

            val asset = when (val assetResult = assetRetriever.retrieve(url)) {
                is Try.Success -> assetResult.value
                is Try.Failure -> {
                    _uiState.value = EpubReaderUiState.Error("No se pudo acceder al archivo EPUB.")
                    return@launch
                }
            }

            val publication = when (val openResult = publicationOpener.open(asset, allowUserInteraction = true)) {
                is Try.Success -> openResult.value
                is Try.Failure -> {
                    asset.close()
                    _uiState.value = EpubReaderUiState.Error("No se pudo abrir el EPUB.")
                    return@launch
                }
            }

            openedPublication = publication
            val initialLocator = book.locatorJson?.let { json ->
                runCatching { Locator.fromJSON(JSONObject(json)) }.getOrNull()
            }
            _currentLocator.value = initialLocator
            val positions = runCatching { publication.positions() }.getOrDefault(emptyList())

            val navigatorFactory = EpubNavigatorFactory(publication)
            _uiState.value = EpubReaderUiState.Ready(
                title = book.title,
                publication = publication,
                navigatorFactory = navigatorFactory,
                initialLocator = initialLocator,
                tableOfContents = flattenToc(publication.tableOfContents),
                positions = positions
            )
        }
    }

    fun onLocatorChanged(locator: Locator) {
        _currentLocator.value = locator
        val progress = locator.locations.totalProgression?.toFloat()?.coerceIn(0f, 1f) ?: 0f
        val page = locator.locations.position ?: 0
        viewModelScope.launch {
            bookDao.updateProgress(
                bookId = bookId,
                progress = progress,
                page = page,
                locatorJson = locator.toJSON().toString(),
                timestamp = System.currentTimeMillis()
            )
        }
    }

    fun remainingPagesInChapter(locator: Locator?, positions: List<Locator>): Int? {
        val current = locator ?: return null
        val currentPos = current.locations.position ?: return null
        val chapterPositions = positions.filter { it.href == current.href }
        val lastChapterPos = chapterPositions.maxOfOrNull { it.locations.position ?: 0 } ?: return null
        return (lastChapterPos - currentPos).coerceAtLeast(0)
    }

    fun searchInBook(query: String) {
        val pub = openedPublication ?: return
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _isSearching.value = true
            val found = mutableListOf<Locator>()
            withContext(Dispatchers.IO) {
                val iterator = pub.search(query)
                if (iterator != null) {
                    var count = 0
                    while (count < 5) {
                        val page = iterator.next().getOrNull() ?: break
                        found.addAll(page.locators)
                        count++
                        if (found.size >= 50) break
                    }
                    iterator.close()
                }
            }
            _searchResults.value = found
            _isSearching.value = false
        }
    }

    fun clearSearch() {
        _searchResults.value = emptyList()
    }

    fun addBookmark() {
        val locator = _currentLocator.value ?: return
        viewModelScope.launch {
            val pct = ((locator.locations.totalProgression ?: 0.0) * 100).toInt()
            val pos = locator.locations.position
            val label = buildString {
                append(locator.title?.takeIf { it.isNotBlank() } ?: "Marcador")
                if (pos != null) append(" · Pág. $pos")
                append(" ($pct%)")
            }
            bookmarkDao.insert(
                BookmarkEntity(
                    bookId = bookId,
                    label = label,
                    pageNumber = pos,
                    locatorJson = locator.toJSON().toString(),
                    createdAt = System.currentTimeMillis()
                )
            )
            _events.emit("Marcador guardado")
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { bookmarkDao.delete(id) }
    }

    fun saveHighlight(locator: Locator, selectedText: String, note: String?, colorArgb: Int) {
        viewModelScope.launch {
            highlightDao.insert(
                HighlightEntity(
                    bookId = bookId,
                    selectedText = selectedText,
                    note = note?.takeIf { it.isNotBlank() },
                    colorArgb = colorArgb,
                    locatorJson = locator.toJSON().toString(),
                    createdAt = System.currentTimeMillis()
                )
            )
            _events.emit("Resaltado guardado")
        }
    }

    fun deleteHighlight(id: Long) {
        viewModelScope.launch { highlightDao.delete(id) }
    }

    fun speakCurrentChapterText(text: String) {
        if (text.isBlank()) {
            viewModelScope.launch { _events.emit("No hay texto visible para leer en voz alta") }
            return
        }
        ttsManager.speak(text)
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun setSpeechRate(rate: Float) {
        ttsManager.setRate(rate)
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _sleepTimerMinutesLeft.value = null
            return
        }
        _sleepTimerMinutesLeft.value = minutes
        sleepTimerJob = viewModelScope.launch {
            var remaining = minutes
            while (remaining > 0) {
                delay(60_000L)
                remaining -= 1
                _sleepTimerMinutesLeft.value = if (remaining > 0) remaining else null
            }
            ttsManager.stop()
            _events.emit("Temporizador finalizado: lectura en voz alta detenida")
        }
    }

    fun updateTheme(theme: Theme) = viewModelScope.launch { preferencesRepository.updateTheme(theme) }
    fun updateFontSize(fontSize: Double) = viewModelScope.launch { preferencesRepository.updateFontSize(fontSize) }
    fun updateScroll(scroll: Boolean) = viewModelScope.launch { preferencesRepository.updateScroll(scroll) }
    fun updateFontOption(option: ReaderFontOption) = viewModelScope.launch { preferencesRepository.updateFontOption(option) }
    fun updateLineHeight(lineHeight: Double) = viewModelScope.launch { preferencesRepository.updateLineHeight(lineHeight) }
    fun updatePageMargins(margins: Double) = viewModelScope.launch { preferencesRepository.updatePageMargins(margins) }
    fun updateTextAlign(option: ReaderTextAlignOption) = viewModelScope.launch { preferencesRepository.updateTextAlign(option) }
    fun updateHyphens(enabled: Boolean) = viewModelScope.launch { preferencesRepository.updateHyphens(enabled) }
    fun updatePageAnimation(mode: PageAnimationMode) = viewModelScope.launch { preferencesRepository.updatePageAnimation(mode) }
    fun updatePageAnimationDuration(ms: Int) = viewModelScope.launch { preferencesRepository.updatePageAnimationDuration(ms) }
    fun updateProgressDisplayMode(mode: ProgressDisplayMode) = viewModelScope.launch { preferencesRepository.updateProgressDisplayMode(mode) }
    fun updateOrientationLock(lock: OrientationLock) = viewModelScope.launch { preferencesRepository.updateOrientationLock(lock) }
    fun updateKeepScreenOn(enabled: Boolean) = viewModelScope.launch { preferencesRepository.updateKeepScreenOn(enabled) }
    fun updateVolumeKeys(enabled: Boolean) = viewModelScope.launch { preferencesRepository.updateVolumeKeys(enabled) }
    fun updateBrightness(brightness: Float) = viewModelScope.launch { preferencesRepository.updateBrightness(brightness) }

    private fun flattenToc(links: List<Link>): List<Link> {
        val result = mutableListOf<Link>()
        for (link in links) {
            result.add(link)
            if (link.children.isNotEmpty()) {
                result.addAll(flattenToc(link.children))
            }
        }
        return result
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
                    } ?: "Fuente personalizada.ttf"
                    val ext = displayName.substringAfterLast('.', "ttf").lowercase()
                    if (ext !in setOf("ttf", "otf")) return@runCatching null
                    val fontsDir = File(context.filesDir, "fonts").apply { mkdirs() }
                    val outFile = File(fontsDir, "custom_font.$ext")
                    val maxFontBytes = 10L * 1024 * 1024
                    var total = 0L
                    val buf = ByteArray(16384)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { out ->
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                total += read
                                if (total > maxFontBytes) {
                                    outFile.delete()
                                    return@runCatching null
                                }
                                out.write(buf, 0, read)
                            }
                        }
                    } ?: return@runCatching null
                    if (total > 0L) outFile.absolutePath to displayName.substringBeforeLast('.') else null
                }.getOrNull()
            }
            if (saved != null) {
                homePreferencesRepository.updateCustomFont(saved.first, saved.second)
                _events.emit("Fuente aplicada: ${saved.second}")
            } else {
                _events.emit("Selecciona un archivo .ttf o .otf válido (máx. 10 MB)")
            }
        }
    }

    fun clearCustomFont() {
        viewModelScope.launch {
            homePreferencesRepository.updateCustomFont(null, null)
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
        sleepTimerJob?.cancel()
        volumeKeyDispatcher.interceptVolumeKeys = false
        ttsManager.stop()
        openedPublication?.close()
    }
}
