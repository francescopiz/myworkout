package com.myworkout.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.myworkout.app.data.local.entity.SplitExerciseEntity
import com.myworkout.app.data.local.entity.SplitSetOverrideEntity
import com.myworkout.app.data.local.model.SplitExerciseWithDetails
import com.myworkout.app.data.local.model.SplitStats
import kotlinx.coroutines.flow.Flow

@Dao
interface SplitExerciseDao {
    @Transaction
    @Query("SELECT * FROM split_exercise WHERE splitId = :splitId ORDER BY sortOrder ASC, id ASC")
    fun observeSplitExercisesWithDetails(splitId: Long): Flow<List<SplitExerciseWithDetails>>

    @Transaction
    @Query(
        """
        SELECT se.* FROM split_exercise se
        INNER JOIN workout_split ws ON ws.id = se.splitId
        WHERE ws.planId = :planId
        ORDER BY se.splitId ASC, se.sortOrder ASC, se.id ASC
        """,
    )
    fun observeSplitExercisesForPlan(planId: Long): Flow<List<SplitExerciseWithDetails>>

    @Transaction
    @Query("SELECT * FROM split_exercise WHERE splitId = :splitId ORDER BY sortOrder ASC, id ASC")
    suspend fun getSplitExercisesWithDetails(splitId: Long): List<SplitExerciseWithDetails>

    @Query("SELECT * FROM split_exercise ORDER BY splitId ASC, sortOrder ASC, id ASC")
    suspend fun getAllSplitExercises(): List<SplitExerciseEntity>

    @Query("SELECT * FROM split_set_override ORDER BY splitExerciseId ASC, setNumber ASC")
    suspend fun getAllOverrides(): List<SplitSetOverrideEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM split_exercise WHERE splitId = :splitId")
    suspend fun nextSortOrder(splitId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SplitExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SplitExerciseEntity>): List<Long>

    @Update
    suspend fun update(entity: SplitExerciseEntity)

    @Delete
    suspend fun delete(entity: SplitExerciseEntity)

    @Query("DELETE FROM split_set_override WHERE splitExerciseId = :splitExerciseId")
    suspend fun deleteOverridesFor(splitExerciseId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOverride(override: SplitSetOverrideEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOverrides(overrides: List<SplitSetOverrideEntity>)

    @Transaction
    suspend fun replaceOverrides(splitExerciseId: Long, overrides: List<SplitSetOverrideEntity>) {
        deleteOverridesFor(splitExerciseId)
        if (overrides.isNotEmpty()) {
            insertOverrides(overrides.map { it.copy(id = 0, splitExerciseId = splitExerciseId) })
        }
    }

    @Transaction
    suspend fun moveSplitExercise(splitId: Long, splitExerciseId: Long, direction: Int) {
        val items = getSplitExercisesWithDetails(splitId)
            .map { it.splitExercise }
            .sortedBy { it.sortOrder }
            .toMutableList()
        val index = items.indexOfFirst { it.id == splitExerciseId }
        val target = index + direction
        if (index == -1 || target !in items.indices) return
        val item = items.removeAt(index)
        items.add(target, item)
        items.forEachIndexed { idx, se ->
            if (se.sortOrder != idx) update(se.copy(sortOrder = idx))
        }
    }

    @Query(
        """
        SELECT splitId, COUNT(*) AS exerciseCount, COALESCE(SUM(targetSets), 0) AS setCount
        FROM split_exercise
        GROUP BY splitId
        """,
    )
    fun observeAllSplitStats(): Flow<List<SplitStats>>

    @Query("DELETE FROM split_set_override")
    suspend fun deleteAllOverrides()

    @Query("DELETE FROM split_exercise")
    suspend fun deleteAllSplitExercises()
}
