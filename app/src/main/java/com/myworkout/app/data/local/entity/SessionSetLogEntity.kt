package com.myworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "session_set_log",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("sessionId"),
        Index("exerciseId"),
        Index("completedAtEpochMs"),
    ],
)
data class SessionSetLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long?,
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
