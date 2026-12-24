package com.myworkout.app.ui.week

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.myworkout.app.AppContainer
import com.myworkout.app.R
import com.myworkout.app.data.local.entity.WorkoutSplitEntity
import com.myworkout.app.ui.components.EmptyStateCard
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitsManagerScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenSplitEditor: (Long) -> Unit,
    onOpenPlans: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val activePlan by container.repository.planDao.observeActivePlan().collectAsState(initial = null)
    val splitsFlow = remember(activePlan?.id) {
        activePlan?.let { container.repository.planDao.observeSplitsForPlan(it.id) } ?: flowOf(emptyList())
    }
    val splits by splitsFlow.collectAsState(initial = emptyList())
    val allStats by container.repository.splitExerciseDao.observeAllSplitStats().collectAsState(initial = emptyList())
    val statsBySplit = remember(allStats) { allStats.associateBy { it.splitId } }

    var showAddSplitDialog by remember { mutableStateOf(false) }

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
                title = { Text("Schede") },
            )
        },
        floatingActionButton = {
            if (activePlan != null) {
                FloatingActionButton(
                    onClick = { showAddSplitDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = "Nuovo giorno")
                }
            }
        },
    ) { innerPadding ->
        if (activePlan == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                EmptyStateCard(
                    title = "Nessun piano attivo",
                    primaryLabel = "Apri piani",
                    onPrimaryClick = onOpenPlans,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = activePlan!!.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                items(splits, key = { it.id }) { split ->
                    val stats = statsBySplit[split.id]
                    val exCount = stats?.exerciseCount ?: 0
                    val setCount = stats?.setCount ?: 0
                    Surface(
                        onClick = { onOpenSplitEditor(split.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(split.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "$exCount esercizi · $setCount serie",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                painterResource(R.drawable.ic_chevron_right),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddSplitDialog && activePlan != null) {
        var name by remember { mutableStateOf("Giorno ${splits.size + 1}") }
        AlertDialog(
            onDismissRequest = { showAddSplitDialog = false },
            title = { Text("Nuovo giorno") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val planId = activePlan!!.id
                        val nextOrder = (splits.maxOfOrNull { it.sortOrder } ?: -1) + 1
                        scope.launch {
                            val newId = container.repository.planDao.insertSplit(
                                WorkoutSplitEntity(planId = planId, name = name.trim(), sortOrder = nextOrder),
                            )
                            showAddSplitDialog = false
                            onOpenSplitEditor(newId)
                        }
                    },
                ) { Text("Crea") }
            },
            dismissButton = { TextButton(onClick = { showAddSplitDialog = false }) { Text("Annulla") } },
        )
    }
}
