package com.lector.epubcomics.feature.comicreader

import android.app.Activity
import android.content.res.Configuration
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.lector.epubcomics.core.ui.components.SmoothSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.model.ContentCategory
import com.lector.epubcomics.core.reader.epub.ProgressDisplayMode
import com.lector.epubcomics.core.reader.epub.VolumeKeyAction
import com.lector.epubcomics.feature.library.ComicScrollSpeed
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComicPdfReaderScreen(
    onBack: () -> Unit,
    onOpenNextIssue: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ComicPdfReaderViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val renderedPdfPages by viewModel.renderedPdfPages.collectAsStateWithLifecycle()
    val croppedPages by viewModel.croppedPages.collectAsStateWithLifecycle()
    val keepScreenOn by viewModel.keepScreenOn.collectAsStateWithLifecycle()
    val scrollSpeed by viewModel.scrollSpeed.collectAsStateWithLifecycle()
    val progressDisplayMode by viewModel.progressDisplayMode.collectAsStateWithLifecycle()
    val doublePageLandscape by viewModel.doublePageLandscape.collectAsStateWithLifecycle()
    val autoCrop by viewModel.autoCrop.collectAsStateWithLifecycle()
    val invertColors by viewModel.invertColors.collectAsStateWithLifecycle()
    val contrast by viewModel.contrast.collectAsStateWithLifecycle()
    val brightness by viewModel.brightness.collectAsStateWithLifecycle()
    val mangaReminderSeen by viewModel.mangaReminderSeen.collectAsStateWithLifecycle()
    val eInkMode by viewModel.eInkMode.collectAsStateWithLifecycle()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current

    var showBars by remember { mutableStateOf(false) }
    var showModeSheet by remember { mutableStateOf(false) }
    var showMangaReminder by remember { mutableStateOf(false) }
    var mangaReminderShown by remember { mutableStateOf(false) }
    var autoScrollActive by remember { mutableStateOf(false) }
    var loupeActive by remember { mutableStateOf(false) }
    var loupeCenter by remember { mutableStateOf(Offset.Zero) }
    var loupePageFile by remember { mutableStateOf<File?>(null) }

    val imageColorFilter = remember(invertColors, contrast, brightness) {
        buildComicColorFilter(invertColors, contrast, brightness)
    }

    LaunchedEffect(uiState, mangaReminderSeen) {
        when (val state = uiState) {
            is ComicPdfUiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                onBack()
            }
            is ComicPdfUiState.Ready -> {
                if (!mangaReminderShown &&
                    !mangaReminderSeen &&
                    state.category == ContentCategory.MANGA &&
                    state.readingMode == ComicReadingMode.RTL
                ) {
                    showMangaReminder = true
                    mangaReminderShown = true
                }
            }
            else -> Unit
        }
    }

    DisposableEffect(Unit) {
        viewModel.setVolumeInterception(true)
        onDispose {
            viewModel.setVolumeInterception(false)
            viewModel.recordSessionMinutes()
        }
    }

    DisposableEffect(keepScreenOn, context) {
        val window = (context as? Activity)?.window
        if (window != null) {
            if (keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(showBars, view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (showBars) {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (eInkMode) Color.White else Color.Black)
        ) {
            when (val state = uiState) {
                is ComicPdfUiState.Loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Preparando páginas...",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                is ComicPdfUiState.Error -> {
                    // Vuelve automáticamente al Home mediante LaunchedEffect
                }
                is ComicPdfUiState.Ready -> {
                    var currentPage by remember(state.bookId) { mutableIntStateOf(state.initialPage) }
                    val useDoublePage = doublePageLandscape && isLandscape && state.readingMode != ComicReadingMode.VERTICAL
                    val spreads = remember(state.totalPages, useDoublePage) {
                        if (!useDoublePage) {
                            List(state.totalPages) { listOf(it) }
                        } else {
                            buildList {
                                if (state.totalPages > 0) add(listOf(0))
                                var p = 1
                                while (p < state.totalPages) {
                                    if (p + 1 < state.totalPages) {
                                        add(listOf(p, p + 1))
                                        p += 2
                                    } else {
                                        add(listOf(p))
                                        p += 1
                                    }
                                }
                            }
                        }
                    }
                    val initialSpread = remember(state.initialPage, spreads) {
                        spreads.indexOfFirst { state.initialPage in it }.coerceAtLeast(0)
                    }

                    val pagerState = rememberPagerState(
                        initialPage = initialSpread,
                        pageCount = { spreads.size }
                    )
                    val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.initialPage)

                    // Sincronizar página actual según modo
                    LaunchedEffect(state.readingMode, pagerState, spreads) {
                        if (state.readingMode != ComicReadingMode.VERTICAL) {
                            snapshotFlow { pagerState.currentPage }
                                .distinctUntilChanged()
                                .collect { spreadIdx ->
                                    val page = spreads.getOrNull(spreadIdx)?.lastOrNull() ?: 0
                                    currentPage = page
                                    viewModel.onPageChanged(page)
                                }
                        }
                    }

                    LaunchedEffect(state.readingMode, listState) {
                        if (state.readingMode == ComicReadingMode.VERTICAL) {
                            snapshotFlow { listState.firstVisibleItemIndex }
                                .distinctUntilChanged()
                                .collect { page ->
                                    currentPage = page
                                    viewModel.onPageChanged(page)
                                }
                        }
                    }

                    // Botones de volumen para pasar página
                    val slowPageEasing = remember { CubicBezierEasing(0.22f, 0.1f, 0.25f, 1.0f) }

                    fun navigatePage(forward: Boolean) {
                        val maxIndex = if (state.readingMode == ComicReadingMode.VERTICAL) {
                            state.totalPages - 1
                        } else {
                            spreads.lastIndex
                        }
                        val activePage = if (state.readingMode == ComicReadingMode.VERTICAL) {
                            listState.firstVisibleItemIndex
                        } else {
                            pagerState.currentPage
                        }
                        if (!forward && activePage <= 0) return
                        if (forward && activePage >= maxIndex) return
                        val target = if (forward) {
                            (activePage + 1).coerceAtMost(maxIndex)
                        } else {
                            (activePage - 1).coerceAtLeast(0)
                        }
                        if (target == activePage) return
                        scope.launch {
                            if (state.readingMode == ComicReadingMode.VERTICAL) {
                                if (eInkMode) listState.scrollToItem(target) else listState.animateScrollToItem(target)
                            } else {
                                if (eInkMode) {
                                    pagerState.scrollToPage(target)
                                } else {
                                    pagerState.animateScrollToPage(
                                        page = target,
                                        animationSpec = tween(durationMillis = scrollSpeed.durationMs, easing = slowPageEasing)
                                    )
                                }
                            }
                        }
                    }

                    fun handlePageTap(offset: Offset, widthPx: Int) {
                        if (widthPx <= 0) {
                            showBars = !showBars
                            return
                        }
                        val isRtl = state.readingMode == ComicReadingMode.RTL
                        when {
                            offset.x < widthPx * 0.25f -> navigatePage(forward = isRtl)
                            offset.x > widthPx * 0.75f -> navigatePage(forward = !isRtl)
                            else -> showBars = !showBars
                        }
                    }

                    LaunchedEffect(state.readingMode, state.totalPages) {
                        viewModel.volumeKeyEvents.collect { action ->
                            navigatePage(forward = action == VolumeKeyAction.NEXT_PAGE)
                        }
                    }

                    val comicScale by animateFloatAsState(
                        targetValue = if (showBars) 0.74f else 1f,
                        animationSpec = if (eInkMode) tween(0) else tween(240, easing = FastOutSlowInEasing),
                        label = "comicMinimizeScale"
                    )
                    val comicCorner by animateDpAsState(
                        targetValue = if (showBars) 18.dp else 0.dp,
                        animationSpec = if (eInkMode) tween(0) else tween(240, easing = FastOutSlowInEasing),
                        label = "comicMinimizeCorner"
                    )

                    // Auto-scroll continuo en modo vertical (Webtoon/Manga)
                    LaunchedEffect(autoScrollActive, state.readingMode, scrollSpeed) {
                        if (!autoScrollActive || state.readingMode != ComicReadingMode.VERTICAL) {
                            autoScrollActive = false
                            return@LaunchedEffect
                        }
                        val pxPerTick = when (scrollSpeed) {
                            ComicScrollSpeed.SLOW -> 2.2f
                            ComicScrollSpeed.NORMAL -> 4.2f
                            ComicScrollSpeed.FAST -> 7.2f
                        }
                        while (autoScrollActive) {
                            val consumed = listState.scrollBy(pxPerTick)
                            if (consumed < 0.5f && !listState.canScrollForward) {
                                autoScrollActive = false
                                break
                            }
                            delay(16L)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (showBars) {
                                    if (eInkMode) Color(0xFFEAEAEA) else Color(0xFF101010)
                                } else {
                                    if (eInkMode) Color.White else Color.Black
                                }
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = comicScale
                                    scaleY = comicScale
                                    shape = RoundedCornerShape(comicCorner)
                                    clip = showBars
                                    shadowElevation = if (showBars && !eInkMode) 20f else 0f
                                }
                                .then(
                                    if (showBars) {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = if (eInkMode) Color.Black.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(comicCorner)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .background(if (eInkMode) Color.White else Color.Black)
                        ) {
                    if (state.readingMode == ComicReadingMode.VERTICAL) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(state.totalPages) { index ->
                                val rawFile = resolvePageFile(state, index, renderedPdfPages)
                                if (state.format == BookFormat.PDF && rawFile == null) {
                                    LaunchedEffect(index) { viewModel.requestPdfPage(index) }
                                }
                                if (autoCrop && rawFile != null) {
                                    LaunchedEffect(rawFile.absolutePath) { viewModel.requestAutoCrop(rawFile) }
                                }
                                val displayFile = if (autoCrop && rawFile != null) {
                                    croppedPages[rawFile.absolutePath] ?: rawFile
                                } else rawFile
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(620.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PageImageContent(
                                        pageFile = displayFile,
                                        pageNumber = index + 1,
                                        colorFilter = imageColorFilter,
                                        onTapAt = { offset, width ->
                                            if (autoScrollActive) {
                                                autoScrollActive = false
                                            } else {
                                                handlePageTap(offset, width)
                                            }
                                        },
                                        onLongPressAt = { offset ->
                                            if (displayFile != null) {
                                                loupePageFile = displayFile
                                                loupeCenter = offset
                                                loupeActive = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            reverseLayout = state.readingMode == ComicReadingMode.RTL,
                            modifier = Modifier.fillMaxSize()
                        ) { spreadIndex ->
                            val pageIndices = spreads.getOrNull(spreadIndex).orEmpty()
                            val orderedIndices = if (state.readingMode == ComicReadingMode.RTL && pageIndices.size == 2) {
                                pageIndices.reversed()
                            } else {
                                pageIndices
                            }
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                orderedIndices.forEach { pageIdx ->
                                    val rawFile = resolvePageFile(state, pageIdx, renderedPdfPages)
                                    if (state.format == BookFormat.PDF && rawFile == null) {
                                        LaunchedEffect(pageIdx) { viewModel.requestPdfPage(pageIdx) }
                                    }
                                    if (autoCrop && rawFile != null) {
                                        LaunchedEffect(rawFile.absolutePath) { viewModel.requestAutoCrop(rawFile) }
                                    }
                                    val displayFile = if (autoCrop && rawFile != null) {
                                        croppedPages[rawFile.absolutePath] ?: rawFile
                                    } else rawFile
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PageImageContent(
                                            pageFile = displayFile,
                                            pageNumber = pageIdx + 1,
                                            colorFilter = imageColorFilter,
                                            onTapAt = ::handlePageTap,
                                            onLongPressAt = { offset ->
                                                if (displayFile != null) {
                                                    loupePageFile = displayFile
                                                    loupeCenter = offset
                                                    loupeActive = true
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (showBars) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { showBars = false }
                                )
                        )
                    }
                    }
                    }

                    // Lupa flotante arrastrable para leer globos de texto pequeños
                    if (loupeActive && loupePageFile != null) {
                        ComicLoupeOverlay(
                            pageFile = loupePageFile!!,
                            initialOffset = loupeCenter,
                            colorFilter = imageColorFilter,
                            onDismiss = { loupeActive = false }
                        )
                    }

                    // Píldora flotante para pausar auto-scroll cuando está activo
                    if (autoScrollActive && !showBars) {
                        Surface(
                            onClick = { autoScrollActive = false },
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Pause,
                                    contentDescription = "Pausar auto-scroll",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Auto-scroll",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    // Botón rápido "Siguiente número" al llegar a la última página
                    if (currentPage >= state.totalPages - 1 && !state.nextIssueId.isNullOrBlank()) {
                        Button(
                            onClick = { onOpenNextIssue(state.nextIssueId) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                                .padding(bottom = if (showBars) 96.dp else 20.dp, start = 20.dp, end = 20.dp)
                        ) {
                            Text(
                                text = "Siguiente: ${state.nextIssueTitle ?: "próximo número"}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
                        }
                    }

                    // Barra superior
                    AnimatedVisibility(
                        visible = showBars,
                        enter = if (eInkMode) EnterTransition.None else fadeIn(),
                        exit = if (eInkMode) ExitTransition.None else fadeOut(),
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        Surface(
                            color = if (eInkMode) Color.White else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            shadowElevation = if (eInkMode) 0.dp else 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TopAppBar(
                                modifier = Modifier.windowInsetsPadding(
                                    WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                                ),
                                windowInsets = WindowInsets(0, 0, 0, 0),
                                title = {
                                    Text(
                                        text = state.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                navigationIcon = {
                                    IconButton(onClick = onBack) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                            contentDescription = "Volver"
                                        )
                                    }
                                },
                                actions = {
                                    if (state.readingMode == ComicReadingMode.VERTICAL) {
                                        IconButton(onClick = {
                                            autoScrollActive = !autoScrollActive
                                            if (autoScrollActive) showBars = false
                                        }) {
                                            Icon(
                                                imageVector = if (autoScrollActive) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                                contentDescription = if (autoScrollActive) "Pausar auto-scroll" else "Iniciar auto-scroll"
                                            )
                                        }
                                    }
                                    IconButton(onClick = {
                                        val currentFile = resolvePageFile(state, currentPage, renderedPdfPages)
                                        val displayFile = if (autoCrop && currentFile != null) {
                                            croppedPages[currentFile.absolutePath] ?: currentFile
                                        } else currentFile
                                        if (displayFile != null) {
                                            loupePageFile = displayFile
                                            loupeCenter = Offset(300f, 500f)
                                            loupeActive = true
                                            showBars = false
                                        }
                                    }) {
                                        Icon(
                                            imageVector = Icons.Outlined.ZoomIn,
                                            contentDescription = "Lupa rápida"
                                        )
                                    }
                                    IconButton(onClick = { showModeSheet = true }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Settings,
                                            contentDescription = "Modo de lectura"
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent
                                )
                            )
                        }
                    }

                    // Barra inferior plana de borde a borde integrada al lector (Opción A)
                    AnimatedVisibility(
                        visible = showBars,
                        enter = if (eInkMode) EnterTransition.None else fadeIn(),
                        exit = if (eInkMode) ExitTransition.None else fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        val barBg = if (eInkMode) Color.White else Color.Black.copy(alpha = 0.92f)
                        val barContent = if (eInkMode) Color.Black else Color.White
                        Surface(
                            color = barBg,
                            contentColor = barContent,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = barContent.copy(alpha = if (eInkMode) 0.5f else 0.14f)
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    var sliderValue by remember(currentPage) {
                                        mutableFloatStateOf((currentPage + 1).toFloat())
                                    }
                                    var isDraggingSlider by remember { mutableStateOf(false) }

                                    if (state.totalPages > 1) {
                                        SmoothSlider(
                                            value = sliderValue,
                                            onValueChange = {
                                                isDraggingSlider = true
                                                sliderValue = it
                                            },
                                            onValueChangeFinished = {
                                                isDraggingSlider = false
                                                val target = (sliderValue.roundToInt() - 1)
                                                    .coerceIn(0, state.totalPages - 1)
                                                scope.launch {
                                                    if (state.readingMode == ComicReadingMode.VERTICAL) {
                                                        listState.scrollToItem(target)
                                                    } else {
                                                        val spreadTarget = spreads.indexOfFirst { target in it }.coerceAtLeast(0)
                                                        pagerState.scrollToPage(spreadTarget)
                                                    }
                                                }
                                            },
                                            valueRange = 1f..state.totalPages.toFloat(),
                                            activeColor = MaterialTheme.colorScheme.primary,
                                            inactiveColor = barContent.copy(alpha = 0.22f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(28.dp)
                                        )
                                    }

                                    val shownPage = if (isDraggingSlider) sliderValue.roundToInt() else (currentPage + 1)
                                    val pct = ((shownPage.toFloat() / state.totalPages.coerceAtLeast(1)) * 100f).roundToInt().coerceIn(0, 100)
                                    val remaining = (state.totalPages - shownPage).coerceAtLeast(0)
                                    val footerText = if (isDraggingSlider) {
                                        "Pág. $shownPage / ${state.totalPages} · $pct%"
                                    } else {
                                        when (progressDisplayMode) {
                                            ProgressDisplayMode.PERCENTAGE -> "$pct% leído"
                                            ProgressDisplayMode.PAGE_NUMBER -> "Pág. $shownPage / ${state.totalPages}"
                                            ProgressDisplayMode.REMAINING_PAGES -> "Faltan $remaining págs."
                                            ProgressDisplayMode.REMAINING_TIME -> {
                                                if (remaining <= 0) {
                                                    "Terminado"
                                                } else {
                                                    val mins = (remaining * 0.45f).roundToInt().coerceAtLeast(1)
                                                    if (mins >= 60) "~${mins / 60} h ${mins % 60} min restantes"
                                                    else "~$mins min restantes"
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = footerText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = barContent.copy(alpha = 0.85f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (showModeSheet) {
                        var modeExpanded by remember { mutableStateOf(false) }
                        var speedExpanded by remember { mutableStateOf(false) }
                        var progressExpanded by remember { mutableStateOf(false) }
                        var filtersExpanded by remember { mutableStateOf(false) }
                        Dialog(onDismissRequest = { showModeSheet = false }) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tonalElevation = 6.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 20.dp, vertical = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Ajustes de lectura",
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        IconButton(onClick = { showModeSheet = false }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Cerrar"
                                            )
                                        }
                                    }
                                    ComicDropdownSelector(
                                        label = "Modo de lectura",
                                        selectedText = state.readingMode.label,
                                        expanded = modeExpanded,
                                        onExpandedChange = { modeExpanded = it }
                                    ) {
                                        ComicReadingMode.entries.forEach { mode ->
                                            DropdownMenuItem(
                                                text = { Text(mode.label) },
                                                trailingIcon = {
                                                    if (state.readingMode == mode) {
                                                        Icon(Icons.Outlined.Check, contentDescription = null)
                                                    }
                                                },
                                                onClick = {
                                                    viewModel.setReadingMode(mode)
                                                    modeExpanded = false
                                                }
                                            )
                                        }
                                    }
                                    ComicDropdownSelector(
                                        label = "Velocidad de desplazamiento",
                                        selectedText = scrollSpeed.label,
                                        expanded = speedExpanded,
                                        onExpandedChange = { speedExpanded = it }
                                    ) {
                                        ComicScrollSpeed.entries.forEach { speed ->
                                            DropdownMenuItem(
                                                text = { Text(speed.label) },
                                                trailingIcon = {
                                                    if (scrollSpeed == speed) {
                                                        Icon(Icons.Outlined.Check, contentDescription = null)
                                                    }
                                                },
                                                onClick = {
                                                    viewModel.setScrollSpeed(speed)
                                                    speedExpanded = false
                                                }
                                            )
                                        }
                                    }
                                    ComicDropdownSelector(
                                        label = "Mostrar en barra inferior",
                                        selectedText = progressDisplayMode.label,
                                        expanded = progressExpanded,
                                        onExpandedChange = { progressExpanded = it }
                                    ) {
                                        ProgressDisplayMode.entries.forEach { mode ->
                                            DropdownMenuItem(
                                                text = { Text(mode.label) },
                                                trailingIcon = {
                                                    if (progressDisplayMode == mode) {
                                                        Icon(Icons.Outlined.Check, contentDescription = null)
                                                    }
                                                },
                                                onClick = {
                                                    viewModel.setProgressDisplayMode(mode)
                                                    progressExpanded = false
                                                }
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Doble página en horizontal",
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Switch(
                                            checked = doublePageLandscape,
                                            onCheckedChange = viewModel::setDoublePageLandscape
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Recortar márgenes blancos",
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Switch(
                                            checked = autoCrop,
                                            onCheckedChange = viewModel::setAutoCrop
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Mantener pantalla encendida",
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Switch(
                                            checked = keepScreenOn,
                                            onCheckedChange = viewModel::setKeepScreenOn
                                        )
                                    }
                                    HorizontalDivider()
                                    val hasActiveFilters = invertColors || contrast != 1.0f || brightness != 0f
                                    val filterSummary = buildList {
                                        if (invertColors) add("Noche")
                                        if (contrast != 1.0f) add("Contraste ${(contrast * 100f).roundToInt()}%")
                                        if (brightness != 0f) add("Brillo ${(brightness * 100f).roundToInt()}%")
                                    }.joinToString(" · ").ifEmpty { "Normal" }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { filtersExpanded = !filtersExpanded }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Filtros de imagen",
                                                    style = MaterialTheme.typography.bodyLarge
                                                )
                                                Text(
                                                    text = filterSummary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                imageVector = if (filtersExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (filtersExpanded) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Modo noche / Invertir (Manga)",
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                Switch(
                                                    checked = invertColors,
                                                    onCheckedChange = viewModel::setInvertColors
                                                )
                                            }
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Text(
                                                    text = "Contraste (${(contrast * 100f).roundToInt()}%)",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                                SmoothSlider(
                                                    value = contrast,
                                                    onValueChange = viewModel::setContrast,
                                                    valueRange = 0.6f..1.8f,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Text(
                                                    text = "Brillo de imagen (${(brightness * 100f).roundToInt()}%)",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                                SmoothSlider(
                                                    value = brightness,
                                                    onValueChange = viewModel::setBrightness,
                                                    valueRange = -0.4f..0.4f,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            if (hasActiveFilters) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    TextButton(onClick = viewModel::resetImageFilters) {
                                                        Text("Restablecer filtros")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (showMangaReminder) {
                        AlertDialog(
                            onDismissRequest = {
                                showMangaReminder = false
                                viewModel.markMangaReminderSeen()
                            },
                            title = { Text("Lectura en modo Manga") },
                            text = {
                                Text(
                                    text = "El modo Manga se lee de derecha a izquierda (←).\n\n" +
                                        "• Desliza hacia la derecha para avanzar a la siguiente página.\n" +
                                        "• Desliza hacia la izquierda para volver a la página anterior.\n\n" +
                                        "Puedes cambiar el modo de lectura en cualquier momento desde el icono de ajustes (⚙️)."
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        showMangaReminder = false
                                        viewModel.markMangaReminderSeen()
                                    }
                                ) {
                                    Text("Entendido")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComicDropdownSelector(
    label: String,
    selectedText: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    menuContent: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(6.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onExpandedChange(true) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedText,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) }
            ) {
                menuContent()
            }
        }
    }
}

private fun resolvePageFile(
    state: ComicPdfUiState.Ready,
    index: Int,
    renderedPdfPages: Map<Int, File>
): File? {
    return when (state.format) {
        BookFormat.PDF -> renderedPdfPages[index]
        BookFormat.CBR, BookFormat.CBZ -> state.archivePages.getOrNull(index)
        BookFormat.EPUB, BookFormat.TXT, BookFormat.FB2, BookFormat.HTML -> null
    }
}

private fun buildComicColorFilter(
    invert: Boolean,
    contrast: Float,
    brightness: Float
): ColorFilter? {
    if (!invert && contrast == 1.0f && brightness == 0f) return null
    val c = contrast.coerceIn(0.6f, 1.8f)
    val b = brightness.coerceIn(-0.4f, 0.4f) * 255f
    val translate = (1f - c) * 128f + b
    val matrix = if (invert) {
        // Invierte colores con negro suave (242) para no encandilar leyendo manga de noche
        floatArrayOf(
            -c, 0f, 0f, 0f, 242f - translate,
            0f, -c, 0f, 0f, 242f - translate,
            0f, 0f, -c, 0f, 242f - translate,
            0f, 0f, 0f, 1f, 0f
        )
    } else {
        floatArrayOf(
            c, 0f, 0f, 0f, translate,
            0f, c, 0f, 0f, translate,
            0f, 0f, c, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )
    }
    return ColorFilter.colorMatrix(ColorMatrix(matrix))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComicLoupeOverlay(
    pageFile: File,
    initialOffset: Offset,
    colorFilter: ColorFilter?,
    onDismiss: () -> Unit
) {
    var containerWidth by remember { mutableIntStateOf(1) }
    var containerHeight by remember { mutableIntStateOf(1) }
    var focusOffset by remember(initialOffset) { mutableStateOf(initialOffset) }
    val zoom = 2.4f
    val loupeSizeDp = 180.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged {
                containerWidth = it.width.coerceAtLeast(1)
                containerHeight = it.height.coerceAtLeast(1)
            }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    focusOffset = Offset(
                        x = (focusOffset.x + dragAmount.x).coerceIn(0f, containerWidth.toFloat()),
                        y = (focusOffset.y + dragAmount.y).coerceIn(0f, containerHeight.toFloat())
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        val loupePx = with(androidx.compose.ui.platform.LocalDensity.current) { loupeSizeDp.toPx() }
        val leftPx = (focusOffset.x - loupePx / 2f).coerceIn(16f, (containerWidth - loupePx - 16f).coerceAtLeast(16f))
        val topPx = (focusOffset.y - loupePx - 48f).let { above ->
            if (above < 48f) (focusOffset.y + 48f).coerceAtMost((containerHeight - loupePx - 16f).coerceAtLeast(16f))
            else above
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                .size(loupeSizeDp)
                .clip(CircleShape)
                .background(Color.Black)
                .border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
        ) {
            AsyncImage(
                model = pageFile,
                contentDescription = "Lupa",
                contentScale = ContentScale.Fit,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        val normX = (focusOffset.x / containerWidth.toFloat()) - 0.5f
                        val normY = (focusOffset.y / containerHeight.toFloat()) - 0.5f
                        translationX = -normX * size.width * zoom
                        translationY = -normY * size.height * zoom
                    }
            )
        }
        Surface(
            onClick = onDismiss,
            shape = RoundedCornerShape(20.dp),
            color = Color.Black.copy(alpha = 0.78f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "Arrastra para mover la lupa · Toca para cerrar",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun PageImageContent(
    pageFile: File?,
    pageNumber: Int,
    colorFilter: ColorFilter? = null,
    onTapAt: (Offset, Int) -> Unit,
    onLongPressAt: (Offset) -> Unit = {}
) {
    var widthPx by remember { mutableIntStateOf(0) }
    if (pageFile != null && pageFile.exists()) {
        ZoomableAsyncImage(
            model = pageFile,
            contentDescription = "Página $pageNumber",
            contentScale = ContentScale.Fit,
            colorFilter = colorFilter,
            onClick = { offset -> onTapAt(offset, widthPx) },
            onLongClick = { offset -> onLongPressAt(offset) },
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { widthPx = it.width }
        )
    } else {
        CircularProgressIndicator()
    }
}
