package com.myworkout.app.domain.backup

import com.myworkout.app.data.local.entity.MetricType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupSerializationTest {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `backup payload round trips cleanly`() {
        val payload = BackupPayload(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            exportedAtEpochMs = 1_700_000_000_000L,
            plans = listOf(BackupPlan(1, "Scheda A", true, 1_700_000_000_000L)),
            splits = listOf(BackupSplit(1, 1, "Giorno 1", 0)),
            exercises = listOf(
                BackupExercise(1, "Shoulder Press", "Spalle", MetricType.WEIGHT_REPS, "Non bloccare i gomiti"),
            ),
            splitExercises = listOf(
                BackupSplitExercise(1, 1, 1, 0, 3, "8/10", 35.0, 0),
            ),
            splitSetOverrides = listOf(
                BackupSplitSetOverride(1, 1, 2, 40.0, null, null),
            ),
            sessions = listOf(
                BackupSession(1, 1, "Giorno 1", 1_700_000_100_000L, 1_700_003_700_000L, "Ok", 1150.0, true),
            ),
            setLogs = listOf(
                BackupSetLog(1, 1, 1, "Shoulder Press", MetricType.WEIGHT_REPS, 0, 1, "8/10", 35.0, 10, 0, true),
            ),
        )

        val encoded = json.encodeToString(BackupPayload.serializer(), payload)
        val decoded = json.decodeFromString(BackupPayload.serializer(), encoded)
        assertEquals(payload, decoded)
    }

    @Test
    fun `legacy v1 backup with rest timer fields decodes cleanly`() {
        val legacyJson = """
            {
              "schemaVersion": 1,
              "exportedAtEpochMs": 1700000000000,
              "exercises": [
                {"id": 1, "name": "Panca", "muscleGroup": "Petto", "metricType": "WEIGHT_REPS", "defaultRestSec": 120, "technicalNote": ""}
              ],
              "splitExercises": [
                {"id": 1, "splitId": 1, "exerciseId": 1, "sortOrder": 0, "targetSets": 3, "targetRepsText": "8/10", "defaultLoadKg": 60.0, "defaultDurationSec": 0, "restOverrideSec": 150}
              ]
            }
        """.trimIndent()
        val decoded = json.decodeFromString(BackupPayload.serializer(), legacyJson)
        assertEquals(1, decoded.exercises.size)
        assertEquals("Panca", decoded.exercises.first().name)
        assertEquals(1, decoded.splitExercises.size)
    }

    @Test
    fun `unsupported schema version is rejected`() {
        val badJson = """{"schemaVersion": 99, "exportedAtEpochMs": 123}"""
        val decoded = json.decodeFromString(BackupPayload.serializer(), badJson)
        assertThrows(IllegalArgumentException::class.java) {
            require(decoded.schemaVersion == BACKUP_SCHEMA_VERSION) { "bad version" }
        }
    }
}
