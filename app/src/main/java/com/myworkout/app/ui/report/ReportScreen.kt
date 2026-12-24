package com.myworkout.app.ui.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myworkout.app.AppContainer
import com.myworkout.app.R
import com.myworkout.app.domain.ConsistencySummary
import com.myworkout.app.domain.ExerciseProgressItem
import com.myworkout.app.domain.QuickReportStats
import com.myworkout.app.domain.ReportCalculator
import com.myworkout.app.domain.ReportSnapshot
import com.myworkout.app.domain.SplitComparison
import com.myworkout.app.domain.WorkoutMetricsCalculator
import com.myworkout.app.ui.components.DateFormats
import com.myworkout.app.ui.components.DeltaChip
import com.myworkout.app.ui.components.TechnicalNoteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

private val EmptyReportSnapshot = ReportSnapshot(
    quickStats = QuickReportStats(0, 0, 0, 0.0, null, null, null, null),
    consistency = ConsistencySummary(List(28) { false }, null, 0),
    sessionVolumeBars = emptyList(),
    weeklyVolumeBars = emptyList(),
    splitComparisons = emptyMap(),
    exerciseProgress = emptyList(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(container: AppContainer) {
    val activePlan by container.repository.planDao.observeActivePlan().collectAsState(initial = null)
    val splitsFlow = remember(activePlan?.id) {
        activePlan?.let { container.repository.planDao.observeSplitsForPlan(it.id) } ?: flowOf(emptyList())
    }
    val splits by splitsFlow.collectAsState(initial = emptyList())
    val sessions by container.repository.sessionDao.observeCompletedSessionsWithLogs()
        .collectAsState(initial = emptyList())
    val completedLogRows by container.repository.sessionDao.observeAllCompletedLogsWithDate()
        .collectAsState(initial = emptyList())
    val exercises by container.repository.exerciseDao.observeAll().collectAsState(initial = emptyList())

    val exerciseById = remember(exercises) { exercises.associateBy { it.id } }
    val muscleById = remember(exercises) { exercises.associate { it.id to it.muscleGroup } }
    val activeSplitIds = remember(splits) { splits.map { it.id }.toSet() }

    val report by produceState(
        initialValue = EmptyReportSnapshot,
        sessions,
        completedLogRows,
        activeSplitIds,
        muscleById,
    ) {
        value = withContext(Dispatchers.Default) {
            ReportCalculator.build(
                sessions = sessions,
                completedLogRows = completedLogRows,
                activeSplitIds = activeSplitIds,
                exerciseMuscleById = muscleById,
            )
        }
    }

    var showWeeklyBars by remember { mutableStateOf(false) }
    var selectedSplitId by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(splits) {
        if (splits.isEmpty()) {
            selectedSplitId = -1L
        } else if (splits.none { it.id == selectedSplitId }) {
            selectedSplitId = splits.first().id
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf<String?>(null) }
    var detailItem by remember { mutableStateOf<ExerciseProgressItem?>(null) }

    val availableMuscles = remember(report.exerciseProgress) {
        report.exerciseProgress.map { it.muscleGroup }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filteredProgress = remember(report.exerciseProgress, searchQuery, selectedMuscle) {
        val q = searchQuery.trim()
        report.exerciseProgress.filter { item ->
            (selectedMuscle == null || item.muscleGroup.equals(selectedMuscle, ignoreCase = true)) &&
                (q.isEmpty() || item.name.contains(q, ignoreCase = true))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "Report",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        // 1. Quick stats (2x2 grid)
        item {
            val stats = report.quickStats
            val sessionLabel = if (stats.targetSplitsCount > 0) {
                "${stats.sessionsThisWeek}/${stats.targetSplitsCount}"
            } else {
                "${stats.sessionsThisWeek}"
            }
            val weekDelta = stats.weekVolumeDeltaKg?.let { WorkoutMetricsCalculator.formatSignedKg(it) }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MiniStatCard(
                        label = "Sett. · Mese",
                        value = "$sessionLabel · ${stats.sessionsThisMonth}",
                        modifier = Modifier.weight(1f),
                    )
                    MiniStatCard(
                        label = "Volume sett.",
                        value = "${WorkoutMetricsCalculator.formatKg(stats.weekVolumeKg)} kg",
                        delta = weekDelta,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MiniStatCard(
                        label = "Durata media",
                        value = stats.avgDurationMin?.let { "$it min" } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    MiniStatCard(
                        label = stats.latestPrName ?: "Ultimo PR",
                        value = stats.latestPrLabel ?: "—",
                        highlight = stats.latestPrLabel != null,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 2. Consistency strip (last 28 days)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Costanza (4 sett.)", style = MaterialTheme.typography.titleSmall)
                        val daysSince = report.consistency.daysSinceLastWorkout
                        Text(
                            text = when (daysSince) {
                                null -> "—"
                                0 -> "oggi"
                                1 -> "1 giorno fa"
                                else -> "$daysSince giorni fa"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    val weeks = report.consistency.activeDaysLast28.chunked(7)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        weeks.forEach { weekDays ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                weekDays.forEach { active ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(
                                                if (active) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceVariant,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Volume bar chart (Sessions vs Weeks)
        if (report.sessionVolumeBars.isNotEmpty() || report.weeklyVolumeBars.any { it.value > 0.0 }) {
            item {
                val points = if (showWeeklyBars) report.weeklyVolumeBars else report.sessionVolumeBars
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Volume", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = !showWeeklyBars,
                                    onClick = { showWeeklyBars = false },
                                    label = { Text("Sessioni") },
                                )
                                FilterChip(
                                    selected = showWeeklyBars,
                                    onClick = { showWeeklyBars = true },
                                    label = { Text("Settimane") },
                                )
                            }
                        }
                        if (points.isNotEmpty()) {
                            MinimalBarChart(points = points)
                        } else {
                            Text(
                                "Dati insufficienti",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // 4. Split comparison (last vs previous)
        if (splits.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Confronto giorno", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(splits, key = { it.id }) { split ->
                            FilterChip(
                                selected = selectedSplitId == split.id,
                                onClick = { selectedSplitId = split.id },
                                label = { Text(split.name) },
                            )
                        }
                    }
                    val cmp = report.splitComparisons[selectedSplitId]
                    if (cmp != null) {
                        SplitComparisonCard(cmp)
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Servono almeno 2 sessioni di questo giorno.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }
        }

        // 5. Exercise progression list
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Progressione esercizi", style = MaterialTheme.typography.titleMedium)
                if (report.exerciseProgress.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cerca") },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (availableMuscles.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedMuscle == null,
                                    onClick = { selectedMuscle = null },
                                    label = { Text("Tutti") },
                                )
                            }
                            items(availableMuscles) { muscle ->
                                FilterChip(
                                    selected = selectedMuscle == muscle,
                                    onClick = { selectedMuscle = if (selectedMuscle == muscle) null else muscle },
                                    label = { Text(muscle) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filteredProgress.isEmpty()) {
            item {
                Text(
                    text = if (report.exerciseProgress.isEmpty()) "Nessun dato registrato" else "Nessun risultato",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        } else {
            items(filteredProgress, key = { it.exerciseId }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { detailItem = item },
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "PR ${item.prLabel} · ${DateFormats.formatShortDate(item.prDateEpochMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (item.points.size >= 2) {
                            MiniSparkline(
                                values = item.points.map { it.metricValue },
                                modifier = Modifier
                                    .width(52.dp)
                                    .height(22.dp),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(item.lastValueLabel, style = MaterialTheme.typography.labelLarge)
                            if (item.deltaLabel != null) {
                                Spacer(Modifier.height(2.dp))
                                DeltaChip(item.deltaLabel)
                            }
                        }
                    }
                }
            }
        }
    }

    detailItem?.let { item ->
        val ex = exerciseById[item.exerciseId]
        ModalBottomSheet(onDismissRequest = { detailItem = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column {
                    Text(item.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        listOf(item.muscleGroup, "PR ${item.prLabel} (${DateFormats.formatShortDate(item.prDateEpochMs)})")
                            .filter(String::isNotBlank)
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (ex != null && ex.technicalNote.isNotBlank()) {
                    TechnicalNoteText(ex.technicalNote)
                }

                MinimalLineChart(
                    values = item.points.map { it.metricValue },
                    minLabel = item.minValueLabel,
                    maxLabel = item.maxValueLabel,
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                item.points.reversed().forEach { pt ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            DateFormats.formatShortDate(pt.dateEpochMs),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(pt.compactSets, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    delta: String? = null,
    highlight: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (delta != null) {
                DeltaChip(delta)
            }
        }
    }
}

@Composable
private fun SplitComparisonCard(cmp: SplitComparison) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${DateFormats.formatShortDate(cmp.lastDateMs)} vs ${DateFormats.formatShortDate(cmp.prevDateMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DeltaChip(WorkoutMetricsCalculator.formatSignedKg(cmp.volumeDeltaKg))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Volume", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${WorkoutMetricsCalculator.formatKg(cmp.lastVolumeKg)} vs ${WorkoutMetricsCalculator.formatKg(cmp.prevVolumeKg)} kg",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Durata", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${cmp.lastDurationMin ?: "—"} vs ${cmp.prevDurationMin ?: "—"} min",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "↑ ${cmp.improved.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "= ${cmp.unchanged.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "↓ ${cmp.regressed.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
