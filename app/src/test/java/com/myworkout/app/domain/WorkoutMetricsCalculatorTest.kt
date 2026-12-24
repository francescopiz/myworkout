package com.myworkout.app.domain

import com.myworkout.app.data.local.entity.MetricType
import com.myworkout.app.data.local.entity.SessionSetLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class WorkoutMetricsCalculatorTest {

    private fun log(
        sessionId: Long,
        setNumber: Int,
        metric: MetricType = MetricType.WEIGHT_REPS,
        loadKg: Double = 0.0,
        reps: Int = 0,
        durationSec: Int = 0,
        completed: Boolean = true,
    ) = SessionSetLogEntity(
        id = sessionId * 100 + setNumber,
        sessionId = sessionId,
        exerciseId = 1L,
        exerciseNameSnapshot = "Test",
        metricTypeSnapshot = metric,
        exerciseSortOrder = 0,
        setNumber = setNumber,
        loadKg = loadKg,
        reps = reps,
        durationSec = durationSec,
        isCompleted = completed,
    )

    @Test
    fun `parseInitialReps handles ranges and single values`() {
        assertEquals(8, WorkoutMetricsCalculator.parseInitialReps("8/10"))
        assertEquals(12, WorkoutMetricsCalculator.parseInitialReps("12-15"))
        assertEquals(6, WorkoutMetricsCalculator.parseInitialReps("6"))
        assertEquals(8, WorkoutMetricsCalculator.parseInitialReps("", fallback = 8))
    }

    @Test
    fun `calculateTotalVolumeKg sums only completed weighted sets`() {
        val logs = listOf(
            log(1, 1, MetricType.WEIGHT_REPS, loadKg = 35.0, reps = 10, completed = true),
            log(1, 2, MetricType.WEIGHT_REPS, loadKg = 40.0, reps = 8, completed = true),
            log(1, 3, MetricType.WEIGHT_REPS, loadKg = 40.0, reps = 8, completed = false),
            log(1, 4, MetricType.TIME_ISOMETRIC, loadKg = 0.0, durationSec = 60, completed = true),
            log(1, 5, MetricType.BODYWEIGHT_REPS, loadKg = 0.0, reps = 12, completed = true),
            log(1, 6, MetricType.BODYWEIGHT_REPS, loadKg = 10.0, reps = 10, completed = true),
        )
        assertEquals(350.0 + 320.0 + 100.0, WorkoutMetricsCalculator.calculateTotalVolumeKg(logs), 0.001)
    }

    @Test
    fun `computeExerciseSummary calculates positive load delta and PR`() {
        val logs = listOf(
            log(1, 1, loadKg = 35.0, reps = 10),
            log(1, 2, loadKg = 37.5, reps = 8),
            log(2, 1, loadKg = 35.0, reps = 10),
            log(2, 2, loadKg = 40.0, reps = 8),
        )
        val dates = mapOf(1L to 1_000L, 2L to 2_000L)
        val summary = WorkoutMetricsCalculator.computeExerciseSummary(
            MetricType.WEIGHT_REPS,
            logs,
            dates,
        )
        assertNotNull(summary)
        assertEquals("40 kg × 8", summary!!.lastValueLabel)
        assertEquals("+2.5 kg", summary.deltaLabel)
        assertEquals("40 kg × 8", summary.prLabel)
    }

    @Test
    fun `computeExerciseSummary handles isometric time delta`() {
        val logs = listOf(
            log(1, 1, MetricType.TIME_ISOMETRIC, durationSec = 45),
            log(2, 1, MetricType.TIME_ISOMETRIC, durationSec = 60),
        )
        val dates = mapOf(1L to 1_000L, 2L to 2_000L)
        val summary = WorkoutMetricsCalculator.computeExerciseSummary(
            MetricType.TIME_ISOMETRIC,
            logs,
            dates,
        )
        assertNotNull(summary)
        assertEquals("60s", summary!!.lastValueLabel)
        assertEquals("+15s", summary.deltaLabel)
        assertEquals("60s", summary.prLabel)
    }

    @Test
    fun `formatKg trims unnecessary decimals`() {
        assertEquals("40", WorkoutMetricsCalculator.formatKg(40.0))
        assertEquals("37.5", WorkoutMetricsCalculator.formatKg(37.5))
        assertEquals("12.25", WorkoutMetricsCalculator.formatKg(12.25))
    }
}
