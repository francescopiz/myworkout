package com.myworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workout_plan")
data class WorkoutPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isActive: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val archivedAtEpochMs: Long? = null,
)
