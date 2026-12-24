package com.myworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "exercise",
    indices = [Index("name"), Index("muscleGroup")],
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscleGroup: String,
    val metricType: MetricType = MetricType.WEIGHT_REPS,
    val technicalNote: String = "",
)
