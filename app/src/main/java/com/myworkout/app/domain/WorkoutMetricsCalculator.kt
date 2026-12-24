package com.myworkout.app.domain

import com.myworkout.app.data.local.entity.MetricType
import com.myworkout.app.data.local.entity.SessionSetLogEntity
import com.myworkout.app.data.local.model.CompletedLogWithDate
import kotlin.math.abs
import kotlin.math.roundToLong

data class ExerciseSnapshotSummary(
    val lastSessionId: Long,
    val lastDateEpochMs: Long,
    val lastValueLabel: String,
    val lastMaxLoadKg: Double,
    val lastBestReps: Int,
    val lastBestDurationSec: Int,
    val deltaLabel: String?,
    val prLabel: String,
)

object WorkoutMetricsCalculator {

    private val FIRST_NUMBER_REGEX = Regex("""\d+""")

    /**
     * Extracts the starting rep target from range strings like "8/10", "12-15", or "10".
     */
    fun parseInitialReps(targetRepsText: String, fallback: Int = 8): Int {
        val trimmed = targetRepsText.trim()
        if (trimmed.isEmpty()) return fallback
        val match = FIRST_NUMBER_REGEX.find(trimmed) ?: return fallback
        return match.value.toIntOrNull()?.coerceAtLeast(1) ?: fallback
    }

    /**
     * Computes total volume in kg for a list of completed set logs.
     * - WEIGHT_REPS / SINGLE_VARIABLE: loadKg * reps (if loadKg > 0 && reps > 0)
     * - BODYWEIGHT_REPS: loadKg * reps (counts only added external weight)
     * - TIME_ISOMETRIC: 0.0
     */
    fun calculateTotalVolumeKg(logs: List<SessionSetLogEntity>): Double =
        logs
            .asSequence()
            .filter { it.isCompleted }
            .sumOf { log ->
                when (log.metricTypeSnapshot) {
                    MetricType.TIME_ISOMETRIC -> 0.0
                    MetricType.WEIGHT_REPS,
                    MetricType.BODYWEIGHT_REPS,
                    MetricType.SINGLE_VARIABLE,
                    -> if (log.loadKg > 0.0 && log.reps > 0) log.loadKg * log.reps else 0.0
                }
            }

    /**
     * Deterministic summary (last load, delta vs previous session, and all-time PR)
     * for a single exercise given its completed logs sorted newest-first or unsorted.
     */
    fun computeExerciseSummary(
        metricType: MetricType,
        completedLogs: List<SessionSetLogEntity>,
        sessionDateById: Map<Long, Long>,
    ): ExerciseSnapshotSummary? {
        val valid = completedLogs.filter { it.isCompleted }
        if (valid.isEmpty()) return null

        val groupedBySession = valid.groupBy { it.sessionId }
            .entries
            .sortedByDescending { (sessionId, logs) ->
                sessionDateById[sessionId] ?: logs.maxOfOrNull { it.completedAtEpochMs ?: 0L } ?: 0L
            }

        val lastEntry = groupedBySession.first()
        val lastSessionLogs = lastEntry.value.sortedBy { it.setNumber }
        val prevSessionLogs = groupedBySession.getOrNull(1)?.value?.sortedBy { it.setNumber }
        val lastDate = sessionDateById[lastEntry.key]
            ?: lastSessionLogs.maxOfOrNull { it.completedAtEpochMs ?: 0L }
            ?: 0L

        val lastMaxLoad = lastSessionLogs.maxOfOrNull { it.loadKg } ?: 0.0
        val lastBestReps = lastSessionLogs.maxOfOrNull { it.reps } ?: 0
        val lastBestDuration = lastSessionLogs.maxOfOrNull { it.durationSec } ?: 0

        val lastLabel = formatSessionSetSummary(metricType, lastSessionLogs)
        val delta = prevSessionLogs?.let { computeDeltaLabel(metricType, lastSessionLogs, it) }
        val pr = computePrLabel(metricType, valid)

        return ExerciseSnapshotSummary(
            lastSessionId = lastEntry.key,
            lastDateEpochMs = lastDate,
            lastValueLabel = lastLabel,
            lastMaxLoadKg = lastMaxLoad,
            lastBestReps = lastBestReps,
            lastBestDurationSec = lastBestDuration,
            deltaLabel = delta,
            prLabel = pr,
        )
    }

    fun formatSessionSetSummary(
        metricType: MetricType,
        sessionLogs: List<SessionSetLogEntity>,
    ): String {
        if (sessionLogs.isEmpty()) return "—"
        return when (metricType) {
            MetricType.TIME_ISOMETRIC -> {
                val maxSec = sessionLogs.maxOf { it.durationSec }
                "${maxSec}s"
            }

            MetricType.BODYWEIGHT_REPS -> {
                val maxLoad = sessionLogs.maxOf { it.loadKg }
                val bestReps = sessionLogs.maxOf { it.reps }
                if (maxLoad > 0.0) {
                    "CL +${formatKg(maxLoad)} × $bestReps"
                } else {
                    "CL × $bestReps"
                }
            }

            MetricType.WEIGHT_REPS,
            MetricType.SINGLE_VARIABLE,
            -> {
                val bestSet = sessionLogs.maxWithOrNull(
                    compareBy<SessionSetLogEntity> { it.loadKg }.thenBy { it.reps },
                ) ?: sessionLogs.first()
                if (bestSet.loadKg > 0.0) {
                    "${formatKg(bestSet.loadKg)} kg × ${bestSet.reps}"
                } else if (bestSet.durationSec > 0 && bestSet.reps == 0) {
                    "${bestSet.durationSec}s"
                } else {
                    "${bestSet.reps} rip"
                }
            }
        }
    }

