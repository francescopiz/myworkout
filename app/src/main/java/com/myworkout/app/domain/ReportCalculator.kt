package com.myworkout.app.domain

import com.myworkout.app.data.local.entity.MetricType
import com.myworkout.app.data.local.entity.SessionSetLogEntity
import com.myworkout.app.data.local.model.CompletedLogWithDate
import com.myworkout.app.data.local.model.SessionWithLogs
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs

data class QuickReportStats(
    val sessionsThisWeek: Int,
    val targetSplitsCount: Int,
    val sessionsThisMonth: Int,
    val weekVolumeKg: Double,
    val weekVolumeDeltaKg: Double?,
    val avgDurationMin: Int?,
    val latestPrName: String?,
    val latestPrLabel: String?,
)

data class ConsistencySummary(
    /** 28 days oldest-first (4 weeks × 7 days, aligned to end of current week or today). */
    val activeDaysLast28: List<Boolean>,
    val daysSinceLastWorkout: Int?,
    val activeDaysCount: Int,
)

data class VolumeBarPoint(
    val label: String,
    val value: Double,
)

data class SplitComparison(
    val splitName: String,
    val lastDateMs: Long,
    val prevDateMs: Long,
    val lastVolumeKg: Double,
    val prevVolumeKg: Double,
    val volumeDeltaKg: Double,
    val lastDurationMin: Int?,
    val prevDurationMin: Int?,
    val improved: List<String>,
    val unchanged: List<String>,
    val regressed: List<String>,
)

data class ExerciseSessionPoint(
    val sessionId: Long,
    val dateEpochMs: Long,
    val metricValue: Float,
    val compactSets: String,
)

data class ExerciseProgressItem(
    val exerciseId: Long,
    val name: String,
    val muscleGroup: String,
    val metricType: MetricType,
    val lastValueLabel: String,
    val prevValueLabel: String?,
    val deltaLabel: String?,
    val prLabel: String,
    val prDateEpochMs: Long,
    val points: List<ExerciseSessionPoint>,
    val minValueLabel: String,
    val maxValueLabel: String,
)

data class ReportSnapshot(
    val quickStats: QuickReportStats,
    val consistency: ConsistencySummary,
    val sessionVolumeBars: List<VolumeBarPoint>,
    val weeklyVolumeBars: List<VolumeBarPoint>,
    val splitComparisons: Map<Long, SplitComparison>,
    val exerciseProgress: List<ExerciseProgressItem>,
)

object ReportCalculator {

    private val shortDateFmt = DateTimeFormatter.ofPattern("d/M", Locale.forLanguageTag("it-IT"))

