package com.myworkout.app.ui.week

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.myworkout.app.AppContainer
import com.myworkout.app.R
import com.myworkout.app.data.local.entity.MetricType
import com.myworkout.app.data.local.entity.SplitExerciseEntity
import com.myworkout.app.data.local.entity.SplitSetOverrideEntity
import com.myworkout.app.data.local.model.SplitExerciseWithDetails
import com.myworkout.app.domain.WorkoutMetricsCalculator
import com.myworkout.app.ui.catalog.ExerciseEditDialog
import com.myworkout.app.ui.components.ConfirmDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitEditorScreen(
    container: AppContainer,
    splitId: Long,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val split by container.repository.planDao.observeSplitById(splitId).collectAsState(initial = null)
    val items by container.repository.splitExerciseDao
        .observeSplitExercisesWithDetails(splitId)
        .collectAsState(initial = emptyList())
    val catalog by container.repository.exerciseDao.observeAll().collectAsState(initial = emptyList())

    var showPickerSheet by remember { mutableStateOf(false) }
    var showCreateExerciseDialog by remember { mutableStateOf(false) }
    var editingSplitExercise by remember { mutableStateOf<SplitExerciseWithDetails?>(null) }
    var showRenameSplitDialog by remember { mutableStateOf(false) }
    var showDeleteSplitDialog by remember { mutableStateOf(false) }

    val orderedItems = remember(items) { items.sortedBy { it.splitExercise.sortOrder } }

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
                title = { Text(split?.name ?: "Scheda") },
                actions = {
                    IconButton(onClick = { showRenameSplitDialog = true }) {
                        Icon(painterResource(R.drawable.ic_edit), contentDescription = "Rinomina")
                    }
                    IconButton(onClick = { showDeleteSplitDialog = true }) {
                        Icon(
                            painterResource(R.drawable.ic_delete),
                            contentDescription = "Elimina",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showPickerSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "Aggiungi")
            }
        },
    ) { innerPadding ->
        if (orderedItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Scheda vuota", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(orderedItems, key = { _, it -> it.splitExercise.id }) { idx, item ->
                    val se = item.splitExercise
                    val ex = item.exercise
                    val targetLine = when (ex.metricType) {
                        MetricType.TIME_ISOMETRIC -> "${se.targetSets} × ${se.defaultDurationSec}s"
                        MetricType.BODYWEIGHT_REPS -> "${se.targetSets} × ${se.targetRepsText} CL"
                        else -> {
                            val load = if (se.defaultLoadKg > 0) " · ${WorkoutMetricsCalculator.formatKg(se.defaultLoadKg)} kg" else ""
                            "${se.targetSets} × ${se.targetRepsText}$load"
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingSplitExercise = item },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = targetLine,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (item.overrides.isNotEmpty()) {
                                    val ovText = item.overrides.sortedBy { it.setNumber }.joinToString(" · ") { ov ->
                                        val parts = listOfNotNull(
                                            ov.targetLoadKg?.let { "${WorkoutMetricsCalculator.formatKg(it)}kg" },
                                            ov.targetRepsText,
                                            ov.targetDurationSec?.let { "${it}s" },
                                        )
                                        "S${ov.setNumber} ${parts.joinToString("×")}"
                                    }
                                    Text(
                                        text = ovText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            IconButton(
                                enabled = idx > 0,
                                onClick = {
                                    scope.launch {
                                        container.repository.splitExerciseDao.moveSplitExercise(splitId, se.id, -1)
                                    }
                                },
                                modifier = Modifier.size(32.dp),
                            ) { Icon(painterResource(R.drawable.ic_arrow_up), contentDescription = "Su") }
                            IconButton(
                                enabled = idx < orderedItems.lastIndex,
                                onClick = {
                                    scope.launch {
                                        container.repository.splitExerciseDao.moveSplitExercise(splitId, se.id, 1)
                                    }
                                },
                                modifier = Modifier.size(32.dp),
                            ) { Icon(painterResource(R.drawable.ic_arrow_down), contentDescription = "Giù") }
                            IconButton(
                                onClick = { scope.launch { container.repository.splitExerciseDao.delete(se) } },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_delete),
                                    contentDescription = "Rimuovi",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showPickerSheet) {
        var search by remember { mutableStateOf("") }
        val filtered = remember(catalog, search) {
            val q = search.trim()
            if (q.isEmpty()) catalog
            else catalog.filter {
                it.name.contains(q, ignoreCase = true) || it.muscleGroup.contains(q, ignoreCase = true)
            }
        }
        ModalBottomSheet(onDismissRequest = { showPickerSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Aggiungi esercizio", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cerca") },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        showPickerSheet = false
                        showCreateExerciseDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Nuovo esercizio")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyColumn(modifier = Modifier.height(280.dp)) {
                    items(filtered, key = { it.id }) { ex ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showPickerSheet = false
                                    scope.launch {
                                        val nextOrder = container.repository.splitExerciseDao.nextSortOrder(splitId)
                                        container.repository.splitExerciseDao.insert(
                                            SplitExerciseEntity(
                                                splitId = splitId,
                                                exerciseId = ex.id,
                                                sortOrder = nextOrder,
                                                targetSets = if (ex.metricType == MetricType.SINGLE_VARIABLE) 1 else 3,
                                                targetRepsText = if (ex.metricType == MetricType.TIME_ISOMETRIC) "60s" else "8/10",
                                                defaultLoadKg = 0.0,
                                                defaultDurationSec = 60,
                                            ),
                                        )
                                    }
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    listOf(ex.muscleGroup, ex.metricType.shortLabelIt)
                                        .filter(String::isNotBlank)
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                    }
                }
            }
        }
    }

    if (showCreateExerciseDialog) {
        ExerciseEditDialog(
            initial = null,
            onDismiss = { showCreateExerciseDialog = false },
            onSave = { ex ->
                showCreateExerciseDialog = false
                scope.launch {
                    val exId = container.repository.exerciseDao.insert(ex)
                    val nextOrder = container.repository.splitExerciseDao.nextSortOrder(splitId)
                    container.repository.splitExerciseDao.insert(
                        SplitExerciseEntity(
                            splitId = splitId,
                            exerciseId = exId,
                            sortOrder = nextOrder,
                            targetSets = if (ex.metricType == MetricType.SINGLE_VARIABLE) 1 else 3,
                            targetRepsText = if (ex.metricType == MetricType.TIME_ISOMETRIC) "60s" else "8/10",
                            defaultLoadKg = 0.0,
                            defaultDurationSec = 60,
                        ),
                    )
                }
            },
        )
    }

    editingSplitExercise?.let { target ->
        SplitExerciseConfigDialog(
            item = target,
            onDismiss = { editingSplitExercise = null },
            onSave = { updatedSe, updatedOverrides ->
                editingSplitExercise = null
                scope.launch {
                    container.repository.splitExerciseDao.update(updatedSe)
                    container.repository.splitExerciseDao.replaceOverrides(updatedSe.id, updatedOverrides)
                }
            },
        )
    }

    if (showRenameSplitDialog && split != null) {
        var name by remember(split!!.name) { mutableStateOf(split!!.name) }
        AlertDialog(
            onDismissRequest = { showRenameSplitDialog = false },
            title = { Text("Rinomina") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        showRenameSplitDialog = false
                        scope.launch { container.repository.planDao.updateSplit(split!!.copy(name = name.trim())) }
                    },
                ) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { showRenameSplitDialog = false }) { Text("Annulla") } },
        )
    }

    if (showDeleteSplitDialog && split != null) {
        ConfirmDialog(
            title = "Elimina ${split!!.name}?",
            message = "Lo storico resta salvato.",
            confirmLabel = "Elimina",
            isDestructive = true,
            onConfirm = {
                showDeleteSplitDialog = false
                scope.launch {
                    container.repository.planDao.deleteSplit(split!!)
                    onBack()
                }
            },
            onDismiss = { showDeleteSplitDialog = false },
        )
    }
}