    fun computeDeltaLabel(
        metricType: MetricType,
        current: List<SessionSetLogEntity>,
        previous: List<SessionSetLogEntity>,
    ): String {
        return when (metricType) {
            MetricType.TIME_ISOMETRIC -> {
                val diff = current.maxOf { it.durationSec } - previous.maxOf { it.durationSec }
                when {
                    diff > 0 -> "+${diff}s"
                    diff < 0 -> "${diff}s"
                    else -> "="
                }
            }

            MetricType.BODYWEIGHT_REPS -> {
                val loadDiff = current.maxOf { it.loadKg } - previous.maxOf { it.loadKg }
                if (abs(loadDiff) >= 0.01) {
                    formatSignedKg(loadDiff)
                } else {
                    val repDiff = current.maxOf { it.reps } - previous.maxOf { it.reps }
                    when {
                        repDiff > 0 -> "+$repDiff rip"
                        repDiff < 0 -> "$repDiff rip"
                        else -> "="
                    }
                }
            }

            MetricType.WEIGHT_REPS,
            MetricType.SINGLE_VARIABLE,
            -> {
                val loadDiff = current.maxOf { it.loadKg } - previous.maxOf { it.loadKg }
                if (abs(loadDiff) >= 0.01) {
                    formatSignedKg(loadDiff)
                } else {
                    val repDiff = current.sumOf { it.reps } - previous.sumOf { it.reps }
                    when {
                        repDiff > 0 -> "+$repDiff rip"
                        repDiff < 0 -> "$repDiff rip"
                        else -> "="
                    }
                }
            }
        }
    }

    fun computePrLabel(
        metricType: MetricType,
        allCompletedLogs: List<SessionSetLogEntity>,
    ): String {
        if (allCompletedLogs.isEmpty()) return "—"
        return when (metricType) {
            MetricType.TIME_ISOMETRIC -> "${allCompletedLogs.maxOf { it.durationSec }}s"
            MetricType.BODYWEIGHT_REPS -> {
                val maxLoad = allCompletedLogs.maxOf { it.loadKg }
                val bestAtLoad = allCompletedLogs
                    .filter { abs(it.loadKg - maxLoad) < 0.01 }
                    .maxOf { it.reps }
                if (maxLoad > 0.0) "CL +${formatKg(maxLoad)} × $bestAtLoad" else "CL × $bestAtLoad"
            }

            MetricType.WEIGHT_REPS,
            MetricType.SINGLE_VARIABLE,
            -> {
                val best = allCompletedLogs.maxWithOrNull(
                    compareBy<SessionSetLogEntity> { it.loadKg }.thenBy { it.reps },
                ) ?: return "—"
                if (best.loadKg > 0.0) "${formatKg(best.loadKg)} kg × ${best.reps}" else "${best.reps} rip"
            }
        }
    }

    fun formatKg(value: Double): String {
        val rounded = (value * 100.0).roundToLong() / 100.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            val formatted = rounded.toString()
            formatted.trimEnd('0').trimEnd('.')
        }
    }

    fun formatSignedKg(diff: Double): String {
        val sign = if (diff > 0) "+" else "-"
        return "$sign${formatKg(abs(diff))} kg"
    }

    /**
     * Single-pass summary builder from the joined [CompletedLogWithDate] query.
     */
    fun computeSummariesByExercise(
        rows: List<CompletedLogWithDate>,
    ): Map<Long, ExerciseSnapshotSummary> {
        if (rows.isEmpty()) return emptyMap()
        val byExercise = rows.groupBy { it.log.exerciseId ?: -1L }
        val result = HashMap<Long, ExerciseSnapshotSummary>(byExercise.size)
        byExercise.forEach { (exerciseId, exRows) ->
            if (exerciseId <= 0L) return@forEach
            val dateBySession = exRows.associate { it.log.sessionId to it.sessionStartedAtMs }
            val logs = exRows.map { it.log }
            val summary = computeExerciseSummary(logs.first().metricTypeSnapshot, logs, dateBySession)
            if (summary != null) result[exerciseId] = summary
        }
        return result
    }

    fun formatCompactSet(log: SessionSetLogEntity): String =
        when (log.metricTypeSnapshot) {
            MetricType.TIME_ISOMETRIC -> "${log.durationSec}s"
            MetricType.BODYWEIGHT_REPS ->
                if (log.loadKg > 0.0) "+${formatKg(log.loadKg)}×${log.reps}"
                else "CL×${log.reps}"

            else -> "${formatKg(log.loadKg)}×${log.reps}"
        }

    fun formatDuration(elapsedMs: Long): String {
        val totalSec = (elapsedMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    fun formatDurationCompact(startedAtMs: Long, finishedAtMs: Long?): String {
        if (finishedAtMs == null || finishedAtMs <= startedAtMs) return "—"
        val minutes = ((finishedAtMs - startedAtMs) / 60_000L).coerceAtLeast(1L)
        val hours = minutes / 60L
        val remMin = minutes % 60L
        return if (hours > 0) "${hours}h ${remMin}m" else "${minutes} min"
    }
}
