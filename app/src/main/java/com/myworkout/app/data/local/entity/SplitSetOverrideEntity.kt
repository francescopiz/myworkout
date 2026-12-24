package com.myworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "split_set_override",
    foreignKeys = [
        ForeignKey(
            entity = SplitExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["splitExerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["splitExerciseId", "setNumber"], unique = true)],
)
data class SplitSetOverrideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val splitExerciseId: Long,
    val setNumber: Int,
    val targetLoadKg: Double? = null,
    val targetRepsText: String? = null,
    val targetDurationSec: Int? = null,
)
