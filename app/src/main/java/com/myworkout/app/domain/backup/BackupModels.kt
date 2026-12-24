package com.myworkout.app.domain.backup

import com.myworkout.app.data.local.entity.MetricType
import kotlinx.serialization.Serializable

const val BACKUP_SCHEMA_VERSION = 1

@Serializable
data class BackupPayload(
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val plans: List<BackupPlan> = emptyList(),
    val splits: List<BackupSplit> = emptyList(),
    val exercises: List<BackupExercise> = emptyList(),
    val splitExercises: List<BackupSplitExercise> = emptyList(),
    val splitSetOverrides: List<BackupSplitSetOverride> = emptyList(),
    val sessions: List<BackupSession> = emptyList(),
    val setLogs: List<BackupSetLog> = emptyList(),
)

@Serializable
data class BackupPlan(
    val id: Long,
    val name: String,
    val isActive: Boolean,
    val createdAtEpochMs: Long,
    val archivedAtEpochMs: Long? = null,
)

@Serializable
data class BackupSplit(
    val id: Long,
    val planId: Long,
    val name: String,
    val sortOrder: Int,
)

@Serializable
data class BackupExercise(
    val id: Long,
    val name: String,
    val muscleGroup: String,
    val metricType: MetricType,
    val technicalNote: String = "",
)

@Serializable
data class BackupSplitExercise(
    val id: Long,
    val splitId: Long,
    val exerciseId: Long,
    val sortOrder: Int,
    val targetSets: Int,
    val targetRepsText: String,
    val defaultLoadKg: Double = 0.0,
    val defaultDurationSec: Int = 60,
)

@Serializable
data class BackupSplitSetOverride(
    val id: Long,
    val splitExerciseId: Long,
    val setNumber: Int,
    val targetLoadKg: Double? = null,
    val targetRepsText: String? = null,
    val targetDurationSec: Int? = null,
)

@Serializable
data class BackupSession(
    val id: Long,
    val splitId: Long? = null,
    val splitNameSnapshot: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long? = null,
    val sessionNote: String = "",
    val totalVolumeKg: Double = 0.0,
    val isCompleted: Boolean = false,
)

@Serializable
data class BackupSetLog(
    val id: Long,
    val sessionId: Long,
    val exerciseId: Long? = null,
    val exerciseNameSnapshot: String,
    val metricTypeSnapshot: MetricType,
    val exerciseSortOrder: Int,
    val setNumber: Int,
    val targetRepsText: String = "",
    val loadKg: Double = 0.0,
    val reps: Int = 0,
    val durationSec: Int = 0,
    val isCompleted: Boolean = false,
    val note: String = "",
    val completedAtEpochMs: Long? = null,
)

enum class ImportMode {
    REPLACE_ALL,
    MERGE,
}

data class ImportResult(
    val plansImported: Int,
    val splitsImported: Int,
    val exercisesImported: Int,
    val sessionsImported: Int,
)