private data class OverrideRowState(
    val setNumberText: String,
    val loadKgText: String,
    val repsText: String,
    val durationSecText: String,
)

@Composable
private fun SplitExerciseConfigDialog(
    item: SplitExerciseWithDetails,
    onDismiss: () -> Unit,
    onSave: (SplitExerciseEntity, List<SplitSetOverrideEntity>) -> Unit,
) {
    val se = item.splitExercise
    val ex = item.exercise

    var setsText by remember { mutableStateOf(se.targetSets.toString()) }
    var repsText by remember { mutableStateOf(se.targetRepsText) }
    var loadText by remember { mutableStateOf(WorkoutMetricsCalculator.formatKg(se.defaultLoadKg)) }
    var durationText by remember { mutableStateOf(se.defaultDurationSec.toString()) }

    val overrideRows = remember {
        mutableStateListOf<OverrideRowState>().apply {
            item.overrides.sortedBy { it.setNumber }.forEach { ov ->
                add(
                    OverrideRowState(
                        setNumberText = ov.setNumber.toString(),
                        loadKgText = ov.targetLoadKg?.let { WorkoutMetricsCalculator.formatKg(it) }.orEmpty(),
                        repsText = ov.targetRepsText.orEmpty(),
                        durationSecText = ov.targetDurationSec?.toString().orEmpty(),
                    ),
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ex.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = setsText,
                        onValueChange = { setsText = it.filter(Char::isDigit) },
                        label = { Text("Serie") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    if (ex.metricType == MetricType.TIME_ISOMETRIC) {
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it.filter(Char::isDigit) },
                            label = { Text("Sec") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        OutlinedTextField(
                            value = repsText,
                            onValueChange = { repsText = it },
                            label = { Text("Rip") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (ex.metricType != MetricType.TIME_ISOMETRIC) {
                    OutlinedTextField(
                        value = loadText,
                        onValueChange = { loadText = it },
                        label = { Text("Carico (kg)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Override serie", style = MaterialTheme.typography.titleSmall)
                    TextButton(
                        onClick = {
                            val used = overrideRows.mapNotNull { it.setNumberText.toIntOrNull() }.toSet()
                            var nextSet = 1
                            while (nextSet in used) nextSet++
                            overrideRows.add(OverrideRowState(nextSet.toString(), "", "", ""))
                        },
                    ) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Serie")
                    }
                }
                overrideRows.forEachIndexed { idx, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = row.setNumberText,
                            onValueChange = { overrideRows[idx] = row.copy(setNumberText = it.filter(Char::isDigit)) },
                            label = { Text("S#") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(58.dp),
                        )
                        if (ex.metricType == MetricType.TIME_ISOMETRIC) {
                            OutlinedTextField(
                                value = row.durationSecText,
                                onValueChange = { overrideRows[idx] = row.copy(durationSecText = it.filter(Char::isDigit)) },
                                label = { Text("s") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            OutlinedTextField(
                                value = row.loadKgText,
                                onValueChange = { overrideRows[idx] = row.copy(loadKgText = it) },
                                label = { Text("kg") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = row.repsText,
                                onValueChange = { overrideRows[idx] = row.copy(repsText = it) },
                                label = { Text("rip") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        IconButton(onClick = { overrideRows.removeAt(idx) }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                painterResource(R.drawable.ic_delete),
                                contentDescription = "Rimuovi",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updatedSe = se.copy(
                        targetSets = setsText.toIntOrNull()?.coerceIn(1, 20) ?: se.targetSets,
                        targetRepsText = repsText.trim().ifBlank { "8/10" },
                        defaultLoadKg = loadText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        defaultDurationSec = durationText.toIntOrNull()?.coerceAtLeast(1) ?: 60,
                    )
                    val overrides = overrideRows
                        .mapNotNull { row ->
                            val setNum = row.setNumberText.toIntOrNull()?.takeIf { it >= 1 } ?: return@mapNotNull null
                            val load = row.loadKgText.replace(',', '.').toDoubleOrNull()
                            val reps = row.repsText.trim().takeIf(String::isNotEmpty)
                            val dur = row.durationSecText.toIntOrNull()
                            if (load == null && reps == null && dur == null) null
                            else SplitSetOverrideEntity(
                                splitExerciseId = se.id,
                                setNumber = setNum,
                                targetLoadKg = load,
                                targetRepsText = reps,
                                targetDurationSec = dur,
                            )
                        }
                        .distinctBy { it.setNumber }
                    onSave(updatedSe, overrides)
                },
            ) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
