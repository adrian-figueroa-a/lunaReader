package com.lector.epubcomics

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lector.epubcomics.core.files.BookImporter
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.reader.epub.VolumeKeyAction
import com.lector.epubcomics.core.reader.epub.VolumeKeyDispatcher
import com.lector.epubcomics.core.ui.i18n.LocalAppStrings
import com.lector.epubcomics.core.ui.i18n.stringsFor
import com.lector.epubcomics.core.ui.theme.LectorTheme
import com.lector.epubcomics.feature.comicreader.ComicPdfReaderScreen
import com.lector.epubcomics.feature.epubreader.EpubReaderScreen
import com.lector.epubcomics.feature.explorer.ExplorerScreen
import com.lector.epubcomics.feature.library.AppLanguage
import com.lector.epubcomics.feature.library.AppThemeMode
import com.lector.epubcomics.feature.library.BibliotecaScreen
import com.lector.epubcomics.feature.library.HomePreferencesRepository
import com.lector.epubcomics.feature.library.HomeSettings
import com.lector.epubcomics.feature.library.LibraryScreen
import com.lector.epubcomics.feature.stats.StatsScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import java.util.Locale
import javax.inject.Inject

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data object Library : AppRoute

    @Serializable
    data object Explorer : AppRoute

    @Serializable
    data object Stats : AppRoute

    @Serializable
    data class EpubReader(val bookId: String) : AppRoute

    @Serializable
    data class ComicPdfReader(val bookId: String) : AppRoute
}

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var volumeKeyDispatcher: VolumeKeyDispatcher

    @Inject
    lateinit var homePreferencesRepository: HomePreferencesRepository

    @Inject
    lateinit var bookImporter: BookImporter

    private val externalOpenUri = MutableStateFlow<Uri?>(null)
    private val widgetOpenTarget = MutableStateFlow<Pair<String, BookFormat>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            val homeSettings by homePreferencesRepository.settings
                .collectAsStateWithLifecycle(initialValue = HomeSettings())
            val pendingExternalUri by externalOpenUri.collectAsStateWithLifecycle()
            val pendingWidgetTarget by widgetOpenTarget.collectAsStateWithLifecycle()
            val eInkMode = homeSettings.eInkMode
            val isDark = if (eInkMode) {
                false
            } else {
                when (homeSettings.appThemeMode) {
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.DARK, AppThemeMode.AMOLED -> true
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
            }
            val isAmoled = !eInkMode && homeSettings.appThemeMode == AppThemeMode.AMOLED

            LaunchedEffect(isDark, homeSettings.appLanguage) {
                Locale.setDefault(Locale.forLanguageTag(homeSettings.appLanguage.tag))
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            LectorTheme(
                darkTheme = isDark,
                amoledBlack = isAmoled,
                eInkMode = eInkMode,
                colorPalette = homeSettings.appColorPalette
            ) {
                CompositionLocalProvider(
                    LocalAppStrings provides stringsFor(homeSettings.appLanguage)
                ) {
                    LectorAppShell(
                        eInkMode = eInkMode,
                        pendingExternalUri = pendingExternalUri,
                        pendingWidgetTarget = pendingWidgetTarget,
                        bookImporter = bookImporter,
                        onExternalUriConsumed = { externalOpenUri.value = null },
                        onWidgetTargetConsumed = { widgetOpenTarget.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
            externalOpenUri.value = intent.data
            return
        }
        val bookId = intent.getStringExtra(EXTRA_WIDGET_BOOK_ID)
        val formatName = intent.getStringExtra(EXTRA_WIDGET_BOOK_FORMAT)
        if (!bookId.isNullOrBlank() && !formatName.isNullOrBlank()) {
            val fmt = runCatching { BookFormat.valueOf(formatName) }.getOrNull()
            if (fmt != null) {
                widgetOpenTarget.value = bookId to fmt
            }
        }
    }

    companion object {
        const val EXTRA_WIDGET_BOOK_ID = "extra_widget_book_id"
        const val EXTRA_WIDGET_BOOK_FORMAT = "extra_widget_book_format"
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (volumeKeyDispatcher.interceptVolumeKeys) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_PAGE_DOWN,
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        volumeKeyDispatcher.emit(VolumeKeyAction.NEXT_PAGE)
                    }
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_UP,
                KeyEvent.KEYCODE_PAGE_UP,
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        volumeKeyDispatcher.emit(VolumeKeyAction.PREVIOUS_PAGE)
                    }
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun LectorAppShell(
    eInkMode: Boolean,
    pendingExternalUri: Uri?,
    pendingWidgetTarget: Pair<String, BookFormat>?,
    bookImporter: BookImporter,
    onExternalUriConsumed: () -> Unit,
    onWidgetTargetConsumed: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = LocalAppStrings.current

    val openBook: (String, BookFormat) -> Unit = { bookId, format ->
        when (format) {
            BookFormat.EPUB, BookFormat.TXT, BookFormat.FB2, BookFormat.HTML ->
                navController.navigate(AppRoute.EpubReader(bookId))
            BookFormat.PDF, BookFormat.CBR, BookFormat.CBZ ->
                navController.navigate(AppRoute.ComicPdfReader(bookId))
        }
    }

    LaunchedEffect(pendingExternalUri) {
        val uri = pendingExternalUri ?: return@LaunchedEffect
        onExternalUriConsumed()
        val imported = runCatching { bookImporter.importFromUri(uri) }.getOrNull()
        if (imported != null) {
            openBook(imported.id, imported.format)
        } else {
            snackbarHostState.showSnackbar("Formato no compatible (usa .epub, .pdf, .cbr o .cbz)")
        }
    }

    LaunchedEffect(pendingWidgetTarget) {
        val target = pendingWidgetTarget ?: return@LaunchedEffect
        onWidgetTargetConsumed()
        openBook(target.first, target.second)
    }

    val showBottomBar = currentDestination?.hasRoute<AppRoute.EpubReader>() != true &&
        currentDestination?.hasRoute<AppRoute.ComicPdfReader>() != true
    val isOnHome = currentDestination?.hasRoute<AppRoute.Home>() == true
    val isSmallScreen = LocalConfiguration.current.screenWidthDp < 600

    fun navigateTopLevel(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp)
            )
        },
        contentWindowInsets = WindowInsets(0)
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = AppRoute.Home,
                enterTransition = {
                    if (eInkMode) EnterTransition.None else fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing))
                },
                exitTransition = {
                    if (eInkMode) ExitTransition.None else fadeOut(animationSpec = tween(130, easing = FastOutSlowInEasing))
                },
                popEnterTransition = {
                    if (eInkMode) EnterTransition.None else fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing))
                },
                popExitTransition = {
                    if (eInkMode) ExitTransition.None else fadeOut(animationSpec = tween(130, easing = FastOutSlowInEasing))
                },
                modifier = Modifier.fillMaxSize()
            ) {
                composable<AppRoute.Home> {
                    LibraryScreen(
                        onOpenExplorer = { navigateTopLevel(AppRoute.Explorer) },
                        onOpenStats = { navigateTopLevel(AppRoute.Stats) },
                        onOpenBook = { book -> openBook(book.id, book.format) }
                    )
                }
                composable<AppRoute.Library> {
                    BibliotecaScreen(
                        onOpenExplorer = { navigateTopLevel(AppRoute.Explorer) },
                        onOpenBook = { book -> openBook(book.id, book.format) }
                    )
                }
                composable<AppRoute.Explorer> {
                    ExplorerScreen(onOpenBook = openBook)
                }
                composable<AppRoute.Stats> {
                    StatsScreen()
                }
                composable<AppRoute.EpubReader> {
                    EpubReaderScreen(
                        onBack = { navController.popBackStack() }
                    )
                }
                composable<AppRoute.ComicPdfReader> {
                    ComicPdfReaderScreen(
                        onBack = { navController.popBackStack() },
                        onOpenNextIssue = { nextBookId ->
                            navController.navigate(AppRoute.ComicPdfReader(nextBookId)) {
                                popUpTo<AppRoute.ComicPdfReader> { inclusive = true }
                            }
                        }
                    )
                }
            }

            if (showBottomBar) {
                FloatingPillNavigationBar(
                    eInkMode = eInkMode,
                    showStatsInFooter = !isSmallScreen,
                    isOnHome = isOnHome,
                    isLibrarySelected = currentDestination?.hasRoute<AppRoute.Library>() == true,
                    isExplorerSelected = currentDestination?.hasRoute<AppRoute.Explorer>() == true,
                    isStatsSelected = currentDestination?.hasRoute<AppRoute.Stats>() == true,
                    homeLabel = strings.navHome,
                    libraryLabel = strings.navLibrary,
                    explorerLabel = strings.navExplorer,
                    statsLabel = strings.navStats,
                    onHomeClick = { navigateTopLevel(AppRoute.Home) },
                    onLibraryClick = { navigateTopLevel(AppRoute.Library) },
                    onExplorerClick = { navigateTopLevel(AppRoute.Explorer) },
                    onStatsClick = { navigateTopLevel(AppRoute.Stats) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun FloatingPillNavigationBar(
    eInkMode: Boolean,
    showStatsInFooter: Boolean,
    isOnHome: Boolean,
    isLibrarySelected: Boolean,
    isExplorerSelected: Boolean,
    isStatsSelected: Boolean,
    homeLabel: String,
    libraryLabel: String,
    explorerLabel: String,
    statsLabel: String,
    onHomeClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onExplorerClick: () -> Unit,
    onStatsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val itemWidth = 76.dp
    val itemGap = 4.dp
    val stepPx = with(density) { (itemWidth + itemGap).toPx() }

    // Todas las opciones visibles siempre; la cápsula cambia el foco suavemente entre ellas
    val activeSlotIndex = when {
        isOnHome -> 0
        isLibrarySelected -> 1
        isExplorerSelected -> 2
        isStatsSelected && showStatsInFooter -> 3
        else -> -1
    }

    val indicatorTranslationX by animateFloatAsState(
        targetValue = if (activeSlotIndex >= 0) activeSlotIndex * stepPx else 0f,
        animationSpec = if (eInkMode) {
            tween(0)
        } else {
            spring(dampingRatio = 0.85f, stiffness = 550f)
        },
        label = "pillIndicatorX"
    )
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (activeSlotIndex >= 0) 1f else 0f,
        animationSpec = if (eInkMode) tween(0) else tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "pillIndicatorAlpha"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(34.dp),
        color = if (eInkMode) Color.White else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        border = if (eInkMode) BorderStroke(1.5.dp, Color.Black) else null,
        tonalElevation = if (eInkMode) 0.dp else 6.dp,
        shadowElevation = if (eInkMode) 0.dp else 10.dp
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .height(IntrinsicSize.Min)
        ) {
            if (indicatorAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .width(itemWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = indicatorTranslationX
                            alpha = indicatorAlpha
                        }
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            if (eInkMode) Color.Black
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                        )
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(itemGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingNavItem(
                    icon = Icons.Outlined.Home,
                    label = homeLabel,
                    selected = isOnHome,
                    eInkMode = eInkMode,
                    onClick = onHomeClick,
                    modifier = Modifier.width(itemWidth)
                )
                FloatingNavItem(
                    icon = Icons.Outlined.AutoStories,
                    label = libraryLabel,
                    selected = isLibrarySelected,
                    eInkMode = eInkMode,
                    onClick = onLibraryClick,
                    modifier = Modifier.width(itemWidth)
                )
                FloatingNavItem(
                    icon = Icons.Outlined.Folder,
                    label = explorerLabel,
                    selected = isExplorerSelected,
                    eInkMode = eInkMode,
                    onClick = onExplorerClick,
                    modifier = Modifier.width(itemWidth)
                )
                if (showStatsInFooter) {
                    FloatingNavItem(
                        icon = Icons.Outlined.BarChart,
                        label = statsLabel,
                        selected = isStatsSelected,
                        eInkMode = eInkMode,
                        onClick = onStatsClick,
                        modifier = Modifier.width(itemWidth)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    eInkMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (eInkMode) {
        if (selected) Color.White else Color.Black
    } else {
        animateColorAsState(
            targetValue = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            label = "navItemContent"
        ).value
    }
    val iconScale = if (eInkMode) {
        1f
    } else {
        animateFloatAsState(
            targetValue = if (selected) 1.06f else 1f,
            animationSpec = spring(
                dampingRatio = 0.8f,
                stiffness = 500f
            ),
            label = "navItemScale"
        ).value
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor,
            maxLines = 1
        )
    }
}
