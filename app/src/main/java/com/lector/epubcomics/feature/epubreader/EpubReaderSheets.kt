package com.lector.epubcomics.feature.epubreader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lector.epubcomics.core.ui.components.SmoothSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lector.epubcomics.core.database.BookmarkEntity
import com.lector.epubcomics.core.database.HighlightEntity
import com.lector.epubcomics.core.files.DictionaryResult
import com.lector.epubcomics.core.files.DictionaryTranslateService
import com.lector.epubcomics.core.reader.epub.OrientationLock
import com.lector.epubcomics.core.reader.epub.PageAnimationMode
import com.lector.epubcomics.core.reader.epub.ProgressDisplayMode
import com.lector.epubcomics.core.reader.epub.ReaderFontOption
import com.lector.epubcomics.core.reader.epub.ReaderSettingsState
import com.lector.epubcomics.core.reader.epub.ReaderTextAlignOption
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import kotlin.math.roundToInt

@Composable
fun TocBookmarksHighlightsSheet(
    initialTab: Int = 0,
    links: List<Link>,
    bookmarks: List<BookmarkEntity>,
    highlights: List<HighlightEntity>,
    onDismiss: () -> Unit = {},
    onLinkClick: (Link) -> Unit,
    onBookmarkClick: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onHighlightClick: (HighlightEntity) -> Unit,
    onDeleteHighlight: (Long) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    val tabs = listOf("Capítulos", "Marcadores (${bookmarks.size})", "Destacados (${highlights.size})")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 280.dp, max = 520.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Contenido",
                style = MaterialTheme.typography.titleMedium
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
            }
        }
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                if (links.isEmpty()) {
                    EmptySheetMessage("Este libro no incluye tabla de contenidos.")
                } else {
                    LazyColumn {
                        items(links) { link ->
                            Text(
                                text = link.title ?: link.href.toString(),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLinkClick(link) }
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
            1 -> {
                if (bookmarks.isEmpty()) {
                    EmptySheetMessage("No tienes marcadores guardados en este libro.")
                } else {
                    LazyColumn {
                        items(bookmarks, key = { it.id }) { bookmark ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onBookmarkClick(bookmark) }
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bookmark.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(onClick = { onDeleteBookmark(bookmark.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Eliminar marcador"
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
            2 -> {
                if (highlights.isEmpty()) {
                    EmptySheetMessage("Selecciona texto en el libro y pulsa «Resaltar» para guardar citas o notas.")
                } else {
                    LazyColumn {
                        items(highlights, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onHighlightClick(item) }
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(item.colorArgb))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "«${item.selectedText}»",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!item.note.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = item.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontStyle = FontStyle.Italic,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteHighlight(item.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Eliminar resaltado"
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySheetMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SearchInBookSheet(
    results: List<Locator>,
    isSearching: Boolean,
    onSearch: (String) -> Unit,
    onDismiss: () -> Unit = {},
    onResultClick: (Locator) -> Unit
) {
    var query by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 300.dp, max = 520.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Buscar en el libro",
                style = MaterialTheme.typography.titleMedium
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Palabra o frase...") },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { onSearch(query) }) {
                    Icon(Icons.Outlined.Search, contentDescription = "Buscar")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        when {
            isSearching -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            results.isEmpty() && query.isNotBlank() -> {
                Text(
                    text = "Sin resultados para «$query». Pulsa el icono de lupa para buscar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                LazyColumn {
                    items(results) { locator ->
                        val snippet = buildString {
                            locator.text.before?.let { append(it) }
                            locator.text.highlight?.let { append("[$it]") }
                            locator.text.after?.let { append(it) }
                        }.ifBlank { locator.title ?: "Coincidencia" }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onResultClick(locator) }
                                .padding(vertical = 10.dp)
                        ) {
                            locator.title?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = snippet,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun HighlightCreationDialog(
    selectedText: String,
    onDismiss: () -> Unit,
    onConfirm: (note: String?, colorArgb: Int) -> Unit
) {
    val palette = listOf(
        0xFFFFEB3B.toInt(), // Amarillo
        0xFF81C784.toInt(), // Verde
        0xFF64B5F6.toInt(), // Azul
        0xFFF06292.toInt()  // Rosa
    )
    var selectedColor by remember { mutableIntStateOf(palette.first()) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Resaltar texto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "«$selectedText»",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    palette.forEach { colorArgb ->
                        val isSelected = selectedColor == colorArgb
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(colorArgb))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { selectedColor = colorArgb }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Nota opcional") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(note, selectedColor) }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun EpubSettingsSheetContent(
    settings: ReaderSettingsState,
    sleepTimerMinutesLeft: Int?,
    customFontName: String? = null,
    onDismiss: () -> Unit = {},
    onImportCustomFont: () -> Unit = {},
    onClearCustomFont: () -> Unit = {},
    onThemeChange: (Theme) -> Unit,
    onFontSizeChange: (Double) -> Unit,
    onFontOptionChange: (ReaderFontOption) -> Unit,
    onLineHeightChange: (Double) -> Unit,
    onPageMarginsChange: (Double) -> Unit,
    onTextAlignChange: (ReaderTextAlignOption) -> Unit,
    onHyphensChange: (Boolean) -> Unit,
    onPageAnimationChange: (PageAnimationMode) -> Unit,
    onPageAnimationDurationChange: (Int) -> Unit,
    onProgressDisplayModeChange: (ProgressDisplayMode) -> Unit,
    onSleepTimerChange: (Int?) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onOrientationLockChange: (OrientationLock) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onVolumeKeysChange: (Boolean) -> Unit,
    onScrollChange: (Boolean) -> Unit
) {
    val prefs = settings.epubPreferences
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Ajustes de lectura", style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
            }
        }

        // Tema (menú desplegable)
        var themeExpanded by remember { mutableStateOf(false) }
        val themeLabel = when (prefs.theme) {
            Theme.SEPIA -> "Sepia"
            Theme.DARK -> "Oscuro"
            else -> "Claro"
        }
        EpubDropdownSelector(
            label = "Tema",
            selectedText = themeLabel,
            expanded = themeExpanded,
            onExpandedChange = { themeExpanded = it }
        ) {
            listOf(Theme.LIGHT to "Claro", Theme.SEPIA to "Sepia", Theme.DARK to "Oscuro").forEach { (themeVal, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    trailingIcon = { if (prefs.theme == themeVal) Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = {
                        onThemeChange(themeVal)
                        themeExpanded = false
                    }
                )
            }
        }

        // Tipografía (menú desplegable + fuente personalizada)
        var fontExpanded by remember { mutableStateOf(false) }
        EpubDropdownSelector(
            label = "Tipografía",
            selectedText = customFontName ?: settings.fontOption.label,
            expanded = fontExpanded,
            onExpandedChange = { fontExpanded = it }
        ) {
            ReaderFontOption.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    trailingIcon = {
                        if (customFontName == null && settings.fontOption == option) {
                            Icon(Icons.Outlined.Check, contentDescription = null)
                        }
                    },
                    onClick = {
                        if (customFontName != null) onClearCustomFont()
                        onFontOptionChange(option)
                        fontExpanded = false
                    }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.OutlinedButton(
                onClick = onImportCustomFont,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (customFontName != null) "Fuente: $customFontName" else "Importar fuente (.ttf / .otf)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (customFontName != null) {
                TextButton(onClick = onClearCustomFont) {
                    Text("Quitar")
                }
            }
        }

        // Tamaño de fuente
        Column {
            val fontSize = (prefs.fontSize ?: 1.0).toFloat()
            Text(
                text = "Tamaño de fuente (${(fontSize * 100).roundToInt()}%)",
                style = MaterialTheme.typography.labelLarge
            )
            SmoothSlider(
                value = fontSize,
                onValueChange = { onFontSizeChange(it.toDouble()) },
                valueRange = 0.7f..2.0f
            )
        }

        // Interlineado
        Column {
            val lineHeight = (prefs.lineHeight ?: 1.3).toFloat()
            Text(
                text = "Interlineado (${"%.1f".format(lineHeight)})",
                style = MaterialTheme.typography.labelLarge
            )
            SmoothSlider(
                value = lineHeight,
                onValueChange = { onLineHeightChange(it.toDouble()) },
                valueRange = 1.0f..2.0f
            )
        }

        // Márgenes
        Column {
            val margins = (prefs.pageMargins ?: 1.0).toFloat()
            Text(
                text = "Márgenes laterales (${"%.1f".format(margins)})",
                style = MaterialTheme.typography.labelLarge
            )
            SmoothSlider(
                value = margins,
                onValueChange = { onPageMarginsChange(it.toDouble()) },
                valueRange = 0.4f..2.2f
            )
        }

        // Alineación (menú desplegable)
        var alignExpanded by remember { mutableStateOf(false) }
        EpubDropdownSelector(
            label = "Alineación",
            selectedText = settings.textAlignOption.label,
            expanded = alignExpanded,
            onExpandedChange = { alignExpanded = it }
        ) {
            ReaderTextAlignOption.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    trailingIcon = { if (settings.textAlignOption == option) Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = {
                        onTextAlignChange(option)
                        alignExpanded = false
                    }
                )
            }
        }

        // Animación de paso de página (menú desplegable)
        var animExpanded by remember { mutableStateOf(false) }
        EpubDropdownSelector(
            label = "Animación de paso de página",
            selectedText = settings.pageAnimation.label,
            expanded = animExpanded,
            onExpandedChange = { animExpanded = it }
        ) {
            PageAnimationMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode.label) },
                    trailingIcon = { if (settings.pageAnimation == mode) Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = {
                        onPageAnimationChange(mode)
                        animExpanded = false
                    }
                )
            }
        }

        if (settings.pageAnimation != PageAnimationMode.NONE) {
            var speedExpanded by remember { mutableStateOf(false) }
            val speedPresets = listOf(
                1200 to "Muy lenta",
                850 to "Lenta",
                500 to "Media",
                280 to "Rápida"
            )
            val currentSpeedLabel = speedPresets.firstOrNull { it.first == settings.pageAnimationDurationMs }?.second ?: "Lenta"
            EpubDropdownSelector(
                label = "Velocidad de paso de página",
                selectedText = currentSpeedLabel,
                expanded = speedExpanded,
                onExpandedChange = { speedExpanded = it }
            ) {
                speedPresets.forEach { (ms, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        trailingIcon = { if (settings.pageAnimationDurationMs == ms) Icon(Icons.Outlined.Check, contentDescription = null) },
                        onClick = {
                            onPageAnimationDurationChange(ms)
                            speedExpanded = false
                        }
                    )
                }
            }
        }

        // Indicador de progreso en barra inferior (menú desplegable)
        var progressExpanded by remember { mutableStateOf(false) }
        EpubDropdownSelector(
            label = "Mostrar en barra inferior",
            selectedText = settings.progressDisplayMode.label,
            expanded = progressExpanded,
            onExpandedChange = { progressExpanded = it }
        ) {
            ProgressDisplayMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode.label) },
                    trailingIcon = { if (settings.progressDisplayMode == mode) Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = {
                        onProgressDisplayModeChange(mode)
                        progressExpanded = false
                    }
                )
            }
        }

        // Temporizador de sueño (menú desplegable)
        var timerExpanded by remember { mutableStateOf(false) }
        val timerOptions = listOf(null to "Off", 15 to "15m", 30 to "30m", 60 to "60m")
        val currentTimerLabel = if (sleepTimerMinutesLeft != null) {
            "Quedan $sleepTimerMinutesLeft min"
        } else {
            "Off"
        }
        EpubDropdownSelector(
            label = "Temporizador de sueño",
            selectedText = currentTimerLabel,
            expanded = timerExpanded,
            onExpandedChange = { timerExpanded = it }
        ) {
            timerOptions.forEach { (mins, label) ->
                val isSelected = (mins == null && sleepTimerMinutesLeft == null) ||
                    (mins != null && sleepTimerMinutesLeft == mins)
                DropdownMenuItem(
                    text = { Text(label) },
                    trailingIcon = { if (isSelected) Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = {
                        onSleepTimerChange(mins)
                        timerExpanded = false
                    }
                )
            }
        }

        // Brillo del lector
        Column {
            val isSystem = settings.brightness < 0f
            Text(
                text = if (isSystem) "Brillo (Sistema)" else "Brillo (${(settings.brightness * 100).roundToInt()}%)",
                style = MaterialTheme.typography.labelLarge
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmoothSlider(
                    value = if (isSystem) 0.5f else settings.brightness,
                    onValueChange = onBrightnessChange,
                    valueRange = 0.05f..1.0f,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onBrightnessChange(-1f) }) {
                    Text("Auto")
                }
            }
        }

        // Orientación (menú desplegable)
        var orientExpanded by remember { mutableStateOf(false) }
        EpubDropdownSelector(
            label = "Orientación",
            selectedText = settings.orientationLock.label,
            expanded = orientExpanded,
            onExpandedChange = { orientExpanded = it }
        ) {
            OrientationLock.entries.forEach { lock ->
                DropdownMenuItem(
                    text = { Text(lock.label) },
                    trailingIcon = { if (settings.orientationLock == lock) Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = {
                        onOrientationLockChange(lock)
                        orientExpanded = false
                    }
                )
            }
        }

        // Switches
        SettingsSwitchRow(
            title = "Guiones automáticos",
            checked = prefs.hyphens ?: false,
            onCheckedChange = onHyphensChange
        )
        SettingsSwitchRow(
            title = "Desplazamiento vertical continuo",
            checked = prefs.scroll ?: false,
            onCheckedChange = onScrollChange
        )
        SettingsSwitchRow(
            title = "Pasar página con botones de volumen",
            checked = settings.volumeKeysTurnPage,
            onCheckedChange = onVolumeKeysChange
        )
        SettingsSwitchRow(
            title = "Mantener pantalla encendida",
            checked = settings.keepScreenOn,
            onCheckedChange = onKeepScreenOnChange
        )
    }
}

@Composable
private fun EpubDropdownSelector(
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

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun QuickDictionaryTranslateDialog(
    selectedText: String,
    onOpenWebFallback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Diccionario, 1 = Traducir
    var isLoadingDict by remember(selectedText) { mutableStateOf(true) }
    var dictResult by remember(selectedText) { mutableStateOf<DictionaryResult?>(null) }

    var enToEs by remember { mutableStateOf(true) }
    var isLoadingTrans by remember(selectedText, enToEs) { mutableStateOf(true) }
    var translatedText by remember(selectedText, enToEs) { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedText) {
        isLoadingDict = true
        dictResult = DictionaryTranslateService.define(selectedText)
        isLoadingDict = false
    }

    LaunchedEffect(selectedText, enToEs) {
        isLoadingTrans = true
        translatedText = DictionaryTranslateService.translate(
            text = selectedText,
            fromLang = if (enToEs) "en" else "es",
            toLang = if (enToEs) "es" else "en"
        )
        isLoadingTrans = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedText.trim().take(36),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Diccionario") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Traducir") }
                    )
                }

                if (selectedTab == 0) {
                    when {
                        isLoadingDict -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }
                        dictResult != null -> {
                            val res = dictResult!!
                            if (!res.phonetic.isNullOrBlank()) {
                                Text(
                                    text = res.phonetic,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            res.meanings.forEach { meaning ->
                                Text(
                                    text = "• $meaning",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (res.source.isNotBlank()) {
                                Text(
                                    text = "Fuente: ${res.source}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = "No se encontró una definición en línea para este texto (o estás sin conexión).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = enToEs,
                            onClick = { enToEs = true },
                            label = { Text("EN → ES") }
                        )
                        FilterChip(
                            selected = !enToEs,
                            onClick = { enToEs = false },
                            label = { Text("ES → EN") }
                        )
                    }
                    when {
                        isLoadingTrans -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }
                        !translatedText.isNullOrBlank() -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = translatedText!!,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = "No se pudo traducir (verifica tu conexión o usa la búsqueda externa).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val prefix = if (selectedTab == 0) "definir" else "traducir"
                onOpenWebFallback("$prefix $selectedText")
            }) {
                Text("Buscar en web")
            }
        }
    )
}
