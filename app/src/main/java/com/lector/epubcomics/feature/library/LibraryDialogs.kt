package com.lector.epubcomics.feature.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.lector.epubcomics.core.files.OnlineMetadataCandidate
import com.lector.epubcomics.core.model.BookItem
import com.lector.epubcomics.core.ui.i18n.LocalAppStrings
import com.lector.epubcomics.core.ui.theme.AppColorPalette

/**
 * Modal flotante centrada de acciones rápidas (separada de la edición de metadatos):
 * Editar metadatos, Marcar leído/no leído y Quitar de la biblioteca.
 */
@Composable
fun BookActionsDialog(
    book: BookItem,
    onDismiss: () -> Unit,
    onEditMetadata: () -> Unit,
    onEditTags: () -> Unit = {},
    onMarkFinished: () -> Unit,
    onMarkUnread: () -> Unit,
    onRefreshCache: () -> Unit = {},
    onDelete: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
                    }
                }
                HorizontalDivider()
                val strings = LocalAppStrings.current
                ActionRow(
                    icon = Icons.Outlined.Edit,
                    label = strings.editMetadata,
                    onClick = onEditMetadata
                )
                ActionRow(
                    icon = Icons.Outlined.Label,
                    label = "Etiquetas / Estanterías",
                    onClick = onEditTags
                )
                ActionRow(
                    icon = Icons.Outlined.CheckCircle,
                    label = strings.markAsRead,
                    onClick = onMarkFinished
                )
                ActionRow(
                    icon = Icons.Outlined.RadioButtonUnchecked,
                    label = strings.markAsUnread,
                    onClick = onMarkUnread
                )
                ActionRow(
                    icon = Icons.Outlined.Refresh,
                    label = "Limpiar caché y recargar",
                    onClick = onRefreshCache
                )
                HorizontalDivider()
                ActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = strings.removeFromLibrary,
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
fun CollectionActionsDialog(
    collectionName: String,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onMarkAllRead: () -> Unit,
    onMarkAllUnread: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = collectionName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
                    }
                }
                HorizontalDivider()
                ActionRow(
                    icon = Icons.Outlined.Edit,
                    label = "Renombrar colección",
                    onClick = onRename
                )
                ActionRow(
                    icon = Icons.Outlined.CheckCircle,
                    label = "Marcar colección como leída",
                    onClick = onMarkAllRead
                )
                ActionRow(
                    icon = Icons.Outlined.RadioButtonUnchecked,
                    label = "Marcar colección como no leída",
                    onClick = onMarkAllUnread
                )
            }
        }
    }
}

@Composable
fun EditBookTagsDialog(
    book: BookItem,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val presetTags = listOf("Favoritos", "Pendientes", "Para releer", "Sci-Fi", "Fantasía")
    var selectedTags by remember(book.id) { mutableStateOf(book.tags) }
    var customInput by remember { mutableStateOf("") }

    val allChips = remember(selectedTags) {
        (presetTags + selectedTags).distinctBy { it.lowercase() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Etiquetas / Estanterías") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allChips.forEach { tag ->
                        val isSelected = selectedTags.any { it.equals(tag, ignoreCase = true) }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedTags = if (isSelected) {
                                    selectedTags.filterNot { it.equals(tag, ignoreCase = true) }
                                } else {
                                    selectedTags + tag
                                }
                            },
                            label = { Text(tag) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { customInput = it },
                        placeholder = { Text("Nueva etiqueta...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val clean = customInput.trim().replace(",", "")
                            if (clean.isNotBlank() && selectedTags.none { it.equals(clean, ignoreCase = true) }) {
                                selectedTags = selectedTags + clean
                            }
                            customInput = ""
                        },
                        enabled = customInput.isNotBlank()
                    ) { Text("Añadir") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selectedTags) }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun RenameCollectionDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Renombrar colección") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre de la colección") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name) },
                enabled = name.isNotBlank()
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

/**
 * Diálogo dedicado exclusivamente a editar metadatos (Título, Autor, Calificación
 * con estrellas y búsqueda opcional en internet). Sin selector de sección ni borrado.
 */
