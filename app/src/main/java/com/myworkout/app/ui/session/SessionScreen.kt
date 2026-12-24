package com.myworkout.app.ui.session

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myworkout.app.AppContainer
import com.myworkout.app.R
import com.myworkout.app.data.local.entity.MetricType
import com.myworkout.app.data.local.entity.SessionSetLogEntity
import com.myworkout.app.domain.ExerciseSnapshotSummary
import com.myworkout.app.domain.WorkoutMetricsCalculator
import com.myworkout.app.ui.components.ConfirmDialog
import com.myworkout.app.ui.components.DeltaChip
import com.myworkout.app.ui.components.DoubleStepperDialog
import com.myworkout.app.ui.components.IntStepperDialog
import com.myworkout.app.ui.components.TechnicalNoteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface EditFieldTarget {
    data class Load(val log: SessionSetLogEntity) : EditFieldTarget
    data class Reps(val log: SessionSetLogEntity) : EditFieldTarget
    data class Duration(val log: SessionSetLogEntity) : EditFieldTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionScreen(
    container: AppContainer,
    sessionId: Long,
    onBack: () -> Unit,
    onFinished: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val session by container.repository.sessionDao.observeSessionById(sessionId).collectAsState(initial = null)
    val logs by container.repository.sessionDao.observeLogsForSession(sessionId).collectAsState(initial = emptyList())
    val allExercises by container.repository.exerciseDao.observeAll().collectAsState(initial = emptyList())
    val weightStepKg by container.preferences.weightStepKg.collectAsState()

    val exercisesById = remember(allExercises) { allExercises.associateBy { it.id } }

    // Fetch historical summaries ONCE per distinct exercise set in this session,
    // instead of re-querying & recomputing on every single set check.
    val exerciseIdsKey = remember(logs) {
        logs.mapNotNull { it.exerciseId }.distinct().sorted()
    }
    val summaries by produceState(initialValue = emptyMap<Long, ExerciseSnapshotSummary>(), sessionId, exerciseIdsKey) {
        if (exerciseIdsKey.isEmpty()) {
            value = emptyMap()
        } else {
            value = withContext(Dispatchers.IO) {
                val rows = container.repository.sessionDao.getCompletedLogsForExercises(exerciseIdsKey)
                withContext(Dispatchers.Default) {
                    WorkoutMetricsCalculator.computeSummariesByExercise(rows)
                }
            }
        }
    }

    val groupedExercises = remember(logs) {
        logs.groupBy { it.exerciseSortOrder }
            .toSortedMap()
            .values
            .map { group -> group.sortedBy { it.setNumber } }
    }

    var expandedSortOrder by remember { mutableIntStateOf(-1) }
    var initializedExpand by remember { mutableStateOf(false) }
    LaunchedEffect(groupedExercises) {
        if (!initializedExpand && groupedExercises.isNotEmpty()) {
            val firstIncomplete = groupedExercises.firstOrNull { g -> g.any { !it.isCompleted } }
                ?: groupedExercises.first()
            expandedSortOrder = firstIncomplete.first().exerciseSortOrder
            initializedExpand = true
        }
    }

    var lastEditedSource by remember { mutableStateOf<SessionSetLogEntity?>(null) }
    var editTarget by remember { mutableStateOf<EditFieldTarget?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val completedSets = remember(logs) { logs.count { it.isCompleted } }
    val totalSets = logs.size
    val liveVolume = remember(logs) { WorkoutMetricsCalculator.calculateTotalVolumeKg(logs) }

    fun updateLogAndTrack(updated: SessionSetLogEntity) {
        lastEditedSource = updated
        scope.launch { container.repository.sessionDao.updateLog(updated) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Indietro")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = session?.splitNameSnapshot ?: "Sessione",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$completedSets / $totalSets serie",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showNoteDialog = true }) {
                        Icon(
                            painterResource(R.drawable.ic_note),
                            contentDescription = "Nota",
                            tint = if (session?.sessionNote?.isNotBlank() == true) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(onClick = { showDiscardDialog = true }) {
                        Icon(
                            painterResource(R.drawable.ic_delete),
                            contentDescription = "Elimina sessione",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { showFinishDialog = true }) {
                        Text(
                            text = "Termina",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            if (totalSets > 0) {
                LinearProgressIndicator(
                    progress = { completedSets.toFloat() / totalSets.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (session?.sessionNote?.isNotBlank() == true) {
                    item {
                        TechnicalNoteText(
                            note = session!!.sessionNote,
                            modifier = Modifier
                                .clickable { showNoteDialog = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }

                items(groupedExercises, key = { it.first().exerciseSortOrder }) { setLogs ->
                    val first = setLogs.first()
                    val sortOrder = first.exerciseSortOrder
                    val exercise = first.exerciseId?.let { exercisesById[it] }
                    val summary = first.exerciseId?.let { summaries[it] }
                    val allDone = setLogs.all { it.isCompleted }
                    val isExpanded = expandedSortOrder == sortOrder

                    val propagateCandidate = remember(lastEditedSource, setLogs) {
                        val src = lastEditedSource ?: return@remember null
                        if (src.exerciseSortOrder != sortOrder) return@remember null
                        val targets = setLogs.filter { it.setNumber > src.setNumber && !it.isCompleted }
                        val differs = targets.any {
                            it.loadKg != src.loadKg || it.reps != src.reps || it.durationSec != src.durationSec
                        }
                        if (differs) src to targets.map { it.setNumber } else null
                    }

                    ExpandableExerciseCard(
                        exerciseName = first.exerciseNameSnapshot,
                        metricType = first.metricTypeSnapshot,
                        technicalNote = exercise?.technicalNote.orEmpty(),
                        lastLabel = summary?.lastValueLabel,
                        deltaLabel = summary?.deltaLabel,
                        prLabel = summary?.prLabel,
                        sets = setLogs,
                        weightStepKg = weightStepKg,
                        isExpanded = isExpanded,
                        allDone = allDone,
                        propagateLabel = propagateCandidate?.let { (_, setNums) ->
                            if (setNums.size == 1) "Applica a S${setNums.first()}"
                            else "Applica a S${setNums.first()}–S${setNums.last()}"
                        },
                        onPropagate = {
                            val src = propagateCandidate?.first ?: return@ExpandableExerciseCard
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            lastEditedSource = null
                            scope.launch { container.repository.propagateSetValues(src) }
                        },
                        onToggleExpand = {
                            expandedSortOrder = if (isExpanded) -1 else sortOrder
                            lastEditedSource = null
                        },
                        onToggleSetDone = { log ->
                            val nowCompleted = !log.isCompleted
                            haptic.performHapticFeedback(
                                if (nowCompleted) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
                            )
                            scope.launch {
                                container.repository.sessionDao.updateLog(
                                    log.copy(
                                        isCompleted = nowCompleted,
                                        completedAtEpochMs = if (nowCompleted) System.currentTimeMillis() else null,
                                    ),
                                )
                                if (nowCompleted && setLogs.none { it.id != log.id && !it.isCompleted }) {
                                    lastEditedSource = null
                                    val next = groupedExercises.firstOrNull { g ->
                                        g.first().exerciseSortOrder != sortOrder && g.any { !it.isCompleted }
                                    }
                                    expandedSortOrder = next?.first()?.exerciseSortOrder ?: -1
                                }
                            }
                        },
                        onStepLoad = { log, delta ->
                            val next = (log.loadKg + delta).coerceAtLeast(0.0)
                            if (next != log.loadKg) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                updateLogAndTrack(log.copy(loadKg = next))
                            }
                        },
                        onStepReps = { log, delta ->
                            val next = (log.reps + delta).coerceAtLeast(0)
                            if (next != log.reps) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                updateLogAndTrack(log.copy(reps = next))
                            }
                        },
                        onStepDuration = { log, delta ->
                            val next = (log.durationSec + delta).coerceAtLeast(0)
                            if (next != log.durationSec) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                updateLogAndTrack(log.copy(durationSec = next))
                            }
                        },
                        onEditLoad = { editTarget = EditFieldTarget.Load(it) },
                        onEditReps = { editTarget = EditFieldTarget.Reps(it) },
                        onEditDuration = { editTarget = EditFieldTarget.Duration(it) },
                        onAddSet = {
                            scope.launch {
                                container.repository.addExtraSet(sessionId, sortOrder, setLogs.last())
                            }
                        },
                        onRemoveSet = { log ->
                            if (setLogs.size > 1) {
                                scope.launch { container.repository.sessionDao.deleteLog(log) }
                            }
                        },
                    )
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    when (val target = editTarget) {
        is EditFieldTarget.Load -> DoubleStepperDialog(
            title = "Carico · S${target.log.setNumber}",
            initialValue = target.log.loadKg,
            step = weightStepKg,
            unitSuffix = "kg",
            onConfirm = { value ->
                editTarget = null
                updateLogAndTrack(target.log.copy(loadKg = value))
            },
            onDismiss = { editTarget = null },
        )

        is EditFieldTarget.Reps -> IntStepperDialog(
            title = "Rip · S${target.log.setNumber}",
            initialValue = target.log.reps,
            unitSuffix = "rip",
            onConfirm = { value ->
                editTarget = null
                updateLogAndTrack(target.log.copy(reps = value))
            },
            onDismiss = { editTarget = null },
        )

        is EditFieldTarget.Duration -> IntStepperDialog(
            title = "Tempo · S${target.log.setNumber}",
            initialValue = target.log.durationSec,
            step = 5,
            unitSuffix = "s",
            onConfirm = { value ->
                editTarget = null
                updateLogAndTrack(target.log.copy(durationSec = value))
            },
            onDismiss = { editTarget = null },
        )

        null -> Unit
    }

    if (showNoteDialog && session != null) {
        var noteText by remember(session!!.sessionNote) { mutableStateOf(session!!.sessionNote) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Nota sessione") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNoteDialog = false
                        scope.launch {
                            container.repository.sessionDao.updateSession(session!!.copy(sessionNote = noteText.trim()))
                        }
                    },
                ) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("Annulla") } },
        )
    }

    if (showFinishDialog && session != null) {
        val elapsedMs = (System.currentTimeMillis() - session!!.startedAtEpochMs).coerceAtLeast(0L)
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("Termina sessione") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Serie: $completedSets / $totalSets")
                    Text("Durata: ${WorkoutMetricsCalculator.formatDuration(elapsedMs)}")
                    if (liveVolume > 0.0) {
                        Text(
                            "Volume: ${WorkoutMetricsCalculator.formatKg(liveVolume)} kg",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFinishDialog = false
                        scope.launch {
                            container.repository.completeSession(sessionId)
                            onFinished()
                        }
                    },
                ) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { showFinishDialog = false }) { Text("Continua") } },
        )
    }

    if (showDiscardDialog) {
        ConfirmDialog(
            title = "Elimina sessione?",
            message = "Le serie di questa sessione andranno perse.",
            confirmLabel = "Elimina",
            isDestructive = true,
            onConfirm = {
                showDiscardDialog = false
                scope.launch {
                    container.repository.discardSession(sessionId)
                    onFinished()
                }
            },
            onDismiss = { showDiscardDialog = false },
        )
    }
}

@Composable
private fun ExpandableExerciseCard(
    exerciseName: String,
    metricType: MetricType,
    technicalNote: String,
    lastLabel: String?,
    deltaLabel: String?,
    prLabel: String?,
    sets: List<SessionSetLogEntity>,
    weightStepKg: Double,
    isExpanded: Boolean,
    allDone: Boolean,
    propagateLabel: String?,
    onPropagate: () -> Unit,
    onToggleExpand: () -> Unit,
    onToggleSetDone: (SessionSetLogEntity) -> Unit,
    onStepLoad: (SessionSetLogEntity, Double) -> Unit,
    onStepReps: (SessionSetLogEntity, Int) -> Unit,
    onStepDuration: (SessionSetLogEntity, Int) -> Unit,
    onEditLoad: (SessionSetLogEntity) -> Unit,
    onEditReps: (SessionSetLogEntity) -> Unit,
    onEditDuration: (SessionSetLogEntity) -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: (SessionSetLogEntity) -> Unit,
) {
    val doneCount = sets.count { it.isCompleted }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = when {
                allDone -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                isExpanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (allDone) {
                    Icon(
                        painterResource(R.drawable.ic_check_circle),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exerciseName,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (allDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "$doneCount/${sets.size}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (lastLabel != null) {
                            Text(
                                text = lastLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (deltaLabel != null) DeltaChip(deltaLabel)
                    }
                }
                Icon(
                    painterResource(if (isExpanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (isExpanded) {
                if (technicalNote.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    TechnicalNoteText(technicalNote)
                }

                if (prLabel != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "PR $prLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(8.dp))
                sets.forEachIndexed { idx, log ->
                    SetRow(
                        log = log,
                        metricType = metricType,
                        weightStepKg = weightStepKg,
                        canRemove = sets.size > 1 && !log.isCompleted,
                        onToggleDone = { onToggleSetDone(log) },
                        onStepLoad = { delta -> onStepLoad(log, delta) },
                        onStepReps = { delta -> onStepReps(log, delta) },
                        onStepDuration = { delta -> onStepDuration(log, delta) },
                        onEditLoad = { onEditLoad(log) },
                        onEditReps = { onEditReps(log) },
                        onEditDuration = { onEditDuration(log) },
                        onRemove = { onRemoveSet(log) },
                    )
                    if (idx < sets.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = onAddSet,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Serie")
                    }

                    if (propagateLabel != null) {
                        Surface(
                            onClick = onPropagate,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = propagateLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetRow(
    log: SessionSetLogEntity,
    metricType: MetricType,
    weightStepKg: Double,
    canRemove: Boolean,
    onToggleDone: () -> Unit,
    onStepLoad: (Double) -> Unit,
    onStepReps: (Int) -> Unit,
    onStepDuration: (Int) -> Unit,
    onEditLoad: () -> Unit,
    onEditReps: () -> Unit,
    onEditDuration: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (log.isCompleted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = log.setNumber.toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (log.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        when (metricType) {
            MetricType.TIME_ISOMETRIC -> InlineStepperChip(
                label = "${log.durationSec}s",
                subLabel = log.targetRepsText.ifBlank { "tempo" },
                isDone = log.isCompleted,
                onDecrement = { onStepDuration(-5) },
                onIncrement = { onStepDuration(5) },
                onValueClick = onEditDuration,
                modifier = Modifier.weight(1f),
            )

            MetricType.BODYWEIGHT_REPS -> {
                InlineStepperChip(
                    label = if (log.loadKg > 0.0) "+${WorkoutMetricsCalculator.formatKg(log.loadKg)}" else "CL",
                    subLabel = "kg",
                    isDone = log.isCompleted,
                    onDecrement = { onStepLoad(-weightStepKg) },
                    onIncrement = { onStepLoad(weightStepKg) },
                    onValueClick = onEditLoad,
                    modifier = Modifier.weight(1.15f),
                )
                InlineStepperChip(
                    label = "${log.reps}",
                    subLabel = log.targetRepsText.ifBlank { "rip" },
                    isDone = log.isCompleted,
                    onDecrement = { onStepReps(-1) },
                    onIncrement = { onStepReps(1) },
                    onValueClick = onEditReps,
                    modifier = Modifier.weight(1f),
                )
            }

            MetricType.WEIGHT_REPS,
            MetricType.SINGLE_VARIABLE,
            -> {
                InlineStepperChip(
                    label = WorkoutMetricsCalculator.formatKg(log.loadKg),
                    subLabel = "kg",
                    isDone = log.isCompleted,
                    onDecrement = { onStepLoad(-weightStepKg) },
                    onIncrement = { onStepLoad(weightStepKg) },
                    onValueClick = onEditLoad,
                    modifier = Modifier.weight(1.15f),
                )
                InlineStepperChip(
                    label = "${log.reps}",
                    subLabel = log.targetRepsText.ifBlank { "rip" },
                    isDone = log.isCompleted,
                    onDecrement = { onStepReps(-1) },
                    onIncrement = { onStepReps(1) },
                    onValueClick = onEditReps,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (canRemove) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = "Rimuovi",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    if (log.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                )
                .clickable(onClick = onToggleDone),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = if (log.isCompleted) "Annulla" else "Conferma",
                tint = if (log.isCompleted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun InlineStepperChip(
    label: String,
    subLabel: String,
    isDone: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onValueClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (isDone) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 30.dp, height = 46.dp)
                    .clickable(onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_remove),
                    contentDescription = "Diminuisci",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clickable(onClick = onValueClick),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(width = 30.dp, height = 46.dp)
                    .clickable(onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = "Aumenta",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
