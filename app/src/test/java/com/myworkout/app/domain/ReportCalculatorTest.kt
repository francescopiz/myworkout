package com.myworkout.app.domain

import com.myworkout.app.data.local.entity.MetricType
import com.myworkout.app.data.local.entity.SessionSetLogEntity
import com.myworkout.app.data.local.entity.WorkoutSessionEntity
import com.myworkout.app.data.local.model.CompletedLogWithDate
import com.myworkout.app.data.local.model.SessionWithLogs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReportCalculatorTest {

    private val zone = ZoneId.of("Europe/Rome")
    private val today = LocalDate.of(2026, 12, 24) // Thursday

    private fun epoch(date: LocalDate, hour: Int = 18): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun session(
        id: Long,
        splitId: Long,
        splitName: String,
        date: LocalDate,
        volume: Double,
        durationMin: Long,
        logs: List<SessionSetLogEntity>,
    ): SessionWithLogs {
        val start = epoch(date)
        return SessionWithLogs(
            session = WorkoutSessionEntity(
                id = id,
                splitId = splitId,
                splitNameSnapshot = splitName,
                startedAtEpochMs = start,
                finishedAtEpochMs = start + durationMin * 60_000L,
                totalVolumeKg = volume,
                isCompleted = true,
            ),
            logs = logs,
        )
    }

    private fun log(
        sessionId: Long,
        exId: Long,
        name: String,
        setNumber: Int,
        loadKg: Double,
        reps: Int,
        metric: MetricType = MetricType.WEIGHT_REPS,
        durationSec: Int = 0,
    ) = SessionSetLogEntity(
        id = sessionId * 100 + exId * 10 + setNumber,
        sessionId = sessionId,
        exerciseId = exId,
        exerciseNameSnapshot = name,
        metricTypeSnapshot = metric,
        exerciseSortOrder = exId.toInt(),
        setNumber = setNumber,
        loadKg = loadKg,
        reps = reps,
        durationSec = durationSec,
        isCompleted = true,
    )

    @Test
    fun `computes quick stats, consistency, bars, split comparison, and exercise progress`() {
        val dPrevWeek = today.minusDays(9) // Tuesday prev week
        val dThisWeek = today.minusDays(2) // Tuesday this week

        val logs1 = listOf(
            log(1, 10, "Shoulder press", 1, 35.0, 8),
            log(1, 11, "Plank", 1, 0.0, 0, MetricType.TIME_ISOMETRIC, durationSec = 45),
        )
        val logs2 = listOf(
            log(2, 10, "Shoulder press", 1, 40.0, 8),
            log(2, 11, "Plank", 1, 0.0, 0, MetricType.TIME_ISOMETRIC, durationSec = 60),
        )

        val sessions = listOf(
            session(1, 1, "PETTO", dPrevWeek, volume = 1000.0, durationMin = 50, logs = logs1),
            session(2, 1, "PETTO", dThisWeek, volume = 1310.0, durationMin = 60, logs = logs2),
        )
        val rows = logs1.map { CompletedLogWithDate(it, epoch(dPrevWeek)) } +
            logs2.map { CompletedLogWithDate(it, epoch(dThisWeek)) }

        val report = ReportCalculator.build(
            sessions = sessions,
            completedLogRows = rows,
            activeSplitIds = setOf(1L, 2L, 3L),
            exerciseMuscleById = mapOf(10L to "Spalle", 11L to "Addome"),
            today = today,
            zoneId = zone,
        )

        assertEquals(1, report.quickStats.sessionsThisWeek)
        assertEquals(3, report.quickStats.targetSplitsCount)
        assertEquals(2, report.quickStats.sessionsThisMonth)
        assertEquals(1310.0, report.quickStats.weekVolumeKg, 0.01)
        assertEquals(310.0, report.quickStats.weekVolumeDeltaKg ?: 0.0, 0.01)
        assertEquals(55, report.quickStats.avgDurationMin)

        assertEquals(28, report.consistency.activeDaysLast28.size)
        assertEquals(2, report.consistency.daysSinceLastWorkout)
        assertEquals(2, report.consistency.activeDaysCount)

        assertEquals(2, report.sessionVolumeBars.size)
        assertEquals(4, report.weeklyVolumeBars.size)
        assertEquals(1310.0, report.weeklyVolumeBars.last().value, 0.01)

        val cmp = report.splitComparisons[1L]
        assertNotNull(cmp)
        assertEquals(310.0, cmp!!.volumeDeltaKg, 0.01)
        assertEquals(listOf("Shoulder press", "Plank"), cmp.improved)

        val sp = report.exerciseProgress.first { it.exerciseId == 10L }
        assertEquals("+5 kg", sp.deltaLabel)
        assertEquals("40 kg × 8", sp.prLabel)
        assertEquals(2, sp.points.size)
        assertEquals(epoch(dThisWeek), sp.prDateEpochMs)

        val plank = report.exerciseProgress.first { it.exerciseId == 11L }
        assertEquals(epoch(dThisWeek), plank.prDateEpochMs)
    }

    @Test
    fun `session volume bars respect provided zoneId`() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        // 2026-12-23 23:00 UTC = 2026-12-23 in UTC, 2026-12-24 in Asia/Tokyo
        val startMs = java.time.Instant.parse("2026-12-23T23:00:00Z").toEpochMilli()
        val swl = SessionWithLogs(
            session = WorkoutSessionEntity(
                id = 1,
                splitId = 1,
                splitNameSnapshot = "Test",
                startedAtEpochMs = startMs,
                finishedAtEpochMs = startMs + 30 * 60_000L,
                totalVolumeKg = 500.0,
                isCompleted = true,
            ),
            logs = emptyList(),
        )
        val report = ReportCalculator.build(
            sessions = listOf(swl),
            completedLogRows = emptyList(),
            activeSplitIds = setOf(1L),
            exerciseMuscleById = emptyMap(),
            today = LocalDate.of(2026, 12, 24),
            zoneId = tokyo,
        )
        assertEquals("24/12", report.sessionVolumeBars.single().label)
    }
}
