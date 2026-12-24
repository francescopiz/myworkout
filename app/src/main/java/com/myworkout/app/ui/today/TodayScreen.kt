package com.myworkout.app.ui.today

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.myworkout.app.AppContainer
import com.myworkout.app.R
import com.myworkout.app.data.local.entity.MetricType
import com.myworkout.app.data.local.entity.WorkoutSplitEntity
import com.myworkout.app.data.local.model.SplitExerciseWithDetails
import com.myworkout.app.domain.ExerciseSnapshotSummary
import com.myworkout.app.domain.NextSplitSelector
import com.myworkout.app.domain.WorkoutMetricsCalculator
import com.myworkout.app.ui.components.DateFormats
import com.myworkout.app.ui.components.DeltaChip
import com.myworkout.app.ui.components.EmptyStateCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TodayScreen(
    container: AppContainer,
    onStartSession: (Long) -> Unit,
    onResumeSession: (Long) -> Unit,
    onOpenPlans: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val activePlan by container.repository.planDao.observeActivePlan().collectAsState(initial = null)
    val openSession by container.repository.sessionDao.observeOpenSession().collectAsState(initial = null)
    val recentSessions by container.repository.sessionDao.observeRecentCompletedSessionsWithLogs(limit = 4)
        .collectAsState(initial = emptyList())
    val completedLogRows by container.repository.sessionDao.observeAllCompletedLogsWithDate()
        .collectAsState(initial = emptyList())

    val activePlanId = activePlan?.id
    val splitsFlow = remember(activePlanId) {
        activePlanId?.let { container.repository.planDao.observeSplitsForPlan(it) } ?: flowOf(emptyList())
    }
    val splits by splitsFlow.collectAsState(initial = emptyList())

    val planExercisesFlow = remember(activePlanId) {
        activePlanId?.let { container.repository.splitExerciseDao.observeSplitExercisesForPlan(it) } ?: flowOf(emptyList())
    }
    val planSplitExercises by planExercisesFlow.collectAsState(initial = emptyList())

    var weekStartMs by remember { mutableLongStateOf(DateFormats.startOfCurrentWeekEpochMs()) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        val currentWeekStart = DateFormats.startOfCurrentWeekEpochMs()
        if (currentWeekStart != weekStartMs) weekStartMs = currentWeekStart
    }
    val weekSessionsFlow = remember(weekStartMs) {
        container.repository.sessionDao.observeCompletedSessionsSince(weekStartMs)
    }
    val sessionsThisWeek by weekSessionsFlow.collectAsState(initial = emptyList())

    val splitIds = remember(splits) { splits.map { it.id }.ifEmpty { listOf(-1L) } }
    val lastCompletedFlow = remember(splitIds) {
        container.repository.sessionDao.observeLastCompletedSessionForSplits(splitIds)
    }
    val lastCompleted by lastCompletedFlow.collectAsState(initial = null)

    val suggestedSplit = remember(splits, lastCompleted?.splitId) {
        NextSplitSelector.selectNextSplit(splits, lastCompleted?.splitId)
    }

    val exercisesBySplit = remember(planSplitExercises) {
        planSplitExercises
            .groupBy { it.splitExercise.splitId }
            .mapValues { (_, list) -> list.sortedBy { it.splitExercise.sortOrder } }
    }

    val summaries by produceState(initialValue = emptyMap<Long, ExerciseSnapshotSummary>(), completedLogRows) {
        value = withContext(Dispatchers.Default) {
            WorkoutMetricsCalculator.computeSummariesByExercise(completedLogRows)
        }
    }

    val doneDateBySplit = remember(sessionsThisWeek) {
        sessionsThisWeek
            .filter { it.splitId != null }
            .groupBy { it.splitId!! }
            .mapValues { (_, list) -> list.maxOf { it.startedAtEpochMs } }
    }
    val weekDoneCount = remember(splits, doneDateBySplit) {
        splits.count { it.id in doneDateBySplit }
    }

    val pagerState = rememberPagerState(pageCount = { splits.size })
    var didInitPage by remember(activePlanId) { mutableStateOf(false) }

    LaunchedEffect(splits, suggestedSplit?.id) {
        if (!didInitPage && splits.isNotEmpty()) {
            val targetIdx = splits.indexOfFirst { it.id == suggestedSplit?.id }.coerceAtLeast(0)
            pagerState.scrollToPage(targetIdx)
            didInitPage = true
        }
    }

    val selectedSplit = splits.getOrNull(pagerState.currentPage)
    val selectedExercises = selectedSplit?.let { exercisesBySplit[it.id] }.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "MyWorkout",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    if (splits.isNotEmpty()) {
                        Text(
                            text = "$weekDoneCount/${splits.size}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (weekDoneCount == splits.size) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
            }

            if (openSession != null) {
                val active = openSession!!
                item {
                    Surface(
                        onClick = { onResumeSession(active.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "In corso",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = active.splitNameSnapshot,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Text(
                                text = "Riprendi",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (activePlan == null) {
                item {
                    EmptyStateCard(
                        title = "Nessun piano attivo",
                        primaryLabel = "Crea piano",
                        onPrimaryClick = onOpenPlans,
                        secondaryLabel = "Importa JSON",
                        onSecondaryClick = onOpenSettings,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            } else if (splits.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Nessun giorno",
                        primaryLabel = "Gestisci piani",
                        onPrimaryClick = onOpenPlans,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            pageSpacing = 12.dp,
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth(),
                        ) { page ->
                            val split = splits[page]
                            SplitPreviewCard(
                                split = split,
                                exercises = exercisesBySplit[split.id].orEmpty(),
                                summaries = summaries,
                                doneDateEpochMs = doneDateBySplit[split.id],
                            )
                        }

                        if (splits.size > 1) {
                            PagerDotsIndicator(
                                count = splits.size,
                                currentPage = pagerState.currentPage,
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            )
                        }
                    }
                }
            }

            if (recentSessions.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Ultime sessioni", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { onOpenHistory(-1L) }) { Text("Storico") }
                    }
                }

                items(recentSessions, key = { it.session.id }) { swl ->
                    val s = swl.session
                    val doneCount = swl.logs.count { it.isCompleted }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable { onOpenHistory(s.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.splitNameSnapshot, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${DateFormats.formatShortDay(s.startedAtEpochMs)} · ${WorkoutMetricsCalculator.formatDurationCompact(s.startedAtEpochMs, s.finishedAtEpochMs)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = if (s.totalVolumeKg > 0.0) {
                                    "${WorkoutMetricsCalculator.formatKg(s.totalVolumeKg)} kg"
                                } else {
                                    "$doneCount serie"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                painterResource(R.drawable.ic_chevron_right),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        if (activePlan != null && selectedSplit != null && (openSession != null || selectedExercises.isNotEmpty())) {
            Button(
                onClick = {
                    if (openSession != null) {
                        onResumeSession(openSession!!.id)
                    } else {
                        scope.launch {
                            onStartSession(container.repository.startSession(selectedSplit.id))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(painterResource(R.drawable.ic_play), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (openSession != null) "Riprendi ${openSession!!.splitNameSnapshot}" else "Avvia ${selectedSplit.name}",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun SplitPreviewCard(
    split: WorkoutSplitEntity,
    exercises: List<SplitExerciseWithDetails>,
    summaries: Map<Long, ExerciseSnapshotSummary>,
    doneDateEpochMs: Long?,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (doneDateEpochMs != null) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = split.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (doneDateEpochMs != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painterResource(R.drawable.ic_check_circle),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = DateFormats.formatShortDate(doneDateEpochMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (exercises.isEmpty()) {
                Text(
                    text = "Nessun esercizio",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                exercises.forEachIndexed { idx, item ->
                    val ex = item.exercise
                    val se = item.splitExercise
                    val summary = summaries[ex.id]
                    val targetLabel = if (ex.metricType == MetricType.TIME_ISOMETRIC) {
                        "${se.targetSets} × ${se.defaultDurationSec}s"
                    } else {
                        "${se.targetSets} × ${se.targetRepsText}"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ex.name,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = targetLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (summary != null) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = summary.lastValueLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                if (summary.deltaLabel != null) {
                                    Spacer(Modifier.height(2.dp))
                                    DeltaChip(summary.deltaLabel)
                                }
                            }
                        }
                    }
                    if (idx < exercises.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            thickness = 0.5.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PagerDotsIndicator(
    count: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { idx ->
            val active = idx == currentPage
            Box(
                modifier = Modifier
                    .size(width = if (active) 18.dp else 6.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                    ),
            )
        }
    }
}
