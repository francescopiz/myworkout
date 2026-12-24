package com.myworkout.app.ui.history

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myworkout.app.AppContainer
import com.myworkout.app.R
import com.myworkout.app.data.local.entity.WorkoutSessionEntity
import com.myworkout.app.domain.WorkoutMetricsCalculator
import com.myworkout.app.ui.components.ConfirmDialog
import com.myworkout.app.ui.components.DateFormats
import com.myworkout.app.ui.components.TechnicalNoteText
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    container: AppContainer,
    initialExpandedSessionId: Long = -1L,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sessions by container.repository.sessionDao.observeCompletedSessionsWithLogs()
        .collectAsState(initial = emptyList())
    val listState = rememberLazyListState()
    var expandedId by remember { mutableLongStateOf(initialExpandedSessionId) }
    var didScrollToInitial by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<WorkoutSessionEntity?>(null) }

    LaunchedEffect(sessions, initialExpandedSessionId) {
        if (!didScrollToInitial && initialExpandedSessionId > 0L && sessions.isNotEmpty()) {
            val idx = sessions.indexOfFirst { it.session.id == initialExpandedSessionId }
            if (idx >= 0) {
                listState.scrollToItem(idx)
                didScrollToInitial = true
            }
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
                title = { Text("Storico") },
            )
        },
    ) { innerPadding ->
        if (sessions.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Nessuna sessione", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(sessions, key = { it.session.id }) { swl ->
                    val s = swl.session
                    val isExpanded = expandedId == s.id
                    val completedLogs = remember(swl.logs) {
                        swl.logs.filter { it.isCompleted }
                            .sortedWith(compareBy({ it.exerciseSortOrder }, { it.setNumber }))
                    }
                    val grouped = remember(completedLogs) {
                        completedLogs.groupBy { it.exerciseSortOrder }.values.toList()
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedId = if (isExpanded) -1L else s.id },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.splitNameSnapshot, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${DateFormats.formatFullDateTime(s.startedAtEpochMs)} · ${WorkoutMetricsCalculator.formatDurationCompact(s.startedAtEpochMs, s.finishedAtEpochMs)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (s.totalVolumeKg > 0.0) {
                                        Text(
                                            text = "${WorkoutMetricsCalculator.formatKg(s.totalVolumeKg)} kg",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Text(
                                        text = "${completedLogs.size} serie",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    painterResource(if (isExpanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (isExpanded) {
                                Spacer(Modifier.height(8.dp))
                                if (s.sessionNote.isNotBlank()) {
                                    TechnicalNoteText(
                                        note = s.sessionNote,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                                grouped.forEachIndexed { idx, exLogs ->
                                    Text(exLogs.first().exerciseNameSnapshot, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = exLogs.joinToString(" · ") { WorkoutMetricsCalculator.formatCompactSet(it) },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (idx < grouped.lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(vertical = 6.dp),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    IconButton(onClick = { deleteTarget = s }) {
                                        Icon(
                                            painterResource(R.drawable.ic_delete),
                                            contentDescription = "Elimina",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Elimina sessione?",
            message = "${target.splitNameSnapshot} · ${DateFormats.formatShortDay(target.startedAtEpochMs)}",
            confirmLabel = "Elimina",
            isDestructive = true,
            onConfirm = {
                deleteTarget = null
                scope.launch { container.repository.sessionDao.deleteSession(target) }
            },
            onDismiss = { deleteTarget = null },
        )
    }
}
