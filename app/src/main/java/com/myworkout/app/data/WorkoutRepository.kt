package com.myworkout.app.data

import androidx.room.withTransaction
import com.myworkout.app.data.local.AppDatabase
import com.myworkout.app.data.local.entity.MetricType
import com.myworkout.app.data.local.entity.SessionSetLogEntity
import com.myworkout.app.data.local.entity.WorkoutSessionEntity
import com.myworkout.app.domain.WorkoutMetricsCalculator

class WorkoutRepository(private val db: AppDatabase) {

    val planDao = db.workoutPlanDao()
    val exerciseDao = db.exerciseDao()
    val splitExerciseDao = db.splitExerciseDao()
    val sessionDao = db.workoutSessionDao()

    /**
     * Starts a new workout session for [splitId].
     * For each exercise and set number:
     * 1. Prefills from the most recent completed log for that (exerciseId, setNumber).
     * 2. Falls back to SplitSetOverride for that setNumber (e.g. set 1 = 35 kg, set 2-3 = 40 kg).
     * 3. Falls back to SplitExercise defaults (defaultLoadKg, targetRepsText, defaultDurationSec).
     */
    suspend fun startSession(
        splitId: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): Long {
        return db.withTransaction {
            val split = planDao.getSplitById(splitId)
                ?: throw IllegalArgumentException("Split non trovato: $splitId")
            val splitExercises = splitExerciseDao.getSplitExercisesWithDetails(splitId)
                .sortedBy { it.splitExercise.sortOrder }

            val sessionId = sessionDao.insertSession(
                WorkoutSessionEntity(
                    splitId = split.id,
                    splitNameSnapshot = split.name,
                    startedAtEpochMs = nowMs,
                    isCompleted = false,
                ),
            )

            val initialLogs = mutableListOf<SessionSetLogEntity>()

            splitExercises.forEachIndexed { exIndex, item ->
                val se = item.splitExercise
                val ex = item.exercise
                val overridesBySet = item.overrides.associateBy { it.setNumber }
                val previousLogs = sessionDao.getCompletedLogsForExercise(ex.id)
                val latestBySet = previousLogs
                    .groupBy { it.setNumber }
                    .mapValues { (_, logs) -> logs.first() } // query is ordered DESC by session start

                val setCount = se.targetSets.coerceAtLeast(1)
                for (setNum in 1..setCount) {
                    val lastLog = latestBySet[setNum]
                    val override = overridesBySet[setNum]

                    val targetRepsText = override?.targetRepsText?.takeIf { it.isNotBlank() }
                        ?: se.targetRepsText
                    val fallbackReps = WorkoutMetricsCalculator.parseInitialReps(targetRepsText, fallback = 8)

                    val loadKg = when {
                        lastLog != null -> lastLog.loadKg
                        override?.targetLoadKg != null -> override.targetLoadKg
                        ex.metricType == MetricType.BODYWEIGHT_REPS -> 0.0
                        else -> se.defaultLoadKg
                    }
                    val reps = when {
                        ex.metricType == MetricType.TIME_ISOMETRIC -> 0
                        lastLog != null -> lastLog.reps
                        else -> fallbackReps
                    }
                    val durationSec = when {
                        ex.metricType == MetricType.TIME_ISOMETRIC ->
                            lastLog?.durationSec
                                ?: override?.targetDurationSec
                                ?: se.defaultDurationSec
                        lastLog != null -> lastLog.durationSec
                        else -> 0
                    }

                    initialLogs += SessionSetLogEntity(
                        sessionId = sessionId,
                        exerciseId = ex.id,
                        exerciseNameSnapshot = ex.name,
                        metricTypeSnapshot = ex.metricType,
                        exerciseSortOrder = exIndex,
                        setNumber = setNum,
                        targetRepsText = targetRepsText,
                        loadKg = loadKg,
                        reps = reps,
                        durationSec = durationSec,
                        isCompleted = false,
                    )
                }
            }

            if (initialLogs.isNotEmpty()) {
                sessionDao.insertLogs(initialLogs)
            }
            sessionId
        }
    }

    suspend fun addExtraSet(
        sessionId: Long,
        exerciseSortOrder: Int,
        template: SessionSetLogEntity,
    ) {
        val existing = sessionDao.getLogsForSession(sessionId)
            .filter { it.exerciseSortOrder == exerciseSortOrder && it.exerciseId == template.exerciseId }
        val nextSetNumber = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
        sessionDao.insertLog(
            template.copy(
                id = 0,
                setNumber = nextSetNumber,
                isCompleted = false,
                completedAtEpochMs = null,
                note = "",
            ),
        )
    }

    suspend fun completeSession(
        sessionId: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): WorkoutSessionEntity? {
        return db.withTransaction {
            val session = sessionDao.getSessionById(sessionId) ?: return@withTransaction null
            val logs = sessionDao.getLogsForSession(sessionId)
            val totalVolume = WorkoutMetricsCalculator.calculateTotalVolumeKg(logs)
            val completed = session.copy(
                isCompleted = true,
                finishedAtEpochMs = nowMs,
                totalVolumeKg = totalVolume,
            )
            sessionDao.updateSession(completed)
            completed
        }
    }

    suspend fun propagateSetValues(source: SessionSetLogEntity) {
        sessionDao.propagateSetValuesToRemaining(
            sessionId = source.sessionId,
            exerciseSortOrder = source.exerciseSortOrder,
            afterSetNumber = source.setNumber,
            loadKg = source.loadKg,
            reps = source.reps,
            durationSec = source.durationSec,
        )
    }

    suspend fun discardSession(sessionId: Long) {
        val session = sessionDao.getSessionById(sessionId) ?: return
        sessionDao.deleteSession(session)
    }
}
