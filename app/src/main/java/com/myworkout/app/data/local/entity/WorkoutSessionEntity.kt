package com.myworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "workout_session",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSplitEntity::class,
            parentColumns = ["id"],
            childColumns = ["splitId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("splitId"), Index("startedAtEpochMs"), Index("isCompleted")],
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val splitId: Long?,
    val splitNameSnapshot: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long? = null,
    val sessionNote: String = "",
    val totalVolumeKg: Double = 0.0,
    val isCompleted: Boolean = false,
)
