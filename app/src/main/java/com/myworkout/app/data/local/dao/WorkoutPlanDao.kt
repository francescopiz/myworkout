package com.myworkout.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.myworkout.app.data.local.entity.WorkoutPlanEntity
import com.myworkout.app.data.local.entity.WorkoutSplitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutPlanDao {
    @Query("SELECT * FROM workout_plan ORDER BY isActive DESC, createdAtEpochMs DESC")
    fun observeAllPlans(): Flow<List<WorkoutPlanEntity>>

    @Query("SELECT * FROM workout_plan WHERE isActive = 1 LIMIT 1")
    fun observeActivePlan(): Flow<WorkoutPlanEntity?>

    @Query("SELECT * FROM workout_plan WHERE isActive = 1 LIMIT 1")
    suspend fun getActivePlan(): WorkoutPlanEntity?

    @Query("SELECT * FROM workout_plan ORDER BY id ASC")
    suspend fun getAllPlans(): List<WorkoutPlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: WorkoutPlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlans(plans: List<WorkoutPlanEntity>): List<Long>

    @Update
    suspend fun updatePlan(plan: WorkoutPlanEntity)

    @Delete
    suspend fun deletePlan(plan: WorkoutPlanEntity)

    @Query("UPDATE workout_plan SET isActive = 0")
    suspend fun deactivateAllPlans()

    @Query("UPDATE workout_plan SET isActive = 1, archivedAtEpochMs = NULL WHERE id = :planId")
    suspend fun activatePlanById(planId: Long)

    @Query("UPDATE workout_plan SET isActive = 0, archivedAtEpochMs = :archivedAt WHERE id = :planId")
    suspend fun archivePlanById(planId: Long, archivedAt: Long)

    @Transaction
    suspend fun setActivePlan(planId: Long) {
        deactivateAllPlans()
        activatePlanById(planId)
    }

    @Transaction
    suspend fun createPlanWithDefaultSplits(
        name: String,
        splitNames: List<String>,
        makeActive: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): Long {
        if (makeActive) deactivateAllPlans()
        val planId = insertPlan(
            WorkoutPlanEntity(
                name = name.trim(),
                isActive = makeActive,
                createdAtEpochMs = nowMs,
            ),
        )
        splitNames.forEachIndexed { index, splitName ->
            insertSplit(
                WorkoutSplitEntity(
                    planId = planId,
                    name = splitName.trim(),
                    sortOrder = index,
                ),
            )
        }
        return planId
    }

    // Splits
    @Query("SELECT * FROM workout_split WHERE planId = :planId ORDER BY sortOrder ASC, id ASC")
    fun observeSplitsForPlan(planId: Long): Flow<List<WorkoutSplitEntity>>

    @Query("SELECT * FROM workout_split WHERE planId = :planId ORDER BY sortOrder ASC, id ASC")
    suspend fun getSplitsForPlan(planId: Long): List<WorkoutSplitEntity>

    @Query("SELECT * FROM workout_split ORDER BY planId ASC, sortOrder ASC, id ASC")
    suspend fun getAllSplits(): List<WorkoutSplitEntity>

    @Query("SELECT * FROM workout_split WHERE id = :splitId LIMIT 1")
    fun observeSplitById(splitId: Long): Flow<WorkoutSplitEntity?>

    @Query("SELECT * FROM workout_split WHERE id = :splitId LIMIT 1")
    suspend fun getSplitById(splitId: Long): WorkoutSplitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplit(split: WorkoutSplitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplits(splits: List<WorkoutSplitEntity>): List<Long>

    @Update
    suspend fun updateSplit(split: WorkoutSplitEntity)

    @Delete
    suspend fun deleteSplit(split: WorkoutSplitEntity)

    @Query("DELETE FROM workout_split")
    suspend fun deleteAllSplits()

    @Query("DELETE FROM workout_plan")
    suspend fun deleteAllPlans()
}
