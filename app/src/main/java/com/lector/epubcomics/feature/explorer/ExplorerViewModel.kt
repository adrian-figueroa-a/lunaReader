package com.lector.epubcomics.feature.explorer

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lector.epubcomics.core.database.AuthorizedFolderDao
import com.lector.epubcomics.core.database.BookDao
import com.lector.epubcomics.core.files.BookImporter
import com.lector.epubcomics.core.files.FileEntry
import com.lector.epubcomics.core.files.SafFileRepository
import com.lector.epubcomics.core.model.AuthorizedFolder
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.model.ContentCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ExplorerBreadcrumb(
    val title: String,
    val documentId: String?
)

data class ExplorerUiState(
    val rootFolders: List<AuthorizedFolder> = emptyList(),
    val folderFileCounts: Map<String, Int> = emptyMap(),
    val categoryFileCounts: Map<ContentCategory, Int> = emptyMap(),
    val activeTreeUri: Uri? = null,
    val breadcrumbs: List<ExplorerBreadcrumb> = emptyList(),
    val entries: List<FileEntry> = emptyList(),
    val importedUris: Set<String> = emptySet(),
    val importedCovers: Map<String, String?> = emptyMap(),
    val isLoading: Boolean = false,
    val importStatus: String? = null
)

@HiltViewModel
class ExplorerViewModel @Inject constructor(
    private val safFileRepository: SafFileRepository,
    private val bookImporter: BookImporter,
    authorizedFolderDao: AuthorizedFolderDao,
    private val bookDao: BookDao
) : ViewModel() {

    private val activeTreeUri = MutableStateFlow<Uri?>(null)
    private val breadcrumbs = MutableStateFlow<List<ExplorerBreadcrumb>>(emptyList())
    private val entries = MutableStateFlow<List<FileEntry>>(emptyList())
    private val isLoading = MutableStateFlow(false)
    private val importStatus = MutableStateFlow<String?>(null)

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    val uiState: StateFlow<ExplorerUiState> = combine(
        authorizedFolderDao.observeAll(),
        bookDao.observeAllBooks(),
        activeTreeUri,
        breadcrumbs,
        entries,
        isLoading,
        importStatus
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val folders = (values[0] as List<com.lector.epubcomics.core.database.AuthorizedFolderEntity>).map {
            AuthorizedFolder(
                treeUri = it.treeUri,
                displayName = it.displayName,
                defaultCategory = it.defaultCategory,
                addedAt = it.addedAt
            )
        }
        @Suppress("UNCHECKED_CAST")
        val books = values[1] as List<com.lector.epubcomics.core.database.BookEntity>
        val tree = values[2] as Uri?
        @Suppress("UNCHECKED_CAST")
        val crumbs = values[3] as List<ExplorerBreadcrumb>
        @Suppress("UNCHECKED_CAST")
        val currentEntries = values[4] as List<FileEntry>
        val loading = values[5] as Boolean
        val status = values[6] as String?

        val folderCounts = folders.associate { folder ->
            val prefix = folder.treeUri.substringBefore("/document/")
            folder.treeUri to books.count { it.uri.startsWith(prefix) }
        }
        val categoryCounts = ContentCategory.entries.associateWith { cat ->
            books.count { it.category == cat }
        }

        ExplorerUiState(
            rootFolders = folders,
            folderFileCounts = folderCounts,
            categoryFileCounts = categoryCounts,
            activeTreeUri = tree,
            breadcrumbs = crumbs,
            entries = currentEntries,
            importedUris = books.mapTo(HashSet()) { it.uri },
            importedCovers = books.associate { it.uri to it.coverPath },
            isLoading = loading,
            importStatus = status
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExplorerUiState()
    )

    fun onFolderPicked(uri: Uri, defaultCategory: ContentCategory? = null) {
        viewModelScope.launch {
            safFileRepository.persistFolder(uri, defaultCategory)
            _events.emit("Carpeta añadida")
            importFolderContents(uri, defaultCategory)
        }
    }

    fun rescanFolder(folder: AuthorizedFolder) {
        viewModelScope.launch {
            importFolderContents(folder.treeUri.toUri(), folder.defaultCategory)
        }
    }

    /** Añade automáticamente a la biblioteca todos los archivos compatibles de la carpeta y subcarpetas. */
    private suspend fun importFolderContents(treeUri: Uri, categoryHint: ContentCategory?) {
        importStatus.value = "Buscando libros, cómics y mangas..."
        val knownUris = bookDao.observeAllBooks().first().mapTo(HashSet()) { it.uri }
        val files = runCatching { safFileRepository.listBooksRecursively(treeUri) }
            .getOrDefault(emptyList())

        var added = 0
        files.forEachIndexed { index, file ->
            importStatus.value = "Importando ${index + 1} de ${files.size}..."
            val wasKnown = file.uri in knownUris
            val result = runCatching {
                bookImporter.importFromUri(
                    uri = file.uri.toUri(),
                    fileNameHint = file.name,
                    formatHint = file.format,
                    categoryHint = categoryHint,
                    folderNameHint = file.parentFolderName
                )
            }.getOrNull()
            if (result != null && !wasKnown) added++
        }
        importStatus.value = null

        _events.emit(
            when {
                files.isEmpty() -> "No se encontraron archivos compatibles (.epub, .pdf, .cbr, .cbz)"
                added == 0 -> "Todos los archivos de la carpeta ya estaban en la biblioteca"
                else -> "Se añadieron $added archivos a la biblioteca"
            }
        )
    }

    fun onFilePicked(uri: Uri, categoryHint: ContentCategory? = null) {
        viewModelScope.launch {
            isLoading.value = true
            val imported = bookImporter.importFromUri(uri, categoryHint = categoryHint)
            isLoading.value = false
            if (imported != null) {
                _events.emit("Añadido a tu biblioteca: ${imported.title}")
            } else {
                _events.emit("Formato no compatible (usa .epub, .pdf, .cbr o .cbz)")
            }
        }
    }

    fun removeFolder(treeUri: String) {
        viewModelScope.launch {
            safFileRepository.removeFolder(treeUri)
            if (activeTreeUri.value?.toString() == treeUri) {
                navigateToRoot()
            }
        }
    }

    fun openRootFolder(folder: AuthorizedFolder) {
        val uri = folder.treeUri.toUri()
        activeTreeUri.value = uri
        breadcrumbs.value = listOf(ExplorerBreadcrumb(title = folder.displayName, documentId = null))
        loadDirectory(uri, null)
    }

    fun openSubfolder(entry: FileEntry) {
        val uri = activeTreeUri.value ?: return
        breadcrumbs.value = breadcrumbs.value + ExplorerBreadcrumb(
            title = entry.name,
            documentId = entry.documentId
        )
        loadDirectory(uri, entry.documentId)
    }

    fun navigateToRoot() {
        activeTreeUri.value = null
        breadcrumbs.value = emptyList()
        entries.value = emptyList()
    }

    fun navigateToBreadcrumb(index: Int) {
        val uri = activeTreeUri.value ?: return
        val target = breadcrumbs.value.getOrNull(index) ?: return
        breadcrumbs.value = breadcrumbs.value.take(index + 1)
        loadDirectory(uri, target.documentId)
    }

    fun navigateUp(): Boolean {
        val currentCrumbs = breadcrumbs.value
        if (activeTreeUri.value == null) return false
        if (currentCrumbs.size <= 1) {
            navigateToRoot()
        } else {
            navigateToBreadcrumb(currentCrumbs.lastIndex - 1)
        }
        return true
    }

    fun importEntry(
        entry: FileEntry,
        categoryHint: ContentCategory? = null,
        onImported: ((String, BookFormat) -> Unit)? = null
    ) {
        val currentSubfolderPath = breadcrumbs.value
            .drop(1)
            .joinToString("/") { it.title }
            .ifBlank { null }
        viewModelScope.launch {
            val imported = bookImporter.importFromUri(
                uri = entry.uri.toUri(),
                fileNameHint = entry.name,
                formatHint = entry.format,
                categoryHint = categoryHint,
                folderNameHint = currentSubfolderPath
            )
            if (imported != null) {
                if (onImported != null) {
                    onImported(imported.id, imported.format)
                } else {
                    _events.emit("Añadido a tu biblioteca: ${imported.title}")
                }
            }
        }
    }

    private fun loadDirectory(treeUri: Uri, documentId: String?) {
        viewModelScope.launch {
            isLoading.value = true
            entries.value = runCatching {
                safFileRepository.listChildren(treeUri, documentId)
            }.getOrDefault(emptyList())
            isLoading.value = false
        }
    }
}
