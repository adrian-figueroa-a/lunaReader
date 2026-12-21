package com.lector.epubcomics.feature.library

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.model.BookItem
import com.lector.epubcomics.core.model.ContentCategory
import com.lector.epubcomics.core.ui.i18n.LocalAppStrings
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    onOpenExplorer: () -> Unit,
    onOpenStats: () -> Unit = {},
    onOpenBook: (BookItem) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onlineResults by viewModel.onlineResults.collectAsStateWithLifecycle()
    val isSearchingOnline by viewModel.isSearchingOnline.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri) { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackup(uri) { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val exportHighlightsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            viewModel.exportHighlightsMarkdown(uri) { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    var showHomeOptions by remember { mutableStateOf(false) }
    var actionBook by remember { mutableStateOf<BookItem?>(null) }
    var editingBook by remember { mutableStateOf<BookItem?>(null) }
    var taggingBook by remember { mutableStateOf<BookItem?>(null) }

    val isSmallScreen = LocalConfiguration.current.screenWidthDp < 600
    val showAllSections = !isSmallScreen && uiState.showRecent
    val readingLayoutMode = if (isSmallScreen) HomeLayoutMode.GALLERY else uiState.layoutMode

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.statusBarsIgnoringVisibility
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                ),
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { Text("lunaReader") },
                actions = {
                    if (isSmallScreen) {
                        IconButton(onClick = onOpenStats) {
                            Icon(
                                imageVector = Icons.Outlined.BarChart,
                                contentDescription = strings.navStats
                            )
                        }
                    }
                    IconButton(onClick = { showHomeOptions = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Configuración"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (uiState.isEmpty) {
            EmptyLibraryState(
                onOpenExplorer = onOpenExplorer,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                val showBooksSection = uiState.readingBooks.isNotEmpty() ||
                    (showAllSections && uiState.recentBooks.isNotEmpty())
                val showComicsSection = uiState.readingComics.isNotEmpty() ||
                    (showAllSections && uiState.recentComics.isNotEmpty())
                val showMangaSection = uiState.readingManga.isNotEmpty() ||
                    (showAllSections && uiState.recentManga.isNotEmpty())

                // ---- Sección LIBROS ----
                if (showBooksSection) {
                    item(key = "header_books") { HomeTypeHeader(strings.books) }
                }
                if (uiState.readingBooks.isNotEmpty()) {
                    item(key = "reading_books") {
                        BookSection(
                            title = strings.reading,
                            items = uiState.readingBooks,
                            layoutMode = readingLayoutMode,
                            columns = uiState.thumbnailSize.columns,
                            showProgress = true,
                            onBookClick = onOpenBook,
                            onBookLongClick = { actionBook = it }
                        )
                    }
                }
                if (showAllSections && uiState.recentBooks.isNotEmpty()) {
                    item(key = "recent_books") {
                        BookSection(
                            title = strings.recentlyAdded,
                            items = uiState.recentBooks,
                            layoutMode = uiState.layoutMode,
                            columns = uiState.thumbnailSize.columns,
                            showProgress = false,
                            onBookClick = onOpenBook,
                            onBookLongClick = { actionBook = it }
                        )
                    }
                }

                // ---- Sección CÓMICS ----
                if (showComicsSection) {
                    if (showBooksSection) {
                        item(key = "div_comics") { SubtleSectionDivider() }
                    }
                    item(key = "header_comics") { HomeTypeHeader(strings.comics) }
                }
                if (uiState.readingComics.isNotEmpty()) {
                    item(key = "reading_comics") {
                        BookSection(
                            title = strings.reading,
                            items = uiState.readingComics,
                            layoutMode = readingLayoutMode,
                            columns = uiState.thumbnailSize.columns,
                            showProgress = true,
                            onBookClick = onOpenBook,
                            onBookLongClick = { actionBook = it }
                        )
                    }
                }
                if (showAllSections && uiState.recentComics.isNotEmpty()) {
                    item(key = "recent_comics") {
                        BookSection(
                            title = strings.recentlyAdded,
                            items = uiState.recentComics,
                            layoutMode = uiState.layoutMode,
                            columns = uiState.thumbnailSize.columns,
                            showProgress = false,
                            onBookClick = onOpenBook,
                            onBookLongClick = { actionBook = it }
                        )
                    }
                }

                // ---- Sección MANGA ----
                if (showMangaSection) {
                    if (showBooksSection || showComicsSection) {
                        item(key = "div_manga") { SubtleSectionDivider() }
                    }
                    item(key = "header_manga") { HomeTypeHeader(strings.manga) }
                }
                if (uiState.readingManga.isNotEmpty()) {
                    item(key = "reading_manga") {
                        BookSection(
                            title = strings.reading,
                            items = uiState.readingManga,
                            layoutMode = readingLayoutMode,
                            columns = uiState.thumbnailSize.columns,
                            showProgress = true,
                            onBookClick = onOpenBook,
                            onBookLongClick = { actionBook = it }
                        )
                    }
                }
                if (showAllSections && uiState.recentManga.isNotEmpty()) {
                    item(key = "recent_manga") {
                        BookSection(
                            title = strings.recentlyAdded,
                            items = uiState.recentManga,
                            layoutMode = uiState.layoutMode,
                            columns = uiState.thumbnailSize.columns,
                            showProgress = false,
                            onBookClick = onOpenBook,
                            onBookLongClick = { actionBook = it }
                        )
                    }
                }

                // ---- Sección FAVORITOS ----
                val showFavoritesSection = uiState.showFavorites && uiState.favoriteItems.isNotEmpty()
                if (showFavoritesSection) {
                    if (showBooksSection || showComicsSection || showMangaSection) {
                        item(key = "div_favorites") { SubtleSectionDivider() }
                    }
                    item(key = "favorites_section") {
                        BookSection(
                            title = "Favoritos",
                            items = uiState.favoriteItems,
                            layoutMode = readingLayoutMode,
                            columns = uiState.thumbnailSize.columns,
                            showProgress = true,
                            onBookClick = onOpenBook,
                            onBookLongClick = { actionBook = it }
                        )
                    }
                }

                // ---- Sección RECOMENDADOS ----
                if (uiState.showRecommendations && uiState.recommendedItems.isNotEmpty()) {
                    if (showBooksSection || showComicsSection || showMangaSection || showFavoritesSection) {
                        item(key = "div_recommended") { SubtleSectionDivider() }
                    }
                    item(key = "recommended_section") {
                        RecommendedSection(
                            items = uiState.recommendedItems,
                            onRefresh = viewModel::refreshRecommendations,
                            onBookClick = onOpenBook,
                            onBookLongClick = { actionBook = it }
                        )
                    }
                }

                if (!showBooksSection && !showComicsSection && !showMangaSection &&
                    !showFavoritesSection &&
                    (!uiState.showRecommendations || uiState.recommendedItems.isEmpty())
                ) {
                    item(key = "home_empty_hint") {
                        Text(
                            text = "Aún no estás leyendo nada. Abre un libro, cómic o manga desde Biblioteca.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 48.dp)
                        )
                    }
                }
            }
        }
    }

    if (showHomeOptions) {
        HomeOptionsDialog(
            layoutMode = uiState.layoutMode,
            readingLimit = uiState.readingLimit,
            appThemeMode = uiState.appThemeMode,
            appColorPalette = uiState.appColorPalette,
            appLanguage = uiState.appLanguage,
            showRecommendations = uiState.showRecommendations,
            showRecent = uiState.showRecent,
            showFavorites = uiState.showFavorites,
            eInkMode = uiState.eInkMode,
            onLayoutModeChange = viewModel::updateLayoutMode,
            onReadingLimitChange = viewModel::updateReadingLimit,
            onAppThemeModeChange = viewModel::updateAppThemeMode,
            onAppColorPaletteChange = viewModel::updateAppColorPalette,
            onAppLanguageChange = viewModel::updateAppLanguage,
            onShowRecommendationsChange = viewModel::updateShowRecommendations,
            onShowRecentChange = viewModel::updateShowRecent,
            onShowFavoritesChange = viewModel::updateShowFavorites,
            onEInkModeChange = viewModel::updateEInkMode,
            onExportBackup = {
                showHomeOptions = false
                exportBackupLauncher.launch("lunareader_backup.json")
            },
            onImportBackup = {
                showHomeOptions = false
                importBackupLauncher.launch(arrayOf("application/json", "*/*"))
            },
            onExportHighlightsMarkdown = {
                showHomeOptions = false
                exportHighlightsLauncher.launch("lunareader_notas.md")
            },
            onDismiss = { showHomeOptions = false }
        )
    }

    actionBook?.let { book ->
        BookActionsDialog(
            book = book,
            onDismiss = { actionBook = null },
            onEditMetadata = {
                actionBook = null
                editingBook = book
            },
            onEditTags = {
                actionBook = null
                taggingBook = book
            },
            onMarkFinished = {
                viewModel.markFinished(book.id)
                actionBook = null
            },
            onMarkUnread = {
                viewModel.markUnread(book.id)
                actionBook = null
            },
            onDelete = {
                viewModel.deleteFromLibrary(book.id)
                actionBook = null
            }
        )
    }

    taggingBook?.let { book ->
        EditBookTagsDialog(
            book = book,
            onDismiss = { taggingBook = null },
            onSave = { newTags ->
                viewModel.updateBookTags(book.id, newTags)
                taggingBook = null
            }
        )
    }

    editingBook?.let { book ->
        EditBookMetadataDialog(
            book = book,
            onlineResults = onlineResults,
            isSearchingOnline = isSearchingOnline,
            onSearchOnline = viewModel::searchOnlineMetadata,
            onClearOnline = viewModel::clearOnlineResults,
            onDismiss = { editingBook = null },
            onSave = { newTitle, newAuthor, newRating, coverUrl ->
                viewModel.updateBookMetadata(book.id, newTitle, newAuthor, newRating, coverUrl)
                editingBook = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BibliotecaScreen(
    onOpenExplorer: () -> Unit,
    onOpenBook: (BookItem) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onlineResults by viewModel.onlineResults.collectAsStateWithLifecycle()
    val isSearchingOnline by viewModel.isSearchingOnline.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current

    var actionBook by remember { mutableStateOf<BookItem?>(null) }
    var editingBook by remember { mutableStateOf<BookItem?>(null) }
    var taggingBook by remember { mutableStateOf<BookItem?>(null) }
    var actionCollection by remember { mutableStateOf<BookCollection?>(null) }
    var renamingCollection by remember { mutableStateOf<BookCollection?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var activeCollectionKey by remember { mutableStateOf<String?>(null) }

    val activeCollection = activeCollectionKey?.let { key ->
        uiState.libraryCollections.firstOrNull { it.key == key }
    }
    val inFolderHierarchy = uiState.bibliotecaViewMode == BibliotecaViewMode.FOLDERS &&
        uiState.currentFolderPath != null

    BackHandler(enabled = activeCollectionKey != null || inFolderHierarchy) {
        if (activeCollectionKey != null) {
            activeCollectionKey = null
        } else {
            viewModel.navigateFolderUp()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.statusBarsIgnoringVisibility
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                ),
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = when {
                            activeCollection != null -> activeCollection.name
                            inFolderHierarchy -> uiState.currentFolderPath!!.substringAfterLast('/')
                            else -> strings.navLibrary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (activeCollection != null) {
                        IconButton(onClick = { activeCollectionKey = null }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Volver a colecciones"
                            )
                        }
                    } else if (inFolderHierarchy) {
                        IconButton(onClick = viewModel::navigateFolderUp) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Subir carpeta"
                            )
                        }
                    }
                },
                actions = {
                    if (activeCollection != null) {
                        IconButton(onClick = { renamingCollection = activeCollection }) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Renombrar colección"
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (showSearchBar) {
                                viewModel.setSearchQuery("")
                                showSearchBar = false
                            } else {
                                showSearchBar = true
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = "Buscar"
                        )
                    }
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                            contentDescription = "Ordenar y vista"
                        )
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        Text(
                            text = "Ordenar por",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        LibrarySort.entries.forEach { sort ->
                            DropdownMenuItem(
                                text = { Text(sort.label) },
                                onClick = {
                                    viewModel.setSort(sort)
                                    showSortMenu = false
                                },
                                trailingIcon = {
                                    if (uiState.selectedSort == sort) {
                                        Icon(Icons.Outlined.Check, contentDescription = null)
                                    }
                                }
                            )
                        }
                        HorizontalDivider()
                        Text(
                            text = "Vista",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        BibliotecaViewMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label) },
                                onClick = {
                                    viewModel.updateBibliotecaViewMode(mode)
                                    activeCollectionKey = null
                                    showSortMenu = false
                                },
                                trailingIcon = {
                                    if (uiState.bibliotecaViewMode == mode) {
                                        Icon(Icons.Outlined.Check, contentDescription = null)
                                    }
                                }
                            )
                        }
                        HorizontalDivider()
                        Text(
                            text = "Tamaño de miniaturas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        ThumbnailSize.entries.forEach { size ->
                            DropdownMenuItem(
                                text = { Text(size.label) },
                                onClick = {
                                    viewModel.updateThumbnailSize(size)
                                    showSortMenu = false
                                },
                                trailingIcon = {
                                    if (uiState.thumbnailSize == size) {
                                        Icon(Icons.Outlined.Check, contentDescription = null)
                                    }
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Leyendo") },
                            onClick = {
                                viewModel.setOnlyReading(!uiState.onlyReading)
                                showSortMenu = false
                            },
                            trailingIcon = {
                                if (uiState.onlyReading) {
                                    Icon(Icons.Outlined.Check, contentDescription = null)
                                }
                            }
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (uiState.isEmpty) {
            EmptyLibraryState(
                onOpenExplorer = onOpenExplorer,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showSearchBar) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = { Text("Buscar por título, autor o carpeta...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                if (activeCollection == null && !inFolderHierarchy) {
                    val selectedTabIndex = when (uiState.selectedCategory) {
                        ContentCategory.BOOK -> 0
                        ContentCategory.COMIC -> 1
                        ContentCategory.MANGA -> 2
                    }
                    TabRow(selectedTabIndex = selectedTabIndex) {
                        Tab(
                            selected = uiState.selectedCategory == ContentCategory.BOOK,
                            onClick = {
                                viewModel.setCategory(ContentCategory.BOOK)
                                activeCollectionKey = null
                            },
                            text = { Text(strings.books) }
                        )
                        Tab(
                            selected = uiState.selectedCategory == ContentCategory.COMIC,
                            onClick = {
                                viewModel.setCategory(ContentCategory.COMIC)
                                activeCollectionKey = null
                            },
                            text = { Text(strings.comics) }
                        )
                        Tab(
                            selected = uiState.selectedCategory == ContentCategory.MANGA,
                            onClick = {
                                viewModel.setCategory(ContentCategory.MANGA)
                                activeCollectionKey = null
                            },
                            text = { Text(strings.manga) }
                        )
                    }
                    if (uiState.availableTags.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "tag_all") {
                                FilterChip(
                                    selected = uiState.selectedTag == null,
                                    onClick = { viewModel.setSelectedTag(null) },
                                    label = { Text("Todas") }
                                )
                            }
                            items(uiState.availableTags, key = { "tag_$it" }) { tag ->
                                FilterChip(
                                    selected = uiState.selectedTag.equals(tag, ignoreCase = true),
                                    onClick = { viewModel.setSelectedTag(tag) },
                                    label = { Text(tag) }
                                )
                            }
                        }
                    }
                }

                if (inFolderHierarchy) {
                    LibraryFolderBreadcrumbs(
                        currentPath = uiState.currentFolderPath!!,
                        rootLabel = when (uiState.selectedCategory) {
                            ContentCategory.BOOK -> strings.books
                            ContentCategory.COMIC -> strings.comics
                            ContentCategory.MANGA -> strings.manga
                        },
                        onNavigateToPath = viewModel::navigateToFolderPath
                    )
                    HorizontalDivider()
                }

                val visibleItems = activeCollection?.items ?: uiState.libraryItems
                val columns = uiState.thumbnailSize.columns

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 108.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (visibleItems.isEmpty()) {
                        item(key = "library_empty_hint") {
                            Text(
                                text = when {
                                    uiState.searchQuery.isNotBlank() -> "No hay resultados para «${uiState.searchQuery}»."
                                    uiState.onlyReading -> "No tienes elementos en lectura en esta sección."
                                    uiState.selectedCategory == ContentCategory.BOOK -> "No hay libros en tu biblioteca."
                                    uiState.selectedCategory == ContentCategory.COMIC -> "No hay cómics en tu biblioteca."
                                    else -> "No hay mangas en tu biblioteca."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 48.dp)
                            )
                        }
                    } else if (uiState.bibliotecaViewMode == BibliotecaViewMode.FOLDERS && activeCollection == null) {
                        if (uiState.folderNodes.isEmpty() && uiState.currentFolderItems.isEmpty()) {
                            item(key = "folder_empty_hint") {
                                Text(
                                    text = "Esta carpeta no tiene elementos.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 48.dp)
                                )
                            }
                        } else {
                            val folderRows = uiState.folderNodes.chunked(columns)
                            items(
                                items = folderRows,
                                key = { row -> "folder_row_${row.first().path}" }
                            ) { rowFolders ->
                                FolderGridRow(
                                    folders = rowFolders,
                                    columns = columns,
                                    onFolderClick = { node -> viewModel.openFolder(node.path) },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                            if (uiState.currentFolderItems.isNotEmpty()) {
                                val fileRows = uiState.currentFolderItems.chunked(columns)
                                items(
                                    items = fileRows,
                                    key = { row -> "folder_file_row_${row.first().id}" }
                                ) { rowItems ->
                                    BookGridRow(
                                        items = rowItems,
                                        columns = columns,
                                        showProgress = true,
                                        onBookClick = onOpenBook,
                                        onBookLongClick = { actionBook = it },
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    } else if (uiState.bibliotecaViewMode == BibliotecaViewMode.COLLECTIONS && activeCollection == null) {
                        val colRows = uiState.libraryCollections.chunked(columns)
                        items(
                            items = colRows,
                            key = { row -> "col_row_${row.first().key}" }
                        ) { rowCols ->
                            CollectionGridRow(
                                collections = rowCols,
                                columns = columns,
                                onCollectionClick = { col ->
                                    if (col.items.size == 1) {
                                        onOpenBook(col.items.first())
                                    } else {
                                        activeCollectionKey = col.key
                                    }
                                },
                                onCollectionLongClick = { col -> actionCollection = col },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        if (uiState.rootLibraryItems.isNotEmpty()) {
                            val looseRows = uiState.rootLibraryItems.chunked(columns)
                            items(
                                items = looseRows,
                                key = { row -> "loose_row_${row.first().id}" }
                            ) { rowItems ->
                                BookGridRow(
                                    items = rowItems,
                                    columns = columns,
                                    showProgress = true,
                                    onBookClick = onOpenBook,
                                    onBookLongClick = { actionBook = it },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    } else {
                        val effectiveMode = if (activeCollection != null && uiState.bibliotecaViewMode == BibliotecaViewMode.COLLECTIONS) {
                            BibliotecaViewMode.GRID
                        } else {
                            uiState.bibliotecaViewMode
                        }
                        when (effectiveMode) {
                            BibliotecaViewMode.GRID, BibliotecaViewMode.COLLECTIONS, BibliotecaViewMode.FOLDERS -> {
                                val rows = visibleItems.chunked(columns)
                                items(
                                    items = rows,
                                    key = { row -> "grid_lib_${row.first().id}" }
                                ) { rowItems ->
                                    BookGridRow(
                                        items = rowItems,
                                        columns = columns,
                                        showProgress = true,
                                        onBookClick = onOpenBook,
                                        onBookLongClick = { actionBook = it },
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                            BibliotecaViewMode.CAROUSEL -> {
                                item(key = "library_carousel") {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        items(
                                            items = visibleItems,
                                            key = { "carousel_${it.id}" }
                                        ) { book ->
                                            BookCoverCard(
                                                book = book,
                                                showProgress = true,
                                                onClick = { onOpenBook(book) },
                                                onLongClick = { actionBook = book },
                                                modifier = Modifier.width(172.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            BibliotecaViewMode.LIST -> {
                                items(
                                    items = visibleItems,
                                    key = { "library_${it.id}" }
                                ) { book ->
                                    LibraryListItem(
                                        book = book,
                                        onClick = { onOpenBook(book) },
                                        onActionsClick = { actionBook = book },
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    actionBook?.let { book ->
        BookActionsDialog(
            book = book,
            onDismiss = { actionBook = null },
            onEditMetadata = {
                actionBook = null
                editingBook = book
            },
            onEditTags = {
                actionBook = null
                taggingBook = book
            },
            onMarkFinished = {
                viewModel.markFinished(book.id)
                actionBook = null
            },
            onMarkUnread = {
                viewModel.markUnread(book.id)
                actionBook = null
            },
            onDelete = {
                viewModel.deleteFromLibrary(book.id)
                actionBook = null
            }
        )
    }

    taggingBook?.let { book ->
        EditBookTagsDialog(
            book = book,
            onDismiss = { taggingBook = null },
            onSave = { newTags ->
                viewModel.updateBookTags(book.id, newTags)
                taggingBook = null
            }
        )
    }

    actionCollection?.let { col ->
        CollectionActionsDialog(
            collectionName = col.name,
            onDismiss = { actionCollection = null },
            onRename = {
                actionCollection = null
                renamingCollection = col
            },
            onMarkAllRead = {
                viewModel.markCollectionFinished(col.key)
                actionCollection = null
            },
            onMarkAllUnread = {
                viewModel.markCollectionUnread(col.key)
                actionCollection = null
            }
        )
    }

    editingBook?.let { book ->
        EditBookMetadataDialog(
            book = book,
            onlineResults = onlineResults,
            isSearchingOnline = isSearchingOnline,
            onSearchOnline = viewModel::searchOnlineMetadata,
            onClearOnline = viewModel::clearOnlineResults,
            onDismiss = { editingBook = null },
            onSave = { newTitle, newAuthor, newRating, coverUrl ->
                viewModel.updateBookMetadata(book.id, newTitle, newAuthor, newRating, coverUrl)
                editingBook = null
            }
        )
    }
    renamingCollection?.let { col ->
        RenameCollectionDialog(
            currentName = col.name,
            onDismiss = { renamingCollection = null },
            onSave = { newName ->
                viewModel.renameCollection(col.key, newName)
                if (activeCollectionKey == col.key) {
                    val parent = col.parentPath
                    activeCollectionKey = if (!parent.isNullOrBlank()) "$parent/${newName.trim()}" else newName.trim()
                }
                renamingCollection = null
            }
        )
    }
}

@Composable
private fun LibraryFolderBreadcrumbs(
    currentPath: String,
    rootLabel: String,
    onNavigateToPath: (String?) -> Unit
) {
    val segments = currentPath.split('/').filter { it.isNotBlank() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = { onNavigateToPath(null) }) {
            Text(rootLabel)
        }
        segments.forEachIndexed { index, segment ->
            val targetPath = segments.take(index + 1).joinToString("/")
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { onNavigateToPath(targetPath) }) {
                Text(
                    text = segment,
                    fontWeight = if (index == segments.lastIndex) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun FolderGridRow(
    folders: List<FolderNode>,
    columns: Int,
    onFolderClick: (FolderNode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        folders.forEach { folder ->
            FolderCoverCard(
                folder = folder,
                onClick = { onFolderClick(folder) },
                modifier = Modifier.weight(1f)
            )
        }
        repeat((columns - folders.size).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun FolderCoverCard(
    folder: FolderNode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val coverFile = folder.coverPath?.let(::File)?.takeIf { it.exists() }
            if (coverFile != null) {
                AsyncImage(
                    model = coverFile,
                    contentDescription = folder.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(36.dp)
                        .align(Alignment.Center)
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${folder.totalItems}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = folder.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (folder.subfolderCount > 0) {
                "${folder.subfolderCount} carpetas · ${folder.totalItems} números"
            } else {
                "${folder.totalItems} números · ${folder.unreadCount} sin leer"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CollectionGridRow(
    collections: List<BookCollection>,
    columns: Int,
    onCollectionClick: (BookCollection) -> Unit,
    onCollectionLongClick: (BookCollection) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        collections.forEach { col ->
            CollectionCoverCard(
                collection = col,
                onClick = { onCollectionClick(col) },
                onLongClick = { onCollectionLongClick(col) },
                modifier = Modifier.weight(1f)
            )
        }
        repeat((columns - collections.size).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CollectionCoverCard(
    collection: BookCollection,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val coverFile = collection.coverPath?.let(::File)?.takeIf { it.exists() }
            if (coverFile != null) {
                AsyncImage(
                    model = coverFile,
                    contentDescription = collection.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(36.dp)
                        .align(Alignment.Center)
                )
            }
            // Barra de progreso de la colección en la base de la portada
            val readRatio = if (collection.items.isNotEmpty()) {
                (collection.items.size - collection.unreadCount).toFloat() / collection.items.size.toFloat()
            } else 0f
            if (readRatio > 0f) {
                LinearProgressIndicator(
                    progress = { readRatio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Black.copy(alpha = 0.45f)
                )
            }
            // Insignia con cantidad de números (estilo colección de cómics)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, end = 6.dp, bottom = if (readRatio > 0f) 10.dp else 6.dp)
            ) {
                Text(
                    text = "${collection.items.size}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = collection.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!collection.parentPath.isNullOrBlank()) {
            Text(
                text = "En ${collection.parentPath}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "${collection.items.size} números · ${collection.unreadCount} sin leer",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SubtleSectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
        thickness = 0.75.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    )
}

@Composable
private fun HomeTypeHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecommendedSection(
    items: List<RecommendedItem>,
    onRefresh: () -> Unit,
    onBookClick: (BookItem) -> Unit,
    onBookLongClick: (BookItem) -> Unit
) {
    val featured = items.firstOrNull() ?: return
    val others = items.drop(1)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Recomendados para ti",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Actualizar recomendados"
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = { onBookClick(featured.book) },
                    onLongClick = { onBookLongClick(featured.book) }
                ),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    BookCoverImage(
                        book = featured.book,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    FormatBadge(format = featured.book.format)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = featured.book.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!featured.book.author.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = featured.book.author,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = featured.reason,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (others.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items = others, key = { "rec_${it.book.id}" }) { rec ->
                    BookCoverCard(
                        book = rec.book,
                        showProgress = false,
                        onClick = { onBookClick(rec.book) },
                        onLongClick = { onBookLongClick(rec.book) },
                        modifier = Modifier.width(124.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    onOpenExplorer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.AutoStories,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Tu biblioteca está vacía",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Explora tus carpetas locales para abrir o añadir libros EPUB, PDF y cómics/manga CBR/CBZ.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onOpenExplorer) {
            Text("Ir al explorador")
        }
    }
}

@Composable
private fun BookSection(
    title: String,
    items: List<BookItem>,
    layoutMode: HomeLayoutMode,
    columns: Int,
    showProgress: Boolean,
    onBookClick: (BookItem) -> Unit,
    onBookLongClick: (BookItem) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (layoutMode == HomeLayoutMode.GALLERY) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items = items, key = { it.id }) { book ->
                    BookCoverCard(
                        book = book,
                        showProgress = showProgress,
                        onClick = { onBookClick(book) },
                        onLongClick = { onBookLongClick(book) },
                        modifier = Modifier.width(124.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items.chunked(columns).forEach { rowItems ->
                    BookGridRow(
                        items = rowItems,
                        columns = columns,
                        showProgress = showProgress,
                        onBookClick = onBookClick,
                        onBookLongClick = onBookLongClick
                    )
                }
            }
        }
    }
}

@Composable
private fun BookGridRow(
    items: List<BookItem>,
    columns: Int,
    showProgress: Boolean,
    onBookClick: (BookItem) -> Unit,
    onBookLongClick: (BookItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { book ->
            BookCoverCard(
                book = book,
                showProgress = showProgress,
                onClick = { onBookClick(book) },
                onLongClick = { onBookLongClick(book) },
                modifier = Modifier.weight(1f)
            )
        }
        repeat((columns - items.size).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookCoverCard(
    book: BookItem,
    showProgress: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Sin .clip() en la Column externa para evitar que el border radius recorte el % inferior
    Column(
        modifier = modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            BookCoverImage(
                book = book,
                modifier = Modifier.fillMaxSize()
            )
            FormatBadge(
                format = book.format,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            )
            if (book.rating > 0) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${book.rating}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
            if (showProgress) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(start = 6.dp, end = 6.dp, bottom = 10.dp)
                ) {
                    Text(
                        text = formatProgressLabel(book),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                LinearProgressIndicator(
                    progress = { book.progressPercent.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(5.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Black.copy(alpha = 0.45f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = book.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryListItem(
    book: BookItem,
    onClick: () -> Unit,
    onActionsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                BookCoverImage(book = book, modifier = Modifier.fillMaxSize())
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!book.author.isNullOrBlank()) {
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { book.progressPercent.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FormatBadge(format = book.format)
                    Text(
                        text = "${(book.progressPercent * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    if (book.rating > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Star,
                                contentDescription = null,
                                tint = Color(0xFFFFC107),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${book.rating}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            IconButton(onClick = onActionsClick) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "Acciones",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BookCoverImage(
    book: BookItem,
    modifier: Modifier = Modifier
) {
    val coverFile = book.coverPath?.let(::File)?.takeIf { it.exists() }
    if (coverFile != null) {
        AsyncImage(
            model = coverFile,
            contentDescription = book.title,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (book.format == BookFormat.EPUB) {
                    Icons.AutoMirrored.Outlined.MenuBook
                } else {
                    Icons.Outlined.Book
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun FormatBadge(
    format: BookFormat,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = if (format == BookFormat.EPUB) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        }
    ) {
        Text(
            text = format.name,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (format == BookFormat.EPUB) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            },
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

private fun formatProgressLabel(book: BookItem): String {
    return "${(book.progressPercent * 100f).roundToInt()}%"
}
