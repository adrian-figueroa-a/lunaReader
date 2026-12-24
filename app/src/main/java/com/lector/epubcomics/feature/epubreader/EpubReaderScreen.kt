package com.lector.epubcomics.feature.epubreader

import android.app.Activity
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Base64
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.lector.epubcomics.core.ui.components.SmoothSlider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lector.epubcomics.core.reader.epub.OrientationLock
import com.lector.epubcomics.core.reader.epub.PageAnimationMode
import com.lector.epubcomics.core.reader.epub.ProgressDisplayMode
import com.lector.epubcomics.core.reader.epub.VolumeKeyAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import java.io.File
import org.json.JSONObject
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.input.DragEvent
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.publication.Locator
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EpubReaderScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EpubReaderViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val eInkMode by viewModel.eInkMode.collectAsStateWithLifecycle()
    val customFontPath by viewModel.customFontPath.collectAsStateWithLifecycle()
    val customFontName by viewModel.customFontName.collectAsStateWithLifecycle()
    val currentLocator by viewModel.currentLocator.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val highlights by viewModel.highlights.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val sleepTimerMinutesLeft by viewModel.sleepTimerMinutesLeft.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val view = LocalView.current

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importCustomFont(uri)
    }

    var showBars by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var tocInitialTab by remember { mutableIntStateOf(0) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var pendingHighlight by remember { mutableStateOf<Pair<Locator, String>?>(null) }
    var lookupText by remember { mutableStateOf<String?>(null) }
    var zoomedImageFile by remember { mutableStateOf<File?>(null) }
    var sessionStartPage by remember { mutableIntStateOf(-1) }
    val sessionStartMs = remember { System.currentTimeMillis() }
    var navigatorRef by remember { mutableStateOf<EpubNavigatorFragment?>(null) }

    val latestSettings by rememberUpdatedState(settings)
    val latestEInkMode by rememberUpdatedState(eInkMode)
    val latestLocator by rememberUpdatedState(currentLocator)
    val latestUiState by rememberUpdatedState(uiState)

    // Estado de la animación tipo Google Play Books (hoja real sobre snapshot que sigue al dedo)
    var curlSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    val curlProgress = remember { Animatable(0f) }
    var curlForward by remember { mutableStateOf(true) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragTracking by remember { mutableStateOf(false) }
    var dragCommitted by remember { mutableStateOf(false) }
    val pageEasing = remember { CubicBezierEasing(0.22f, 0.1f, 0.25f, 1.0f) }

    fun canTurnPage(nav: EpubNavigatorFragment, forward: Boolean): Boolean {
        val ready = latestUiState as? EpubReaderUiState.Ready
        val loc = latestLocator ?: nav.currentLocator.value
        val pos = loc.locations.position
        val totalPages = ready?.totalPages ?: 0
        val totalProg = loc.locations.totalProgression
        val chapterProg = loc.locations.progression ?: 0.0

        val isAtStart = (pos != null && pos <= 1 && chapterProg <= 0.001) ||
            (totalProg != null && totalProg <= 0.0001)
        val isAtEnd = (pos != null && totalPages > 0 && pos >= totalPages) ||
            (totalProg != null && totalProg >= 0.999)

        if (!forward && isAtStart) return false
        if (forward && isAtEnd) return false
        return true
    }

    fun currentReaderBgArgb(): Int = when (latestSettings.epubPreferences.theme) {
        Theme.DARK -> Color.Black.toArgb()
        Theme.SEPIA -> Color(0xFFF4ECD8).toArgb()
        else -> Color.White.toArgb()
    }

    fun handleFingerDragStart(forward: Boolean): Boolean {
        val nav = navigatorRef ?: return false
        if (curlSnapshot != null) return false
        if (!canTurnPage(nav, forward)) return false
        val snap = captureViewSnapshot(nav.view, currentReaderBgArgb()) ?: return false
        curlForward = forward
        curlSnapshot = snap
        dragCommitted = if (forward) nav.goForward(animated = false) else nav.goBackward(animated = false)
        if (!dragCommitted) {
            curlSnapshot = null
            return false
        }
        return true
    }

    fun handleFingerDragMove(totalDx: Float, containerWidthPx: Int) {
        if (curlSnapshot == null) return
        val w = containerWidthPx.coerceAtLeast(1).toFloat()
        val directed = if (curlForward) -totalDx else totalDx
        val fraction = (directed / (w * 0.82f)).coerceIn(0f, 1f)
        scope.launch { curlProgress.snapTo(fraction) }
    }

    fun handleFingerDragEnd() {
        val nav = navigatorRef ?: return
        if (curlSnapshot == null) return
        val currentP = curlProgress.value
        val forward = curlForward
        val committed = dragCommitted
        val currentSettings = latestSettings
        val shouldComplete = currentP >= 0.22f
        scope.launch {
            if (shouldComplete) {
                val remMs = ((1f - currentP) * currentSettings.pageAnimationDurationMs)
                    .roundToInt().coerceIn(140, currentSettings.pageAnimationDurationMs)
                curlProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = remMs, easing = pageEasing)
                )
            } else {
                val backMs = (currentP * 300f).roundToInt().coerceIn(90, 300)
                curlProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = backMs, easing = pageEasing)
                )
                if (committed) {
                    if (forward) nav.goBackward(animated = false) else nav.goForward(animated = false)
                }
            }
            curlSnapshot = null
            curlProgress.snapTo(0f)
        }
    }

    LaunchedEffect(uiState) {
        val errorState = uiState as? EpubReaderUiState.Error ?: return@LaunchedEffect
        Toast.makeText(context, errorState.message, Toast.LENGTH_LONG).show()
        onBack()
    }

    fun triggerPageTurn(forward: Boolean) {
        val nav = navigatorRef ?: return
        if (curlSnapshot != null) return
        if (!canTurnPage(nav, forward)) return

        val currentSettings = latestSettings
        val useCurl = !latestEInkMode &&
            currentSettings.pageAnimation != PageAnimationMode.NONE &&
            currentSettings.epubPreferences.scroll != true

        if (!useCurl) {
            if (forward) nav.goForward(animated = false) else nav.goBackward(animated = false)
            return
        }

        val snap = captureViewSnapshot(nav.view, currentReaderBgArgb())
        if (snap != null) {
            curlForward = forward
            curlSnapshot = snap
            val moved = if (forward) nav.goForward(animated = false) else nav.goBackward(animated = false)
            if (moved) {
                scope.launch {
                    curlProgress.snapTo(0f)
                    curlProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = currentSettings.pageAnimationDurationMs,
                            easing = pageEasing
                        )
                    )
                    curlSnapshot = null
                    curlProgress.snapTo(0f)
                }
            } else {
                curlSnapshot = null
            }
        } else {
            if (forward) nav.goForward(animated = false) else nav.goBackward(animated = false)
        }
    }

    DisposableEffect(settings.volumeKeysTurnPage) {
        viewModel.setVolumeInterception(settings.volumeKeysTurnPage)
        onDispose {
            viewModel.setVolumeInterception(false)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.volumeKeyEvents.collect { action ->
            when (action) {
                VolumeKeyAction.NEXT_PAGE -> triggerPageTurn(forward = true)
                VolumeKeyAction.PREVIOUS_PAGE -> triggerPageTurn(forward = false)
            }
        }
    }

    // Control de barras del sistema (modo inmersivo y fondo negro real en modo oscuro)
    DisposableEffect(showBars, settings.epubPreferences.theme, view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val isReaderDark = settings.epubPreferences.theme == Theme.DARK
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.isAppearanceLightStatusBars = !isReaderDark
        controller?.isAppearanceLightNavigationBars = !isReaderDark
        if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        if (showBars) {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = true
            }
        }
    }

    // Brillo, Mantener pantalla encendida y Bloqueo de orientación
    DisposableEffect(settings.brightness, settings.keepScreenOn, settings.orientationLock) {
        val activity = context as? Activity
        val window = activity?.window
        if (window != null) {
            val lp = window.attributes
            lp.screenBrightness = if (settings.brightness < 0f) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            } else {
                settings.brightness.coerceIn(0.05f, 1f)
            }
            window.attributes = lp

            if (settings.keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        activity?.requestedOrientation = when (settings.orientationLock) {
            OrientationLock.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            OrientationLock.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            OrientationLock.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.recordSessionMinutes() }
    }

    LaunchedEffect(customFontPath, currentLocator, navigatorRef) {
        val nav = navigatorRef ?: return@LaunchedEffect
        val path = customFontPath
        if (path.isNullOrBlank()) {
            nav.evaluateJavascript(
                "var s = document.getElementById('luna-custom-font'); if (s) s.remove();"
            )
            return@LaunchedEffect
        }
        val b64 = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(path)
                if (f.exists() && f.length() in 1L..(10L * 1024 * 1024)) {
                    Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
                } else null
            }.getOrNull()
        } ?: return@LaunchedEffect
        val mime = if (path.endsWith(".otf", ignoreCase = true)) "font/otf" else "font/ttf"
        nav.evaluateJavascript(
            """
            (function(){
              var old = document.getElementById('luna-custom-font');
              if (old) old.remove();
              var style = document.createElement('style');
              style.id = 'luna-custom-font';
              style.textContent = "@font-face { font-family: 'LunaCustomFont'; src: url('data:$mime;base64,$b64'); } body, p, div, span, li { font-family: 'LunaCustomFont', serif !important; }";
              document.head.appendChild(style);
            })();
            """.trimIndent()
        )
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(settings.epubPreferences, navigatorRef) {
        navigatorRef?.submitPreferences(settings.epubPreferences)
    }

    LaunchedEffect(highlights, navigatorRef) {
        val nav = navigatorRef ?: return@LaunchedEffect
        val decorations = highlights.mapNotNull { entity ->
            val loc = runCatching { Locator.fromJSON(JSONObject(entity.locatorJson)) }.getOrNull()
                ?: return@mapNotNull null
            Decoration(
                id = "hl_${entity.id}",
                locator = loc,
                style = Decoration.Style.Highlight(tint = entity.colorArgb)
            )
        }
        nav.applyDecorations(decorations, group = "highlights")
    }

    LaunchedEffect(navigatorRef) {
        val nav = navigatorRef ?: return@LaunchedEffect
        nav.currentLocator.collectLatest { locator ->
            viewModel.onLocatorChanged(locator)
        }
    }

    val selectionActionModeCallback = remember {
        object : ActionMode.Callback {
            private val MENU_HIGHLIGHT = 1001
            private val MENU_DEFINE = 1002

            override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                menu?.add(0, MENU_HIGHLIGHT, 0, "Resaltar")
                menu?.add(0, MENU_DEFINE, 1, "Definir / Traducir")
                return true
            }

            override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?) = false

            override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
                val nav = navigatorRef ?: return false
                when (item?.itemId) {
                    MENU_HIGHLIGHT -> {
                        scope.launch {
                            val selection = nav.currentSelection()
                            if (selection != null) {
                                val text = selection.locator.text.highlight.orEmpty()
                                if (text.isNotBlank()) {
                                    pendingHighlight = selection.locator to text
                                }
                                nav.clearSelection()
                            }
                            mode?.finish()
                        }
                        return true
                    }
                    MENU_DEFINE -> {
                        scope.launch {
                            val selection = nav.currentSelection()
                            val text = selection?.locator?.text?.highlight?.trim().orEmpty()
                            if (text.isNotBlank()) {
                                lookupText = text
                            }
                            nav.clearSelection()
                            mode?.finish()
                        }
                        return true
                    }
                }
                return false
            }

            override fun onDestroyActionMode(mode: ActionMode?) {}
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            when (val state = uiState) {
                is EpubReaderUiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is EpubReaderUiState.Error -> {
                    // Vuelve automáticamente al Home mediante LaunchedEffect
                }
                is EpubReaderUiState.Ready -> {
                    val isReaderDark = settings.epubPreferences.theme == Theme.DARK
                    val isReaderSepia = settings.epubPreferences.theme == Theme.SEPIA
                    val readerBgColor = when (settings.epubPreferences.theme) {
                        Theme.DARK -> Color.Black
                        Theme.SEPIA -> Color(0xFFF4ECD8)
                        else -> Color.White
                    }
                    val readerBarContentColor = when {
                        eInkMode -> Color.Black
                        isReaderDark -> Color.White
                        isReaderSepia -> Color(0xFF3E2F1C)
                        else -> Color(0xFF1A1A1A)
                    }
                    val readerBackdropColor = when {
                        eInkMode -> Color(0xFFEAEAEA)
                        isReaderDark -> Color(0xFF0A0A0A)
                        isReaderSepia -> Color(0xFFE0D5B7)
                        else -> Color(0xFFE8E8E8)
                    }
                    val pageScale by animateFloatAsState(
                        targetValue = if (showBars) 0.74f else 1f,
                        animationSpec = if (eInkMode) tween(0) else tween(240, easing = FastOutSlowInEasing),
                        label = "epubMinimizeScale"
                    )
                    val pageCorner by animateDpAsState(
                        targetValue = if (showBars) 18.dp else 0.dp,
                        animationSpec = if (eInkMode) tween(0) else tween(240, easing = FastOutSlowInEasing),
                        label = "epubMinimizeCorner"
                    )
                    var contentTopOffsetPx by remember { mutableIntStateOf(0) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (showBars) readerBackdropColor else readerBgColor)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = pageScale
                                    scaleY = pageScale
                                    shape = RoundedCornerShape(pageCorner)
                                    clip = showBars
                                    shadowElevation = if (showBars && !eInkMode) 20f else 0f
                                }
                                .then(
                                    if (showBars) {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = readerBarContentColor.copy(alpha = if (eInkMode) 0.8f else 0.18f),
                                            shape = RoundedCornerShape(pageCorner)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .background(readerBgColor)
                        ) {
                            // Solo aplica recorte de cámara (0dp en tablets sin cámara en pantalla)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(
                                        WindowInsets.displayCutout.only(WindowInsetsSides.Top)
                                    )
                                    .padding(top = 12.dp, bottom = 14.dp)
                                    .onGloballyPositioned { coords ->
                                        contentTopOffsetPx = coords.positionInParent().y.roundToInt()
                                    }
                            ) {
                            EpubNavigatorHost(
                                readyState = state,
                                initialPreferences = settings.epubPreferences,
                                selectionCallback = selectionActionModeCallback,
                                interceptHorizontalDrag = !eInkMode &&
                                    settings.pageAnimation != PageAnimationMode.NONE &&
                                    settings.epubPreferences.scroll != true,
                                onDragStart = ::handleFingerDragStart,
                                onDragMove = ::handleFingerDragMove,
                                onDragEnd = ::handleFingerDragEnd,
                                onNavigatorAttached = { nav ->
                                    navigatorRef = nav
                                    nav.addInputListener(object : InputListener {
                                        override fun onTap(event: TapEvent): Boolean {
                                            val width = nav.view?.width ?: return false
                                            return when {
                                                event.point.x < width * 0.25f -> {
                                                    triggerPageTurn(forward = false)
                                                    true
                                                }
                                                event.point.x > width * 0.75f -> {
                                                    triggerPageTurn(forward = true)
                                                    true
                                                }
                                                else -> {
                                                    val cssX = (event.point.x / density).roundToInt()
                                                    val cssY = (event.point.y / density).roundToInt()
                                                    scope.launch {
                                                        val imgData = nav.evaluateJavascript(
                                                            """
                                                            (function(){
                                                              var el = document.elementFromPoint($cssX, $cssY);
                                                              if (!el) return '';
                                                              var img = el.tagName === 'IMG' ? el : (el.closest ? el.closest('img') : null);
                                                              if (!img || !img.complete || img.naturalWidth < 40) return '';
                                                              try {
                                                                var c = document.createElement('canvas');
                                                                c.width = img.naturalWidth;
                                                                c.height = img.naturalHeight;
                                                                c.getContext('2d').drawImage(img, 0, 0);
                                                                return c.toDataURL('image/png');
                                                              } catch(e) { return ''; }
                                                            })();
                                                            """.trimIndent()
                                                        ).orEmpty().trim('"')
                                                        if (imgData.startsWith("data:image/")) {
                                                            val saved = withContext(Dispatchers.IO) {
                                                                runCatching {
                                                                    val b64Part = imgData.substringAfter("base64,", "")
                                                                    if (b64Part.isBlank()) return@runCatching null
                                                                    val bytes = Base64.decode(b64Part, Base64.DEFAULT)
                                                                    val file = File(context.cacheDir, "epub_zoom_img.png")
                                                                    file.writeBytes(bytes)
                                                                    file
                                                                }.getOrNull()
                                                            }
                                                            if (saved != null) {
                                                                zoomedImageFile = saved
                                                            } else {
                                                                showBars = !showBars
                                                            }
                                                        } else {
                                                            showBars = !showBars
                                                        }
                                                    }
                                                    true
                                                }
                                            }
                                        }
                                    })
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Animación de hoja al 100% de la pantalla sin estirar ni desplazar el texto
                        curlSnapshot?.let { snapshot ->
                            BookPageCurlOverlay(
                                snapshot = snapshot,
                                progress = curlProgress.value,
                                forward = curlForward,
                                mode = settings.pageAnimation,
                                theme = settings.epubPreferences.theme,
                                contentTopOffsetPx = contentTopOffsetPx,
                                readerBgColor = readerBgColor,
                                modifier = Modifier.fillMaxSize()
                            )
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

                    // Barra superior (mismo color exacto que el fondo del libro: Claro, Sepia u Oscuro)
                    AnimatedVisibility(
                        visible = showBars,
                        enter = if (eInkMode) EnterTransition.None else fadeIn(),
                        exit = if (eInkMode) ExitTransition.None else fadeOut(),
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        Surface(
                            color = if (eInkMode) Color.White else readerBgColor,
                            contentColor = readerBarContentColor,
                            shadowElevation = 0.dp,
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
                                    IconButton(onClick = { showSearchSheet = true }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Search,
                                            contentDescription = "Buscar"
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            tocInitialTab = 0
                                            showTocSheet = true
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.List,
                                            contentDescription = "Capítulos, marcadores y frases"
                                        )
                                    }
                                    IconButton(onClick = viewModel::addBookmark) {
                                        Icon(
                                            imageVector = Icons.Outlined.BookmarkAdd,
                                            contentDescription = "Añadir marcador"
                                        )
                                    }
                                    IconButton(onClick = { showSettingsSheet = true }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Settings,
                                            contentDescription = "Ajustes de lectura"
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                    titleContentColor = readerBarContentColor,
                                    navigationIconContentColor = readerBarContentColor,
                                    actionIconContentColor = readerBarContentColor
                                )
                            )
                        }
                    }

                    // Barra inferior plana de borde a borde integrada al tema del libro (Opción A)
                    AnimatedVisibility(
                        visible = showBars,
                        enter = if (eInkMode) EnterTransition.None else fadeIn(),
                        exit = if (eInkMode) ExitTransition.None else fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Surface(
                            color = if (eInkMode) Color.White else readerBgColor,
                            contentColor = readerBarContentColor,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                androidx.compose.material3.HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = readerBarContentColor.copy(alpha = if (eInkMode) 0.5f else 0.12f)
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    val currentPos = (currentLocator?.locations?.position ?: 1).toFloat()
                                    var sliderPos by remember(currentPos) { mutableFloatStateOf(currentPos) }
                                    var isDraggingSlider by remember { mutableStateOf(false) }

                                    if (state.totalPages > 1) {
                                        SmoothSlider(
                                            value = sliderPos,
                                            onValueChange = {
                                                isDraggingSlider = true
                                                sliderPos = it
                                            },
                                            onValueChangeFinished = {
                                                isDraggingSlider = false
                                                val index = (sliderPos.roundToInt() - 1)
                                                    .coerceIn(0, state.positions.lastIndex)
                                                state.positions.getOrNull(index)?.let { target ->
                                                    navigatorRef?.go(target, animated = false)
                                                }
                                            },
                                            valueRange = 1f..state.totalPages.toFloat(),
                                            activeColor = MaterialTheme.colorScheme.primary,
                                            inactiveColor = readerBarContentColor.copy(alpha = 0.22f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(28.dp)
                                        )
                                    }

                                    val chapterTitle = currentLocator?.title?.takeIf { it.isNotBlank() }
                                    if (chapterTitle != null && !isDraggingSlider) {
                                        Text(
                                            text = chapterTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = readerBarContentColor.copy(alpha = 0.72f),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    val displayPage = if (isDraggingSlider) sliderPos.roundToInt() else currentLocator?.locations?.position
                                    if (sessionStartPage < 0 && displayPage != null) {
                                        sessionStartPage = displayPage
                                    }
                                    val pct = if (isDraggingSlider && state.totalPages > 0) {
                                        ((sliderPos / state.totalPages.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                                    } else {
                                        ((currentLocator?.locations?.totalProgression ?: 0.0) * 100).roundToInt()
                                    }
                                    val remainingPages = if (displayPage != null && state.totalPages > 0) {
                                        (state.totalPages - displayPage).coerceAtLeast(0)
                                    } else 0
                                    val etaLabel = remember(remainingPages, displayPage, sessionStartPage) {
                                        if (remainingPages <= 0) {
                                            null
                                        } else {
                                            val pagesRead = if (displayPage != null && sessionStartPage > 0) {
                                                (displayPage - sessionStartPage).coerceAtLeast(0)
                                            } else 0
                                            val elapsedMin = ((System.currentTimeMillis() - sessionStartMs) / 60_000f)
                                            val minsPerPage = if (pagesRead >= 3 && elapsedMin >= 1f) {
                                                ((elapsedMin / pagesRead) * 0.6f + 0.9f * 0.4f).coerceIn(0.35f, 3.0f)
                                            } else {
                                                0.9f
                                            }
                                            val totalMins = (remainingPages * minsPerPage).roundToInt().coerceAtLeast(1)
                                            if (totalMins >= 60) {
                                                "~${totalMins / 60} h ${totalMins % 60} min"
                                            } else {
                                                "~$totalMins min"
                                            }
                                        }
                                    }
                                    val pageLabel = if (isDraggingSlider && displayPage != null && state.totalPages > 0) {
                                        "Pág. $displayPage / ${state.totalPages} · $pct%"
                                    } else {
                                        when (settings.progressDisplayMode) {
                                            ProgressDisplayMode.PERCENTAGE -> "$pct% leído"
                                            ProgressDisplayMode.PAGE_NUMBER -> {
                                                if (displayPage != null && state.totalPages > 0) {
                                                    "Pág. $displayPage / ${state.totalPages}"
                                                } else {
                                                    "$pct%"
                                                }
                                            }
                                            ProgressDisplayMode.REMAINING_PAGES -> {
                                                if (displayPage != null && state.totalPages > 0) {
                                                    "Faltan $remainingPages págs."
                                                } else {
                                                    "$pct%"
                                                }
                                            }
                                            ProgressDisplayMode.REMAINING_TIME -> {
                                                if (etaLabel != null) {
                                                    "$etaLabel restantes"
                                                } else {
                                                    "Terminado"
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = pageLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = readerBarContentColor.copy(alpha = 0.88f),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (showTocSheet) {
                        Dialog(onDismissRequest = { showTocSheet = false }) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tonalElevation = 6.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TocBookmarksHighlightsSheet(
                                    initialTab = tocInitialTab,
                                    links = state.tableOfContents,
                                    bookmarks = bookmarks,
                                    highlights = highlights,
                                    onDismiss = { showTocSheet = false },
                                    onLinkClick = { link ->
                                        navigatorRef?.go(link, animated = true)
                                        showTocSheet = false
                                    },
                                    onBookmarkClick = { bookmark ->
                                        bookmark.locatorJson?.let { json ->
                                            runCatching { Locator.fromJSON(JSONObject(json)) }.getOrNull()
                                        }?.let { loc -> navigatorRef?.go(loc, animated = true) }
                                        showTocSheet = false
                                    },
                                    onDeleteBookmark = viewModel::deleteBookmark,
                                    onHighlightClick = { hl ->
                                        runCatching { Locator.fromJSON(JSONObject(hl.locatorJson)) }.getOrNull()
                                            ?.let { loc -> navigatorRef?.go(loc, animated = true) }
                                        showTocSheet = false
                                    },
                                    onDeleteHighlight = viewModel::deleteHighlight
                                )
                            }
                        }
                    }

                    if (showSearchSheet) {
                        Dialog(
                            onDismissRequest = {
                                showSearchSheet = false
                                viewModel.clearSearch()
                            }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tonalElevation = 6.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SearchInBookSheet(
                                    results = searchResults,
                                    isSearching = isSearching,
                                    onSearch = viewModel::searchInBook,
                                    onDismiss = {
                                        showSearchSheet = false
                                        viewModel.clearSearch()
                                    },
                                    onResultClick = { loc ->
                                        navigatorRef?.go(loc, animated = true)
                                        showSearchSheet = false
                                    }
                                )
                            }
                        }
                    }

                    if (showSettingsSheet) {
                        Dialog(onDismissRequest = { showSettingsSheet = false }) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tonalElevation = 6.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                EpubSettingsSheetContent(
                                    settings = settings,
                                    sleepTimerMinutesLeft = sleepTimerMinutesLeft,
                                    customFontName = customFontName,
                                    onDismiss = { showSettingsSheet = false },
                                    onImportCustomFont = { fontPickerLauncher.launch(arrayOf("*/*")) },
                                    onClearCustomFont = viewModel::clearCustomFont,
                                    onThemeChange = viewModel::updateTheme,
                                    onFontSizeChange = viewModel::updateFontSize,
                                    onFontOptionChange = viewModel::updateFontOption,
                                    onLineHeightChange = viewModel::updateLineHeight,
                                    onPageMarginsChange = viewModel::updatePageMargins,
                                    onTextAlignChange = viewModel::updateTextAlign,
                                    onHyphensChange = viewModel::updateHyphens,
                                    onPageAnimationChange = viewModel::updatePageAnimation,
                                    onPageAnimationDurationChange = viewModel::updatePageAnimationDuration,
                                    onProgressDisplayModeChange = viewModel::updateProgressDisplayMode,
                                    onSleepTimerChange = viewModel::setSleepTimer,
                                    onBrightnessChange = viewModel::updateBrightness,
                                    onOrientationLockChange = viewModel::updateOrientationLock,
                                    onKeepScreenOnChange = viewModel::updateKeepScreenOn,
                                    onVolumeKeysChange = viewModel::updateVolumeKeys,
                                    onScrollChange = viewModel::updateScroll
                                )
                            }
                        }
                    }

                    pendingHighlight?.let { (locator, text) ->
                        HighlightCreationDialog(
                            selectedText = text,
                            onDismiss = { pendingHighlight = null },
                            onConfirm = { note, colorArgb ->
                                viewModel.saveHighlight(locator, text, note, colorArgb)
                                pendingHighlight = null
                            }
                        )
                    }

                    lookupText?.let { selected ->
                        QuickDictionaryTranslateDialog(
                            selectedText = selected,
                            onOpenWebFallback = { query ->
                                val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                                    putExtra(SearchManager.QUERY, query)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            onDismiss = { lookupText = null }
                        )
                    }

                    zoomedImageFile?.let { imgFile ->
                        Dialog(
                            onDismissRequest = { zoomedImageFile = null },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black)
                            ) {
                                ZoomableAsyncImage(
                                    model = imgFile,
                                    contentDescription = "Imagen ampliada",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                                IconButton(
                                    onClick = { zoomedImageFile = null },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                                        .padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Cerrar imagen",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpubNavigatorHost(
    readyState: EpubReaderUiState.Ready,
    initialPreferences: EpubPreferences,
    selectionCallback: ActionMode.Callback,
    interceptHorizontalDrag: Boolean,
    onDragStart: (forward: Boolean) -> Boolean,
    onDragMove: (totalDx: Float, widthPx: Int) -> Unit,
    onDragEnd: () -> Unit,
    onNavigatorAttached: (EpubNavigatorFragment) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val containerId = remember { View.generateViewId() }
    val latestIntercept by rememberUpdatedState(interceptHorizontalDrag)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragMove by rememberUpdatedState(onDragMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            HorizontalDragInterceptLayout(ctx).apply {
                val fragmentContainer = FragmentContainerView(ctx).apply {
                    id = containerId
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                addView(fragmentContainer)
            }
        },
        update = { wrapper ->
            wrapper.shouldInterceptDrag = latestIntercept
            wrapper.onDragStart = { forward -> latestOnDragStart(forward) }
            wrapper.onDragMove = { dx, w -> latestOnDragMove(dx, w) }
            wrapper.onDragEnd = { latestOnDragEnd() }

            val fm = activity?.supportFragmentManager ?: return@AndroidView
            val existing = fm.findFragmentById(containerId) as? EpubNavigatorFragment
            if (existing == null) {
                fm.fragmentFactory = readyState.navigatorFactory.createFragmentFactory(
                    initialLocator = readyState.initialLocator,
                    initialPreferences = initialPreferences,
                    configuration = EpubNavigatorFragment.Configuration(
                        selectionActionModeCallback = selectionCallback
                    )
                )
                fm.beginTransaction()
                    .replace(containerId, EpubNavigatorFragment::class.java, null)
                    .commitNowAllowingStateLoss()

                (fm.findFragmentById(containerId) as? EpubNavigatorFragment)?.let(onNavigatorAttached)
            }
        }
    )
}

/**
 * Intercepta únicamente gestos de arrastre horizontal antes de que lleguen al ViewPager/WebView
 * de Readium, evitando que se dispare el deslizamiento nativo al mismo tiempo que la animación de hoja.
 * Los toques y la selección de texto pasan intactos a Readium.
 */
private class HorizontalDragInterceptLayout(context: Context) : FrameLayout(context) {
    var shouldInterceptDrag: Boolean = false
    var onDragStart: (Boolean) -> Boolean = { false }
    var onDragMove: (Float, Int) -> Unit = { _, _ -> }
    var onDragEnd: () -> Unit = {}

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var isDragging = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!shouldInterceptDrag) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                isDragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (!isDragging && abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.25f) {
                    if (onDragStart(dx < 0f)) {
                        isDragging = true
                        onDragMove(dx, width)
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isDragging) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                onDragMove(event.x - downX, width)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                onDragEnd()
                return true
            }
        }
        return true
    }
}
