package com.myworkout.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.myworkout.app.AppContainer
import com.myworkout.app.R
import com.myworkout.app.domain.WorkoutMetricsCalculator
import com.myworkout.app.domain.backup.ImportMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val WEIGHT_STEPS = listOf(0.5, 1.0, 1.25, 2.5, 5.0)

@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenSplits: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenCatalog: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val weightStepKg by container.preferences.weightStepKg.collectAsState()

    var pendingImportJson by remember { mutableStateOf<String?>(null) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val payload = container.exportImportManager.exportJson()
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("File non scrivibile")
                }
            }.onSuccess {
                snackbarHostState.showSnackbar("JSON esportato")
            }.onFailure { err ->
                snackbarHostState.showSnackbar("Errore: ${err.message}")
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val csv = container.exportImportManager.exportHistoryCsv()
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("File non scrivibile")
                }
            }.onSuccess {
                snackbarHostState.showSnackbar("CSV esportato")
            }.onFailure { err ->
                snackbarHostState.showSnackbar("Errore: ${err.message}")
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("File non leggibile")
                    container.exportImportManager.decodeAndValidate(raw)
                    raw
                }
            }.onSuccess { pendingImportJson = it }
                .onFailure { err -> snackbarHostState.showSnackbar("Backup non valido: ${err.message}") }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = "Configurazione",
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            item {
                SectionCard(title = "Allenamento") {
                    NavRow(iconRes = R.drawable.ic_edit, label = "Schede", onClick = onOpenSplits)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                    NavRow(iconRes = R.drawable.ic_date_range, label = "Piani", onClick = onOpenPlans)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                    NavRow(iconRes = R.drawable.ic_list, label = "Catalogo esercizi", onClick = onOpenCatalog)
                }
            }

            item {
                SectionCard(title = "Preferenze") {
                    Text("Step carico", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WEIGHT_STEPS) { step ->
                            FilterChip(
                                selected = weightStepKg == step,
                                onClick = { container.preferences.setWeightStepKg(step) },
                                label = { Text("${WorkoutMetricsCalculator.formatKg(step)} kg") },
                            )
                        }
                    }
                }
            }

            item {
                SectionCard(title = "Dati") {
                    Button(
                        onClick = { exportJsonLauncher.launch("myworkout-${LocalDate.now()}.json") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_upload), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Esporta JSON")
                    }
                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_download), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Importa JSON")
                    }
                    OutlinedButton(
                        onClick = { exportCsvLauncher.launch("myworkout-${LocalDate.now()}.csv") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Esporta CSV storico")
                    }
                }
            }
        }
    }

    pendingImportJson?.let { raw ->
        AlertDialog(
            onDismissRequest = { pendingImportJson = null },
            title = { Text("Importa JSON") },
            text = { Text("Unisci aggiunge i dati mancanti. Sostituisci sovrascrive il database.") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingImportJson = null
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    container.exportImportManager.importJson(raw, ImportMode.MERGE)
                                }
                            }.onSuccess { res ->
                                snackbarHostState.showSnackbar(
                                    "Uniti: ${res.plansImported} piani, ${res.exercisesImported} esercizi, ${res.sessionsImported} sessioni",
                                )
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar("Errore: ${err.message}")
                            }
                        }
                    },
                ) { Text("Unisci") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            pendingImportJson = null
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        container.exportImportManager.importJson(raw, ImportMode.REPLACE_ALL)
                                    }
                                }.onSuccess { res ->
                                    snackbarHostState.showSnackbar(
                                        "Ripristinati: ${res.plansImported} piani, ${res.exercisesImported} esercizi, ${res.sessionsImported} sessioni",
                                    )
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar("Errore: ${err.message}")
                                }
                            }
                        },
                    ) { Text("Sostituisci", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { pendingImportJson = null }) { Text("Annulla") }
                }
            },
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun NavRow(iconRes: Int, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
