package com.myworkout.app.ui.plans

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.myworkout.app.AppContainer
import com.myworkout.app.R
import com.myworkout.app.data.local.entity.WorkoutPlanEntity
import com.myworkout.app.ui.components.ConfirmDialog
import com.myworkout.app.ui.components.DateFormats
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val plans by container.repository.planDao.observeAllPlans().collectAsState(initial = emptyList())
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<WorkoutPlanEntity?>(null) }
    var archiveTarget by remember { mutableStateOf<WorkoutPlanEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<WorkoutPlanEntity?>(null) }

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
                title = { Text("Piani") },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "Nuovo piano")
            }
        },
    ) { innerPadding ->
        if (plans.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Nessun piano", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(14.dp))
                Button(onClick = { showCreateDialog = true }) { Text("Crea piano") }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(plans, key = { it.id }) { plan ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (plan.isActive) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(plan.name, style = MaterialTheme.typography.titleMedium)
                                        if (plan.isActive) {
                                            Spacer(Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    "Attivo",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        DateFormats.formatShortDate(plan.createdAtEpochMs),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { renameTarget = plan }) {
                                    Icon(
                                        painterResource(R.drawable.ic_edit),
                                        contentDescription = "Rinomina",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { deleteTarget = plan }) {
                                    Icon(
                                        painterResource(R.drawable.ic_delete),
                                        contentDescription = "Elimina",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }

                            if (!plan.isActive) {
                                Button(
                                    onClick = { scope.launch { container.repository.planDao.setActivePlan(plan.id) } },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                ) { Text("Attiva") }
                            } else {
                                OutlinedButton(
                                    onClick = { archiveTarget = plan },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                ) { Text("Archivia") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var planName by remember { mutableStateOf("Scheda ${plans.size + 1}") }
        var splitCsv by remember { mutableStateOf("Giorno 1, Giorno 2, Giorno 3") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Nuovo piano") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = planName,
                        onValueChange = { planName = it },
                        label = { Text("Nome") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = splitCsv,
                        onValueChange = { splitCsv = it },
                        label = { Text("Giorni (virgola)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = planName.isNotBlank(),
                    onClick = {
                        val splitNames = splitCsv.split(",")
                            .map(String::trim)
                            .filter(String::isNotEmpty)
                            .ifEmpty { listOf("Giorno 1", "Giorno 2", "Giorno 3") }
                        scope.launch {
                            container.repository.planDao.createPlanWithDefaultSplits(
                                name = planName,
                                splitNames = splitNames,
                                makeActive = true,
                            )
                            showCreateDialog = false
                            onBack()
                        }
                    },
                ) { Text("Crea") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Annulla") } },
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rinomina piano") },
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
                        renameTarget = null
                        scope.launch {
                            container.repository.planDao.updatePlan(target.copy(name = name.trim()))
                        }
                    },
                ) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Annulla") } },
        )
    }

    archiveTarget?.let { target ->
        ConfirmDialog(
            title = "Archivia piano attivo?",
            message = "Resterai senza un piano attivo finché non ne attivi un altro.",
            confirmLabel = "Archivia",
            onConfirm = {
                archiveTarget = null
                scope.launch {
                    container.repository.planDao.archivePlanById(
                        target.id,
                        System.currentTimeMillis(),
                    )
                }
            },
            onDismiss = { archiveTarget = null },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Elimina piano?",
            message = target.name,
            confirmLabel = "Elimina",
            isDestructive = true,
            onConfirm = {
                deleteTarget = null
                scope.launch { container.repository.planDao.deletePlan(target) }
            },
            onDismiss = { deleteTarget = null },
        )
    }
}