@Composable
fun EditBookMetadataDialog(
    book: BookItem,
    onlineResults: List<OnlineMetadataCandidate>,
    isSearchingOnline: Boolean,
    onSearchOnline: (String) -> Unit,
    onClearOnline: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (title: String, author: String?, rating: Int, coverUrl: String?) -> Unit
) {
    var title by remember(book.id) { mutableStateOf(book.title) }
    var author by remember(book.id) { mutableStateOf(book.author.orEmpty()) }
    var rating by remember(book.id) { mutableIntStateOf(book.rating) }
    var selectedCoverUrl by remember(book.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = {
            onClearOnline()
            onDismiss()
        },
        title = { Text("Editar metadatos") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Autor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Sistema de calificación con estrellas (1 a 5)
                Column {
                    Text(text = "Calificación", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        for (star in 1..5) {
                            IconButton(
                                onClick = { rating = if (rating == star) 0 else star },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = if (star <= rating) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "$star estrellas",
                                    tint = if (star <= rating) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                // Búsqueda opcional de metadatos en internet
                OutlinedButton(
                    onClick = { onSearchOnline(title) },
                    enabled = title.isNotBlank() && !isSearchingOnline,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isSearchingOnline) "Buscando..." else "Buscar metadatos en internet")
                }

                if (isSearchingOnline) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                } else if (onlineResults.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "Resultados encontrados (toca para aplicar):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                    ) {
                        items(onlineResults) { candidate ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        title = candidate.title
                                        if (!candidate.author.isNullOrBlank()) author = candidate.author
                                        selectedCoverUrl = candidate.coverUrl
                                        onClearOnline()
                                    }
                                    .padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = candidate.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!candidate.author.isNullOrBlank()) {
                                    Text(
                                        text = candidate.author,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onClearOnline()
                    onSave(title, author, rating, selectedCoverUrl)
                },
                enabled = title.isNotBlank()
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onClearOnline()
                    onDismiss()
                }
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun HomeLayoutDialog(
    layoutMode: HomeLayoutMode,
    homeGridColumns: Int,
    homeCoverSize: ThumbnailSize,
    readingLimit: Int,
    showRecommendations: Boolean,
    showRecent: Boolean,
    showFavorites: Boolean,
    onLayoutModeChange: (HomeLayoutMode) -> Unit,
    onHomeGridColumnsChange: (Int) -> Unit,
    onHomeCoverSizeChange: (ThumbnailSize) -> Unit,
    onReadingLimitChange: (Int) -> Unit,
    onShowRecommendationsChange: (Boolean) -> Unit,
    onShowRecentChange: (Boolean) -> Unit,
    onShowFavoritesChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val limitOptions = listOf(3 to "3", 6 to "6", 10 to "10", 20 to "20", 0 to "Todos")
    val columnOptions = listOf(2 to "2 columnas", 3 to "3 columnas", 4 to "4 columnas")

    var layoutMenuExpanded by remember { mutableStateOf(false) }
    var columnsMenuExpanded by remember { mutableStateOf(false) }
    var coverSizeMenuExpanded by remember { mutableStateOf(false) }
    var limitMenuExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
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
                        text = "Diseño de Inicio",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = strings.close
                        )
                    }
                }

                SettingsDropdownSelector(
                    label = strings.largeScreenView,
                    selectedText = layoutMode.label,
                    expanded = layoutMenuExpanded,
                    onExpandedChange = { layoutMenuExpanded = it }
                ) {
                    HomeLayoutMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.label) },
                            trailingIcon = {
                                if (layoutMode == mode) {
                                    Icon(Icons.Outlined.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onLayoutModeChange(mode)
                                layoutMenuExpanded = false
                            }
                        )
                    }
                }

                if (layoutMode == HomeLayoutMode.GRID) {
                    val currentColLabel = columnOptions.firstOrNull { it.first == homeGridColumns }?.second
                        ?: "$homeGridColumns columnas"
                    SettingsDropdownSelector(
                        label = "Columnas en cuadrícula",
                        selectedText = currentColLabel,
                        expanded = columnsMenuExpanded,
                        onExpandedChange = { columnsMenuExpanded = it }
                    ) {
                        columnOptions.forEach { (cols, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                trailingIcon = {
                                    if (homeGridColumns == cols) {
                                        Icon(Icons.Outlined.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    onHomeGridColumnsChange(cols)
                                    columnsMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                SettingsDropdownSelector(
                    label = "Tamaño de portadas",
                    selectedText = homeCoverSize.label,
                    expanded = coverSizeMenuExpanded,
                    onExpandedChange = { coverSizeMenuExpanded = it }
                ) {
                    ThumbnailSize.entries.forEach { size ->
                        DropdownMenuItem(
                            text = { Text(size.label) },
                            trailingIcon = {
                                if (homeCoverSize == size) {
                                    Icon(Icons.Outlined.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onHomeCoverSizeChange(size)
                                coverSizeMenuExpanded = false
                            }
                        )
                    }
                }

                val currentLimitLabel = limitOptions.firstOrNull { it.first == readingLimit }?.second ?: readingLimit.toString()
                SettingsDropdownSelector(
                    label = strings.readingLimit,
                    selectedText = currentLimitLabel,
                    expanded = limitMenuExpanded,
                    onExpandedChange = { limitMenuExpanded = it }
                ) {
                    limitOptions.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            trailingIcon = {
                                if (readingLimit == value) {
                                    Icon(Icons.Outlined.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onReadingLimitChange(value)
                                limitMenuExpanded = false
                            }
                        )
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.showRecommended,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = showRecommendations,
                        onCheckedChange = onShowRecommendationsChange
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.showRecent,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = showRecent,
                        onCheckedChange = onShowRecentChange
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Favoritos",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = showFavorites,
                        onCheckedChange = onShowFavoritesChange
                    )
                }
            }
        }
    }
}

@Composable
fun HomeOptionsDialog(
    appThemeMode: AppThemeMode,
    appColorPalette: AppColorPalette,
    appLanguage: AppLanguage,
    eInkMode: Boolean,
    onAppThemeModeChange: (AppThemeMode) -> Unit,
    onAppColorPaletteChange: (AppColorPalette) -> Unit,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onEInkModeChange: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onExportHighlightsMarkdown: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current

    Dialog(onDismissRequest = onDismiss) {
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = strings.close
                        )
                    }
                }

                var themeMenuExpanded by remember { mutableStateOf(false) }
                var paletteMenuExpanded by remember { mutableStateOf(false) }
                var languageMenuExpanded by remember { mutableStateOf(false) }

                SettingsDropdownSelector(
                    label = strings.theme,
                    selectedText = appThemeMode.label,
                    expanded = themeMenuExpanded,
                    onExpandedChange = { themeMenuExpanded = it }
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.label) },
                            trailingIcon = {
                                if (appThemeMode == mode) {
                                    Icon(Icons.Outlined.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onAppThemeModeChange(mode)
                                themeMenuExpanded = false
                            }
                        )
                    }
                }

                SettingsDropdownSelector(
                    label = strings.accentColor,
                    selectedText = appColorPalette.label,
                    leadingDotColor = appColorPalette.previewColor,
                    expanded = paletteMenuExpanded,
                    onExpandedChange = { paletteMenuExpanded = it }
                ) {
                    AppColorPalette.entries.forEach { palette ->
                        DropdownMenuItem(
                            text = { Text(palette.label) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(palette.previewColor)
                                )
                            },
                            trailingIcon = {
                                if (appColorPalette == palette) {
                                    Icon(Icons.Outlined.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onAppColorPaletteChange(palette)
                                paletteMenuExpanded = false
                            }
                        )
                    }
                }

                SettingsDropdownSelector(
                    label = strings.language,
                    selectedText = appLanguage.label,
                    expanded = languageMenuExpanded,
                    onExpandedChange = { languageMenuExpanded = it }
                ) {
                    AppLanguage.entries.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text(lang.label) },
                            trailingIcon = {
                                if (appLanguage == lang) {
                                    Icon(Icons.Outlined.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onAppLanguageChange(lang)
                                languageMenuExpanded = false
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Modo tinta electrónica (E-Ink)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Alto contraste B/N, sin animaciones y menor uso de RAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = eInkMode,
                        onCheckedChange = onEInkModeChange
                    )
                }

                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = strings.backupSection, style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportBackup,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.exportBackup, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onImportBackup,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.importBackup, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = onExportHighlightsMarkdown,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Exportar frases y notas (.md)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                HorizontalDivider()
                val context = LocalContext.current
                val appVersion = remember(context) {
                    runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull().orEmpty().ifBlank { "0.1.0" }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "lunaReader v$appVersion",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Desarrollado por Adrian Figueroa",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsDropdownSelector(
    label: String,
    selectedText: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    leadingDotColor: androidx.compose.ui.graphics.Color? = null,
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
                    if (leadingDotColor != null) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(leadingDotColor)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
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
