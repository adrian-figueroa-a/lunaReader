package com.lector.epubcomics.feature.stats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.lector.epubcomics.core.ui.components.SmoothProgressBar
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lector.epubcomics.core.database.BookDao
import com.lector.epubcomics.core.database.DailyReadingDao
import com.lector.epubcomics.core.model.ContentCategory
import com.lector.epubcomics.core.ui.i18n.LocalAppStrings
import com.lector.epubcomics.feature.library.HomePreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

data class ReadingStatsUiState(
    val totalItems: Int = 0,
    val booksCount: Int = 0,
    val comicsCount: Int = 0,
    val mangaCount: Int = 0,
    val completedCount: Int = 0,
    val completedThisYear: Int = 0,
    val readingCount: Int = 0,
    val unreadCount: Int = 0,
    val avgProgressPercent: Int = 0,
    val avgRating: Float = 0f,
    val ratedCount: Int = 0,
    val readingStreakDays: Int = 0,
    val todayReadingMinutes: Int = 0,
    val dailyGoalMinutes: Int = 20,
    val totalReadingMinutes: Int = 0,
    val dailyMinutesByDate: Map<LocalDate, Int> = emptyMap()
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    bookDao: BookDao,
    dailyReadingDao: DailyReadingDao,
    private val homePreferencesRepository: HomePreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<ReadingStatsUiState> = combine(
        bookDao.observeAllBooks(),
        homePreferencesRepository.settings,
        dailyReadingDao.observeAll()
    ) { books, settings, dailyEntries ->
        val total = books.size
        val completed = books.count { it.progressPercent >= 0.99f }
        val currentYear = LocalDate.now().year
        val zone = ZoneId.systemDefault()
        val completedThisYear = books.count { book ->
            book.progressPercent >= 0.99f && book.lastReadAt?.let { ts ->
                Instant.ofEpochMilli(ts).atZone(zone).year == currentYear
            } == true
        }
        val reading = books.count { it.lastReadAt != null && it.progressPercent < 0.99f }
        val unread = books.count { it.lastReadAt == null }
        val avgProg = if (total > 0) (books.map { it.progressPercent }.average() * 100.0).roundToInt() else 0
        val rated = books.filter { it.rating > 0 }
        val avgRating = if (rated.isNotEmpty()) rated.map { it.rating }.average().toFloat() else 0f

        val dailyMap = linkedMapOf<LocalDate, Int>()
        for (entry in dailyEntries) {
            runCatching { LocalDate.parse(entry.dateKey) }.getOrNull()?.let { date ->
                dailyMap[date] = entry.minutes
            }
        }
        val today = LocalDate.now()
        if (settings.todayReadingMinutes > (dailyMap[today] ?: 0)) {
            dailyMap[today] = settings.todayReadingMinutes
        }
        val totalMinutes = dailyMap.values.sum()

        ReadingStatsUiState(
            totalItems = total,
            booksCount = books.count { it.category == ContentCategory.BOOK },
            comicsCount = books.count { it.category == ContentCategory.COMIC },
            mangaCount = books.count { it.category == ContentCategory.MANGA },
            completedCount = completed,
            completedThisYear = completedThisYear,
            readingCount = reading,
            unreadCount = unread,
            avgProgressPercent = avgProg,
            avgRating = avgRating,
            ratedCount = rated.size,
            readingStreakDays = settings.readingStreakDays,
            todayReadingMinutes = settings.todayReadingMinutes,
            dailyGoalMinutes = settings.dailyGoalMinutes,
            totalReadingMinutes = totalMinutes,
            dailyMinutesByDate = dailyMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReadingStatsUiState()
    )

    fun updateDailyGoal(minutes: Int) {
        viewModelScope.launch {
            homePreferencesRepository.updateDailyGoalMinutes(minutes)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel()
) {
    val stats by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current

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
                title = { Text(strings.statsTitle) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Racha y meta diaria",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Hoy: ${stats.todayReadingMinutes} / ${stats.dailyGoalMinutes} min",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${stats.readingStreakDays} d",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val goalRatio = (stats.todayReadingMinutes.toFloat() / stats.dailyGoalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
                        SmoothProgressBar(
                            progress = goalRatio,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(10, 20, 30, 60).forEach { mins ->
                                FilterChip(
                                    selected = stats.dailyGoalMinutes == mins,
                                    onClick = { viewModel.updateDailyGoal(mins) },
                                    label = {
                                        Text(
                                            text = "$mins min",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Calendario mensual de lectura (Heatmap) + horas acumuladas y terminados del año
            item {
                MonthlyReadingHeatmapCard(
                    dailyMinutes = stats.dailyMinutesByDate,
                    dailyGoalMinutes = stats.dailyGoalMinutes,
                    totalReadingMinutes = stats.totalReadingMinutes,
                    completedThisYear = stats.completedThisYear
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = strings.total,
                        value = stats.totalItems.toString(),
                        subtitle = strings.navLibrary,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    StatCard(
                        title = strings.completed,
                        value = stats.completedCount.toString(),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = strings.reading,
                        value = stats.readingCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = strings.unread,
                        value = stats.unreadCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.overallProgress,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        SmoothProgressBar(
                            progress = stats.avgProgressPercent / 100f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = "${stats.avgProgressPercent}% de progreso promedio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.byCategory,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        CategoryStatRow(strings.books, stats.booksCount, stats.totalItems)
                        CategoryStatRow(strings.comics, stats.comicsCount, stats.totalItems)
                        CategoryStatRow(strings.manga, stats.mangaCount, stats.totalItems)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = strings.averageRating,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${stats.ratedCount} elementos calificados",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (stats.ratedCount > 0) "%.1f".format(stats.avgRating) else "—",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CategoryStatRow(label: String, count: Int, total: Int) {
    val ratio = if (total > 0) count.toFloat() / total.toFloat() else 0f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "$count",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        SmoothProgressBar(
            progress = ratio,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun MonthlyReadingHeatmapCard(
    dailyMinutes: Map<LocalDate, Int>,
    dailyGoalMinutes: Int,
    totalReadingMinutes: Int,
    completedThisYear: Int
) {
    val today = LocalDate.now()
    val ym = YearMonth.from(today)
    val monthName = ym.month.getDisplayName(TextStyle.FULL, Locale("es", "ES"))
        .replaceFirstChar { it.uppercase() }
    val firstDayOfWeekOffset = ym.atDay(1).dayOfWeek.value - 1 // 0 = Lunes .. 6 = Domingo
    val daysInMonth = ym.lengthOfMonth()
    val totalCells = firstDayOfWeekOffset + daysInMonth
    val rows = (totalCells + 6) / 7
    val goal = dailyGoalMinutes.coerceAtLeast(1)

    val totalTimeLabel = if (totalReadingMinutes >= 60) {
        "${totalReadingMinutes / 60} h ${totalReadingMinutes % 60} min"
    } else {
        "$totalReadingMinutes min"
    }
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Calendario de lectura",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$monthName ${ym.year} · $totalTimeLabel · $completedThisYear terminados",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = if (expanded) "Contraer calendario" else "Desplegar calendario",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Cabecera de días de la semana
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("L", "M", "X", "J", "V", "S", "D").forEach { dayLabel ->
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Celdas del mes
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (row in 0 until rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (col in 0 until 7) {
                                    val cellIndex = row * 7 + col
                                    val dayNum = cellIndex - firstDayOfWeekOffset + 1
                                    if (dayNum in 1..daysInMonth) {
                                        val date = ym.atDay(dayNum)
                                        val mins = dailyMinutes[date] ?: 0
                                        val ratio = mins.toFloat() / goal.toFloat()
                                        val cellColor = when {
                                            mins <= 0 -> MaterialTheme.colorScheme.surfaceContainerHighest
                                            ratio < 0.35f -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                            ratio < 1.0f -> MaterialTheme.colorScheme.primary.copy(alpha = 0.62f)
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                        val isToday = date == today
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(cellColor)
                                                .then(
                                                    if (isToday) {
                                                        Modifier.border(
                                                            width = 1.5.dp,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            shape = RoundedCornerShape(6.dp)
                                                        )
                                                    } else Modifier
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$dayNum",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (ratio >= 0.6f) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    } else {
                                        Spacer(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Leyenda de intensidad
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Menos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                        listOf(
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.62f),
                            MaterialTheme.colorScheme.primary
                        ).forEach { color ->
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(color)
                            )
                        }
                        Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                        Text(
                            text = "Más",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
