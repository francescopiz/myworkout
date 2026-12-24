package com.myworkout.app.domain.backup

import androidx.room.withTransaction
import com.myworkout.app.data.local.AppDatabase
import com.myworkout.app.data.local.entity.ExerciseEntity
import com.myworkout.app.data.local.entity.SessionSetLogEntity
import com.myworkout.app.data.local.entity.SplitExerciseEntity
import com.myworkout.app.data.local.entity.SplitSetOverrideEntity
import com.myworkout.app.data.local.entity.WorkoutPlanEntity
import com.myworkout.app.data.local.entity.WorkoutSessionEntity
import com.myworkout.app.data.local.entity.WorkoutSplitEntity
import com.myworkout.app.domain.WorkoutMetricsCalculator
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class ExportImportManager(private val db: AppDatabase) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJson(nowMs: Long = System.currentTimeMillis()): String {
        val planDao = db.workoutPlanDao()
        val exerciseDao = db.exerciseDao()
        val splitExerciseDao = db.splitExerciseDao()
        val sessionDao = db.workoutSessionDao()

        val payload = BackupPayload(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            exportedAtEpochMs = nowMs,
            plans = planDao.getAllPlans().map {
                BackupPlan(it.id, it.name, it.isActive, it.createdAtEpochMs, it.archivedAtEpochMs)
            },
            splits = planDao.getAllSplits().map {
                BackupSplit(it.id, it.planId, it.name, it.sortOrder)
            },
            exercises = exerciseDao.getAll().map {
                BackupExercise(it.id, it.name, it.muscleGroup, it.metricType, it.technicalNote)
            },
            splitExercises = splitExerciseDao.getAllSplitExercises().map {
                BackupSplitExercise(
                    it.id, it.splitId, it.exerciseId, it.sortOrder,
                    it.targetSets, it.targetRepsText, it.defaultLoadKg,
                    it.defaultDurationSec,
                )
            },
            splitSetOverrides = splitExerciseDao.getAllOverrides().map {
                BackupSplitSetOverride(
                    it.id, it.splitExerciseId, it.setNumber,
                    it.targetLoadKg, it.targetRepsText, it.targetDurationSec,
                )
            },
            sessions = sessionDao.getAllSessions().map {
                BackupSession(
                    it.id, it.splitId, it.splitNameSnapshot, it.startedAtEpochMs,
                    it.finishedAtEpochMs, it.sessionNote, it.totalVolumeKg, it.isCompleted,
                )
            },
            setLogs = sessionDao.getAllSetLogs().map {
                BackupSetLog(
                    it.id, it.sessionId, it.exerciseId, it.exerciseNameSnapshot,
                    it.metricTypeSnapshot, it.exerciseSortOrder, it.setNumber,
                    it.targetRepsText, it.loadKg, it.reps, it.durationSec,
                    it.isCompleted, it.note, it.completedAtEpochMs,
                )
            },
        )
        return json.encodeToString(BackupPayload.serializer(), payload)
    }

    fun decodeAndValidate(rawJson: String): BackupPayload {
        val payload = json.decodeFromString(BackupPayload.serializer(), rawJson)
        require(payload.schemaVersion == BACKUP_SCHEMA_VERSION) {
            "Versione backup non supportata: ${payload.schemaVersion} (attesa $BACKUP_SCHEMA_VERSION)"
        }
        return payload
    }

    suspend fun importJson(rawJson: String, mode: ImportMode): ImportResult {
        val payload = decodeAndValidate(rawJson)
        return when (mode) {
            ImportMode.REPLACE_ALL -> replaceAll(payload)
            ImportMode.MERGE -> merge(payload)
        }
    }

    private suspend fun replaceAll(payload: BackupPayload): ImportResult {
        val planDao = db.workoutPlanDao()
        val exerciseDao = db.exerciseDao()
        val splitExerciseDao = db.splitExerciseDao()
        val sessionDao = db.workoutSessionDao()

        db.withTransaction {
            sessionDao.deleteAllSetLogs()
            sessionDao.deleteAllSessions()
            splitExerciseDao.deleteAllOverrides()
            splitExerciseDao.deleteAllSplitExercises()
            planDao.deleteAllSplits()
            planDao.deleteAllPlans()
            exerciseDao.deleteAll()

            val planIdSet = payload.plans.map { it.id }.toSet()
            val exerciseIdSet = payload.exercises.map { it.id }.toSet()

            planDao.insertPlans(
                payload.plans.map {
                    WorkoutPlanEntity(it.id, it.name, it.isActive, it.createdAtEpochMs, it.archivedAtEpochMs)
                },
            )
            exerciseDao.insertAll(
                payload.exercises.map {
                    ExerciseEntity(it.id, it.name, it.muscleGroup, it.metricType, it.technicalNote)
                },
            )
            val validSplits = payload.splits.filter { it.planId in planIdSet }
            val splitIdSet = validSplits.map { it.id }.toSet()
            planDao.insertSplits(
                validSplits.map { WorkoutSplitEntity(it.id, it.planId, it.name, it.sortOrder) },
            )
            val validSplitExercises = payload.splitExercises.filter {
                it.splitId in splitIdSet && it.exerciseId in exerciseIdSet
            }
            val splitExerciseIdSet = validSplitExercises.map { it.id }.toSet()
            splitExerciseDao.insertAll(
                validSplitExercises.map {
                    SplitExerciseEntity(
                        it.id, it.splitId, it.exerciseId, it.sortOrder,
                        it.targetSets, it.targetRepsText, it.defaultLoadKg,
                        it.defaultDurationSec,
                    )
                },
            )
            splitExerciseDao.insertOverrides(
                payload.splitSetOverrides
                    .filter { it.splitExerciseId in splitExerciseIdSet }
                    .map {
                        SplitSetOverrideEntity(
                            it.id, it.splitExerciseId, it.setNumber,
                            it.targetLoadKg, it.targetRepsText, it.targetDurationSec,
                        )
                    },
            )
            val sessionIdSet = payload.sessions.map { it.id }.toSet()
            sessionDao.insertSessions(
                payload.sessions.map {
                    WorkoutSessionEntity(
                        it.id,
                        it.splitId?.takeIf { sid -> sid in splitIdSet },
                        it.splitNameSnapshot,
                        it.startedAtEpochMs,
                        it.finishedAtEpochMs,
                        it.sessionNote,
                        it.totalVolumeKg,
                        it.isCompleted,
                    )
                },
            )
            sessionDao.insertLogs(
                payload.setLogs
                    .filter { it.sessionId in sessionIdSet }
                    .map {
                        SessionSetLogEntity(
                            it.id,
                            it.sessionId,
                            it.exerciseId?.takeIf { eid -> eid in exerciseIdSet },
                            it.exerciseNameSnapshot,
                            it.metricTypeSnapshot,
                            it.exerciseSortOrder,
                            it.setNumber,
                            it.targetRepsText,
                            it.loadKg,
                            it.reps,
                            it.durationSec,
                            it.isCompleted,
                            it.note,
                            it.completedAtEpochMs,
                        )
                    },
            )
        }

        return ImportResult(
            plansImported = payload.plans.size,
            splitsImported = payload.splits.size,
            exercisesImported = payload.exercises.size,
            sessionsImported = payload.sessions.size,
        )
    }

    private suspend fun merge(payload: BackupPayload): ImportResult {
        val planDao = db.workoutPlanDao()
        val exerciseDao = db.exerciseDao()
        val splitExerciseDao = db.splitExerciseDao()
        val sessionDao = db.workoutSessionDao()

        var plansImported = 0
        var splitsImported = 0
        var exercisesImported = 0
        var sessionsImported = 0

        db.withTransaction {
            val existingExercisesByName = exerciseDao.getAll()
                .associateBy { it.name.trim().lowercase() }
                .toMutableMap()
            val exerciseIdMap = mutableMapOf<Long, Long>()

            payload.exercises.forEach { bEx ->
                val key = bEx.name.trim().lowercase()
                val existing = existingExercisesByName[key]
                if (existing != null) {
                    exerciseIdMap[bEx.id] = existing.id
                } else {
                    val newId = exerciseDao.insert(
                        ExerciseEntity(
                            id = 0,
                            name = bEx.name.trim(),
                            muscleGroup = bEx.muscleGroup.trim(),
                            metricType = bEx.metricType,
                            technicalNote = bEx.technicalNote,
                        ),
                    )
                    exerciseIdMap[bEx.id] = newId
                    existingExercisesByName[key] = ExerciseEntity(
                        id = newId,
                        name = bEx.name.trim(),
                        muscleGroup = bEx.muscleGroup.trim(),
                        metricType = bEx.metricType,
                        technicalNote = bEx.technicalNote,
                    )
                    exercisesImported++
                }
            }

            val existingPlans = planDao.getAllPlans()
            val hasActivePlan = existingPlans.any { it.isActive }
            val existingPlansByKey = existingPlans
                .associateBy { "${it.name.trim().lowercase()}|${it.createdAtEpochMs}" }
                .toMutableMap()
            val planIdMap = mutableMapOf<Long, Long>()
            var activatedImported = false

            payload.plans.forEach { bPlan ->
                val key = "${bPlan.name.trim().lowercase()}|${bPlan.createdAtEpochMs}"
                val existing = existingPlansByKey[key]
                if (existing != null) {
                    planIdMap[bPlan.id] = existing.id
                } else {
                    val makeActive = !hasActivePlan && !activatedImported && bPlan.isActive
                    if (makeActive) activatedImported = true
                    val newId = planDao.insertPlan(
                        WorkoutPlanEntity(
                            id = 0,
                            name = bPlan.name.trim(),
                            isActive = makeActive,
                            createdAtEpochMs = bPlan.createdAtEpochMs,
                            archivedAtEpochMs = bPlan.archivedAtEpochMs,
                        ),
                    )
                    planIdMap[bPlan.id] = newId
                    plansImported++
                }
            }

            val existingSplitsByPlanAndName = planDao.getAllSplits()
                .associateBy { "${it.planId}|${it.name.trim().lowercase()}" }
                .toMutableMap()
            val splitIdMap = mutableMapOf<Long, Long>()
            val newlyCreatedSplits = mutableSetOf<Long>()

            payload.splits.forEach { bSplit ->
                val mappedPlanId = planIdMap[bSplit.planId] ?: return@forEach
                val key = "$mappedPlanId|${bSplit.name.trim().lowercase()}"
                val existing = existingSplitsByPlanAndName[key]
                if (existing != null) {
                    splitIdMap[bSplit.id] = existing.id
                } else {
                    val newId = planDao.insertSplit(
                        WorkoutSplitEntity(0, mappedPlanId, bSplit.name.trim(), bSplit.sortOrder),
                    )
                    splitIdMap[bSplit.id] = newId
                    newlyCreatedSplits.add(newId)
                    splitsImported++
                }
            }

            val splitExerciseIdMap = mutableMapOf<Long, Long>()
            payload.splitExercises.forEach { bSe ->
                val mappedSplitId = splitIdMap[bSe.splitId] ?: return@forEach
                val mappedExId = exerciseIdMap[bSe.exerciseId] ?: return@forEach
                if (mappedSplitId !in newlyCreatedSplits) return@forEach
                val newSeId = splitExerciseDao.insert(
                    SplitExerciseEntity(
                        id = 0,
                        splitId = mappedSplitId,
                        exerciseId = mappedExId,
                        sortOrder = bSe.sortOrder,
                        targetSets = bSe.targetSets,
                        targetRepsText = bSe.targetRepsText,
                        defaultLoadKg = bSe.defaultLoadKg,
                        defaultDurationSec = bSe.defaultDurationSec,
                    ),
                )
                splitExerciseIdMap[bSe.id] = newSeId
            }

            payload.splitSetOverrides.forEach { bOv ->
                val mappedSeId = splitExerciseIdMap[bOv.splitExerciseId] ?: return@forEach
                splitExerciseDao.insertOverride(
                    SplitSetOverrideEntity(
                        id = 0,
                        splitExerciseId = mappedSeId,
                        setNumber = bOv.setNumber,
                        targetLoadKg = bOv.targetLoadKg,
                        targetRepsText = bOv.targetRepsText,
                        targetDurationSec = bOv.targetDurationSec,
                    ),
                )
            }

            val existingSessionKeys = sessionDao.getAllSessions()
                .map { "${it.startedAtEpochMs}|${it.splitNameSnapshot.trim().lowercase()}" }
                .toMutableSet()

            val logsByOldSession = payload.setLogs.groupBy { it.sessionId }
            payload.sessions.forEach { bSession ->
                val key = "${bSession.startedAtEpochMs}|${bSession.splitNameSnapshot.trim().lowercase()}"
                if (key in existingSessionKeys) return@forEach
                val newSessionId = sessionDao.insertSession(
                    WorkoutSessionEntity(
                        id = 0,
                        splitId = bSession.splitId?.let { splitIdMap[it] },
                        splitNameSnapshot = bSession.splitNameSnapshot,
                        startedAtEpochMs = bSession.startedAtEpochMs,
                        finishedAtEpochMs = bSession.finishedAtEpochMs,
                        sessionNote = bSession.sessionNote,
                        totalVolumeKg = bSession.totalVolumeKg,
                        isCompleted = bSession.isCompleted,
                    ),
                )
                existingSessionKeys.add(key)
                sessionsImported++

                val mappedLogs = logsByOldSession[bSession.id].orEmpty().map { log ->
                    SessionSetLogEntity(
                        id = 0,
                        sessionId = newSessionId,
                        exerciseId = log.exerciseId?.let { exerciseIdMap[it] },
                        exerciseNameSnapshot = log.exerciseNameSnapshot,
                        metricTypeSnapshot = log.metricTypeSnapshot,
                        exerciseSortOrder = log.exerciseSortOrder,
                        setNumber = log.setNumber,
                        targetRepsText = log.targetRepsText,
                        loadKg = log.loadKg,
                        reps = log.reps,
                        durationSec = log.durationSec,
                        isCompleted = log.isCompleted,
                        note = log.note,
                        completedAtEpochMs = log.completedAtEpochMs,
                    )
                }
                if (mappedLogs.isNotEmpty()) sessionDao.insertLogs(mappedLogs)
            }
        }

        return ImportResult(
            plansImported = plansImported,
            splitsImported = splitsImported,
            exercisesImported = exercisesImported,
            sessionsImported = sessionsImported,
        )
    }

    suspend fun exportHistoryCsv(): String {
        val sessions = db.workoutSessionDao().getAllSessions()
            .filter { it.isCompleted }
            .sortedByDescending { it.startedAtEpochMs }
        val exercisesById = db.exerciseDao().getAll().associateBy { it.id }
        val logsBySession = db.workoutSessionDao().getAllSetLogs().groupBy { it.sessionId }
        val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME.withZone(ZoneId.systemDefault())

        val sb = StringBuilder()
        sb.appendLine("data,split,esercizio,gruppo_muscolare,serie,carico_kg,ripetizioni,durata_sec,volume_kg,nota_sessione")

        sessions.forEach { session ->
            val dateStr = formatter.format(Instant.ofEpochMilli(session.startedAtEpochMs))
            val sessionLogs = logsBySession[session.id].orEmpty()
                .filter { it.isCompleted }
                .sortedWith(compareBy({ it.exerciseSortOrder }, { it.setNumber }))
            sessionLogs.forEach { log ->
                val muscle = log.exerciseId?.let { exercisesById[it]?.muscleGroup }.orEmpty()
                val vol = if (log.metricTypeSnapshot.name != "TIME_ISOMETRIC" && log.loadKg > 0 && log.reps > 0) {
                    WorkoutMetricsCalculator.formatKg(log.loadKg * log.reps)
                } else {
                    "0"
                }
                sb.appendLine(
                    listOf(
                        csvEscape(dateStr),
                        csvEscape(session.splitNameSnapshot),
                        csvEscape(log.exerciseNameSnapshot),
                        csvEscape(muscle),
                        log.setNumber.toString(),
                        WorkoutMetricsCalculator.formatKg(log.loadKg),
                        log.reps.toString(),
                        log.durationSec.toString(),
                        vol,
                        csvEscape(session.sessionNote),
                    ).joinToString(","),
                )
            }
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