    fun build(
        sessions: List<SessionWithLogs>,
        completedLogRows: List<CompletedLogWithDate>,
        activeSplitIds: Set<Long>,
        exerciseMuscleById: Map<Long, String>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ReportSnapshot {
        val sortedSessions = sessions
            .filter { it.session.isCompleted }
            .sortedByDescending { it.session.startedAtEpochMs }

        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val prevWeekStart = currentWeekStart.minusWeeks(1)
        val monthStart = today.withDayOfMonth(1)

        fun sessionDate(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zoneId).toLocalDate()

        val thisWeekSessions = sortedSessions.filter { !sessionDate(it.session.startedAtEpochMs).isBefore(currentWeekStart) }
        val prevWeekSessions = sortedSessions.filter {
            val d = sessionDate(it.session.startedAtEpochMs)
            !d.isBefore(prevWeekStart) && d.isBefore(currentWeekStart)
        }
        val thisMonthCount = sortedSessions.count { !sessionDate(it.session.startedAtEpochMs).isBefore(monthStart) }

        val weekVol = thisWeekSessions.sumOf { it.session.totalVolumeKg }
        val prevWeekVol = prevWeekSessions.sumOf { it.session.totalVolumeKg }
        val weekVolDelta = if (prevWeekSessions.isNotEmpty() || weekVol > 0.0) weekVol - prevWeekVol else null

        val durations = sortedSessions.mapNotNull { swl ->
            val fin = swl.session.finishedAtEpochMs ?: return@mapNotNull null
            if (fin <= swl.session.startedAtEpochMs) return@mapNotNull null
            ((fin - swl.session.startedAtEpochMs) / 60_000L).toInt().coerceAtLeast(1)
        }
        val avgDuration = if (durations.isNotEmpty()) durations.average().toInt() else null

        val exerciseProgress = buildExerciseProgress(completedLogRows, exerciseMuscleById)

        val latestPr = exerciseProgress
            .filter { it.points.size >= 2 || it.prLabel.isNotBlank() }
            .maxByOrNull { it.prDateEpochMs }

        val quickStats = QuickReportStats(
            sessionsThisWeek = thisWeekSessions.size,
            targetSplitsCount = activeSplitIds.size,
            sessionsThisMonth = thisMonthCount,
            weekVolumeKg = weekVol,
            weekVolumeDeltaKg = weekVolDelta,
            avgDurationMin = avgDuration,
            latestPrName = latestPr?.name,
            latestPrLabel = latestPr?.prLabel,
        )

        val consistency = buildConsistency(sortedSessions, today, zoneId)
        val sessionBars = buildSessionVolumeBars(sortedSessions, zoneId)
        val weeklyBars = buildWeeklyVolumeBars(sortedSessions, currentWeekStart, zoneId)
        val splitComparisons = buildSplitComparisons(sortedSessions)

        return ReportSnapshot(
            quickStats = quickStats,
            consistency = consistency,
            sessionVolumeBars = sessionBars,
            weeklyVolumeBars = weeklyBars,
            splitComparisons = splitComparisons,
            exerciseProgress = exerciseProgress,
        )
    }

    private fun buildConsistency(
        sortedSessions: List<SessionWithLogs>,
        today: LocalDate,
        zoneId: ZoneId,
    ): ConsistencySummary {
        val activeDates = sortedSessions
            .map { Instant.ofEpochMilli(it.session.startedAtEpochMs).atZone(zoneId).toLocalDate() }
            .toSet()

        val startDay = today.minusDays(27)
        val days = (0L..27L).map { offset -> startDay.plusDays(offset) in activeDates }
        val lastWorkoutDate = activeDates.maxOrNull()
        val daysSince = lastWorkoutDate?.let {
            ChronoUnit.DAYS.between(it, today).toInt().coerceAtLeast(0)
        }

        return ConsistencySummary(
            activeDaysLast28 = days,
            daysSinceLastWorkout = daysSince,
            activeDaysCount = days.count { it },
        )
    }

    private fun buildSessionVolumeBars(
        sortedSessions: List<SessionWithLogs>,
        zoneId: ZoneId,
    ): List<VolumeBarPoint> =
        sortedSessions
            .filter { it.session.totalVolumeKg > 0.0 }
            .take(8)
            .reversed()
            .map { swl ->
                val date = Instant.ofEpochMilli(swl.session.startedAtEpochMs)
                    .atZone(zoneId)
                    .toLocalDate()
                VolumeBarPoint(
                    label = shortDateFmt.format(date),
                    value = swl.session.totalVolumeKg,
                )
            }

    private fun buildWeeklyVolumeBars(
        sortedSessions: List<SessionWithLogs>,
        currentWeekStart: LocalDate,
        zoneId: ZoneId,
    ): List<VolumeBarPoint> {
        return (3L downTo 0L).map { weeksAgo ->
            val wStart = currentWeekStart.minusWeeks(weeksAgo)
            val wEnd = wStart.plusWeeks(1)
            val vol = sortedSessions
                .filter {
                    val d = Instant.ofEpochMilli(it.session.startedAtEpochMs).atZone(zoneId).toLocalDate()
                    !d.isBefore(wStart) && d.isBefore(wEnd)
                }
                .sumOf { it.session.totalVolumeKg }
            val label = if (weeksAgo == 0L) "Ora" else "-${weeksAgo}s"
            VolumeBarPoint(label = label, value = vol)
        }
    }

    private fun buildSplitComparisons(
        sortedSessions: List<SessionWithLogs>,
    ): Map<Long, SplitComparison> {
        val result = mutableMapOf<Long, SplitComparison>()
        val bySplit = sortedSessions
            .filter { it.session.splitId != null }
            .groupBy { it.session.splitId!! }

        bySplit.forEach { (splitId, list) ->
            if (list.size < 2) return@forEach
            val last = list[0]
            val prev = list[1]

            val lastByEx = last.logs.filter { it.isCompleted && it.exerciseId != null }.groupBy { it.exerciseId!! }
            val prevByEx = prev.logs.filter { it.isCompleted && it.exerciseId != null }.groupBy { it.exerciseId!! }

            val improved = mutableListOf<String>()
            val unchanged = mutableListOf<String>()
            val regressed = mutableListOf<String>()

            lastByEx.forEach { (exId, lastLogs) ->
                val prevLogs = prevByEx[exId] ?: return@forEach
                val name = lastLogs.first().exerciseNameSnapshot
                val metric = lastLogs.first().metricTypeSnapshot
                val cmp = compareExercisePerformance(metric, lastLogs, prevLogs)
                when {
                    cmp > 0 -> improved += name
                    cmp < 0 -> regressed += name
                    else -> unchanged += name
                }
            }

            fun durationMin(swl: SessionWithLogs): Int? {
                val fin = swl.session.finishedAtEpochMs ?: return null
                if (fin <= swl.session.startedAtEpochMs) return null
                return ((fin - swl.session.startedAtEpochMs) / 60_000L).toInt().coerceAtLeast(1)
            }

            result[splitId] = SplitComparison(
                splitName = last.session.splitNameSnapshot,
                lastDateMs = last.session.startedAtEpochMs,
                prevDateMs = prev.session.startedAtEpochMs,
                lastVolumeKg = last.session.totalVolumeKg,
                prevVolumeKg = prev.session.totalVolumeKg,
                volumeDeltaKg = last.session.totalVolumeKg - prev.session.totalVolumeKg,
                lastDurationMin = durationMin(last),
                prevDurationMin = durationMin(prev),
                improved = improved,
                unchanged = unchanged,
                regressed = regressed,
            )
        }
        return result
    }

    private fun buildExerciseProgress(
        rows: List<CompletedLogWithDate>,
        exerciseMuscleById: Map<Long, String>,
    ): List<ExerciseProgressItem> {
        if (rows.isEmpty()) return emptyList()

        return rows
            .groupBy { it.log.exerciseId ?: -1L }
            .entries
            .mapNotNull { (exId, exRows) ->
                if (exId <= 0L) return@mapNotNull null
                val first = exRows.first().log
                val metric = first.metricTypeSnapshot

                val bySessionDesc = exRows
                    .groupBy { it.log.sessionId }
                    .entries
                    .sortedByDescending { it.value.first().sessionStartedAtMs }

                val lastLogs = bySessionDesc.first().value.map { it.log }.sortedBy { it.setNumber }
                val prevLogs = bySessionDesc.getOrNull(1)?.value?.map { it.log }?.sortedBy { it.setNumber }

                val allLogs = exRows.map { it.log }
                val prDateMs = findPrDate(metric, bySessionDesc.map { it.value })

                val pointsAsc = bySessionDesc
                    .take(10)
                    .reversed()
                    .map { (sessionId, sRows) ->
                        val sLogs = sRows.map { it.log }.sortedBy { it.setNumber }
                        ExerciseSessionPoint(
                            sessionId = sessionId,
                            dateEpochMs = sRows.first().sessionStartedAtMs,
                            metricValue = primaryMetricValue(metric, sLogs),
                            compactSets = sLogs.joinToString(" · ") { WorkoutMetricsCalculator.formatCompactSet(it) },
                        )
                    }

                val minVal = pointsAsc.minOf { it.metricValue }
                val maxVal = pointsAsc.maxOf { it.metricValue }

                ExerciseProgressItem(
                    exerciseId = exId,
                    name = first.exerciseNameSnapshot,
                    muscleGroup = exerciseMuscleById[exId].orEmpty(),
                    metricType = metric,
                    lastValueLabel = WorkoutMetricsCalculator.formatSessionSetSummary(metric, lastLogs),
                    prevValueLabel = prevLogs?.let { WorkoutMetricsCalculator.formatSessionSetSummary(metric, it) },
                    deltaLabel = prevLogs?.let { WorkoutMetricsCalculator.computeDeltaLabel(metric, lastLogs, it) },
                    prLabel = WorkoutMetricsCalculator.computePrLabel(metric, allLogs),
                    prDateEpochMs = prDateMs,
                    points = pointsAsc,
                    minValueLabel = formatMetricValue(metric, minVal),
                    maxValueLabel = formatMetricValue(metric, maxVal),
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    private fun primaryMetricValue(metric: MetricType, logs: List<SessionSetLogEntity>): Float =
        when (metric) {
            MetricType.TIME_ISOMETRIC -> logs.maxOf { it.durationSec }.toFloat()
            MetricType.BODYWEIGHT_REPS -> {
                val maxLoad = logs.maxOf { it.loadKg }
                if (maxLoad > 0.0) maxLoad.toFloat() else logs.maxOf { it.reps }.toFloat()
            }

            MetricType.WEIGHT_REPS,
            MetricType.SINGLE_VARIABLE,
            -> {
                val maxLoad = logs.maxOf { it.loadKg }
                if (maxLoad > 0.0) maxLoad.toFloat() else logs.maxOf { it.reps }.toFloat()
            }
        }

    private fun formatMetricValue(metric: MetricType, value: Float): String =
        when (metric) {
            MetricType.TIME_ISOMETRIC -> "${value.toInt()}s"
            else -> WorkoutMetricsCalculator.formatKg(value.toDouble())
        }

    private fun compareExercisePerformance(
        metric: MetricType,
        current: List<SessionSetLogEntity>,
        previous: List<SessionSetLogEntity>,
    ): Int = when (metric) {
        MetricType.TIME_ISOMETRIC ->
            current.maxOf { it.durationSec }.compareTo(previous.maxOf { it.durationSec })

        MetricType.BODYWEIGHT_REPS,
        MetricType.WEIGHT_REPS,
        MetricType.SINGLE_VARIABLE,
        -> {
            val loadDiff = current.maxOf { it.loadKg } - previous.maxOf { it.loadKg }
            if (abs(loadDiff) >= 0.01) {
                if (loadDiff > 0) 1 else -1
            } else {
                current.sumOf { it.reps }.compareTo(previous.sumOf { it.reps })
            }
        }
    }

    private fun findPrDate(
        metric: MetricType,
        sessionsDesc: List<List<CompletedLogWithDate>>,
    ): Long {
        var bestScore = Float.NEGATIVE_INFINITY
        var bestReps = -1
        var bestDate = sessionsDesc.firstOrNull()?.firstOrNull()?.sessionStartedAtMs ?: 0L
        sessionsDesc.forEach { sRows ->
            val sLogs = sRows.map { it.log }
            val score = primaryMetricValue(metric, sLogs)
            val reps = sLogs.maxOf { it.reps }
            if (score > bestScore + 0.001f || (abs(score - bestScore) <= 0.001f && reps > bestReps)) {
                bestScore = score
                bestReps = reps
                bestDate = sRows.first().sessionStartedAtMs
            }
        }
        return bestDate
    }
}
