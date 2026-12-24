package com.myworkout.app.ui.catalog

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.myworkout.app.AppContainer
import com.myworkout.app.R
import com.myworkout.app.data.local.entity.ExerciseEntity
import com.myworkout.app.data.local.entity.MetricType
import com.myworkout.app.domain.ExerciseSnapshotSummary
import com.myworkout.app.domain.WorkoutMetricsCalculator
import com.myworkout.app.ui.components.ConfirmDialog
import com.myworkout.app.ui.components.DateFormats
import com.myworkout.app.ui.components.DeltaChip
import com.myworkout.app.ui.components.TechnicalNoteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val exercises by container.repository.exerciseDao.observeAll().collectAsState(initial = emptyList())
    val muscleGroups by container.repository.exerciseDao.observeMuscleGroups().collectAsState(initial = emptyList())
    val completedLogRows by container.repository.sessionDao.observeAllCompletedLogsWithDate()
        .collectAsState(initial = emptyList())

    val summaries by produceState(initialValue = emptyMap<Long, ExerciseSnapshotSummary>(), completedLogRows) {
        value = withContext(Dispatchers.Default) {
            WorkoutMetricsCalculator.computeSummariesByExercise(completedLogRows)
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf<String?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var detailExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ExerciseEntity?>(null) }

    val filtered = remember(exercises, searchQuery, selectedMuscle) {
        val q = searchQuery.trim()
        exercises.filter { ex ->
            (selectedMuscle == null || ex.muscleGroup.equals(selectedMuscle, ignoreCase = true)) &&
                (q.isEmpty() || ex.name.contains(q, ignoreCase = true) || ex.muscleGroup.contains(q, ignoreCase = true))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Indietro")
                    }
                },
                title = { Text("Catalogo & PR") },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingExercise = null
                    showEditDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "Nuovo")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cerca") },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )

            if (muscleGroups.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = selectedMuscle == null,
                            onClick = { selectedMuscle = null },
                            label = { Text("Tutti") },
                        )
                    }
                    items(muscleGroups) { muscle ->
                        FilterChip(
                            selected = selectedMuscle == muscle,
                            onClick = { selectedMuscle = if (selectedMuscle == muscle) null else muscle },
                            label = { Text(muscle) },
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Nessun esercizio", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.id }) { ex ->
                        val summary = summaries[ex.id]
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { detailExercise = ex },
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ex.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = listOf(ex.muscleGroup, ex.metricType.shortLabelIt)
                                            .filter(String::isNotBlank)
                                            .joinToString(" · "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (summary != null) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "PR ${summary.prLabel}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (summary.deltaLabel != null) {
                                            Spacer(Modifier.height(2.dp))
                                            DeltaChip(summary.deltaLabel)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showEditDialog) {
        ExerciseEditDialog(
            initial = editingExercise,
            onDismiss = { showEditDialog = false },
            onSave = { entity ->
                showEditDialog = false
                scope.launch {
                    if (entity.id == 0L) container.repository.exerciseDao.insert(entity)
                    else container.repository.exerciseDao.update(entity)
                }
            },
        )
    }

    detailExercise?.let { ex ->
        val exRows = remember(completedLogRows, ex.id) {
            completedLogRows.filter { it.log.exerciseId == ex.id }
        }
        val summary = summaries[ex.id]
        val bySession = remember(exRows) {
            exRows.groupBy { it.log.sessionId }
                .entries
                .sortedByDescending { it.value.first().sessionStartedAtMs }
                .take(10)
        }

        ModalBottomSheet(onDismissRequest = { detailExercise = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ex.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            listOf(ex.muscleGroup, ex.metricType.labelIt)
                                .filter(String::isNotBlank)
                                .joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            editingExercise = ex
                            detailExercise = null
                            showEditDialog = true
                        },
                    ) { Icon(painterResource(R.drawable.ic_edit), contentDescription = "Modifica") }
                    IconButton(
                        onClick = {
                            deleteTarget = ex
                            detailExercise = null
                        },
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_delete),
                            contentDescription = "Elimina",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                TechnicalNoteText(ex.technicalNote)

                if (summary != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatTile("PR", summary.prLabel, Modifier.weight(1f))
                        StatTile(
                            "Ultimo (${DateFormats.formatShortDate(summary.lastDateEpochMs)})",
                            summary.lastValueLabel,
                            Modifier.weight(1f),
                            summary.deltaLabel,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    bySession.forEach { (_, sRows) ->
                        val date = sRows.first().sessionStartedAtMs
                        val text = sRows.sortedBy { it.log.setNumber }
                            .joinToString(" · ") { WorkoutMetricsCalculator.formatCompactSet(it.log) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                DateFormats.formatShortDate(date),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Elimina esercizio?",
            message = target.name,
            confirmLabel = "Elimina",
            isDestructive = true,
            onConfirm = {
                deleteTarget = null
                scope.launch { container.repository.exerciseDao.delete(target) }
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    delta: String? = null,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                if (delta != null) {
                    Spacer(Modifier.width(6.dp))
                    DeltaChip(delta)
                }
            }
        }
    }
}

@Composable
fun ExerciseEditDialog(
    initial: ExerciseEntity?,
    onDismiss: () -> Unit,
    onSave: (ExerciseEntity) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var muscleGroup by remember { mutableStateOf(initial?.muscleGroup.orEmpty()) }
    var metricType by remember { mutableStateOf(initial?.metricType ?: MetricType.WEIGHT_REPS) }
    var technicalNote by remember { mutableStateOf(initial?.technicalNote.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuovo esercizio" else "Modifica esercizio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = muscleGroup,
                    onValueChange = { muscleGroup = it },
                    label = { Text("Gruppo muscolare") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MetricType.entries) { type ->
                        FilterChip(
                            selected = metricType == type,
                            onClick = { metricType = type },
                            label = { Text(type.shortLabelIt) },
                        )
                    }
                }
                OutlinedTextField(
                    value = technicalNote,
                    onValueChange = { technicalNote = it },
                    label = { Text("Nota tecnica") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        ExerciseEntity(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            muscleGroup = muscleGroup.trim(),
                            metricType = metricType,
                            technicalNote = technicalNote.trim(),
                        ),
                    )
                },
            ) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
