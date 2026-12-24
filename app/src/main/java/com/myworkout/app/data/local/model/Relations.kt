package com.myworkout.app.data.local.model

import androidx.room.Embedded
import androidx.room.Relation
import com.myworkout.app.data.local.entity.ExerciseEntity
import com.myworkout.app.data.local.entity.SessionSetLogEntity
import com.myworkout.app.data.local.entity.SplitExerciseEntity
import com.myworkout.app.data.local.entity.SplitSetOverrideEntity
import com.myworkout.app.data.local.entity.WorkoutSessionEntity

data class SplitExerciseWithDetails(
    @Embedded val splitExercise: SplitExerciseEntity,
    @Relation(parentColumn = "exerciseId", entityColumn = "id")
    val exercise: ExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "splitExerciseId")
    val overrides: List<SplitSetOverrideEntity>,
)

data class SessionWithLogs(
    @Embedded val session: WorkoutSessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    val logs: List<SessionSetLogEntity>,
)

data class SplitStats(
    val splitId: Long,
    val exerciseCount: Int,
    val setCount: Int,
)

data class CompletedLogWithDate(
    @Embedded val log: SessionSetLogEntity,
    val sessionStartedAtMs: Long,
)
