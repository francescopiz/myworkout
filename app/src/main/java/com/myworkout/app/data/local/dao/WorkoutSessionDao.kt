package com.myworkout.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.myworkout.app.data.local.entity.SessionSetLogEntity
import com.myworkout.app.data.local.entity.WorkoutSessionEntity
import com.myworkout.app.data.local.model.CompletedLogWithDate
import com.myworkout.app.data.local.model.SessionWithLogs
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutSessionDao {
    @Query("SELECT * FROM workout_session WHERE isCompleted = 0 ORDER BY startedAtEpochMs DESC LIMIT 1")
    fun observeOpenSession(): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_session WHERE isCompleted = 0 ORDER BY startedAtEpochMs DESC LIMIT 1")
    suspend fun getOpenSession(): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_session WHERE id = :sessionId LIMIT 1")
    fun observeSessionById(sessionId: Long): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_session WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): WorkoutSessionEntity?

    @Transaction
    @Query("SELECT * FROM workout_session WHERE isCompleted = 1 ORDER BY finishedAtEpochMs DESC, startedAtEpochMs DESC")
    fun observeCompletedSessionsWithLogs(): Flow<List<SessionWithLogs>>

    @Transaction
    @Query("SELECT * FROM workout_session WHERE isCompleted = 1 ORDER BY finishedAtEpochMs DESC, startedAtEpochMs DESC LIMIT :limit")
    fun observeRecentCompletedSessionsWithLogs(limit: Int): Flow<List<SessionWithLogs>>

    @Query("SELECT * FROM workout_session ORDER BY id ASC")
    suspend fun getAllSessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM session_set_log ORDER BY id ASC")
    suspend fun getAllSetLogs(): List<SessionSetLogEntity>

    @Query("SELECT * FROM workout_session WHERE isCompleted = 1 AND splitId IN (:splitIds) ORDER BY finishedAtEpochMs DESC, startedAtEpochMs DESC LIMIT 1")
    suspend fun getLastCompletedSessionForSplits(splitIds: List<Long>): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_session WHERE isCompleted = 1 AND splitId IN (:splitIds) ORDER BY finishedAtEpochMs DESC, startedAtEpochMs DESC LIMIT 1")
    fun observeLastCompletedSessionForSplits(splitIds: List<Long>): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_session WHERE isCompleted = 1 AND startedAtEpochMs >= :sinceEpochMs ORDER BY startedAtEpochMs DESC")
    fun observeCompletedSessionsSince(sinceEpochMs: Long): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM session_set_log WHERE sessionId = :sessionId ORDER BY exerciseSortOrder ASC, setNumber ASC, id ASC")
    fun observeLogsForSession(sessionId: Long): Flow<List<SessionSetLogEntity>>

    @Query("SELECT * FROM session_set_log WHERE sessionId = :sessionId ORDER BY exerciseSortOrder ASC, setNumber ASC, id ASC")
    suspend fun getLogsForSession(sessionId: Long): List<SessionSetLogEntity>

    @Query(
        """
        SELECT l.* FROM session_set_log l
        INNER JOIN workout_session s ON s.id = l.sessionId
        WHERE s.isCompleted = 1 AND l.isCompleted = 1 AND l.exerciseId = :exerciseId
        ORDER BY s.startedAtEpochMs DESC, l.setNumber ASC
        """,
    )
    suspend fun getCompletedLogsForExercise(exerciseId: Long): List<SessionSetLogEntity>

    @Query(
        """
        SELECT l.*, s.startedAtEpochMs AS sessionStartedAtMs
        FROM session_set_log l
        INNER JOIN workout_session s ON s.id = l.sessionId
        WHERE s.isCompleted = 1 AND l.isCompleted = 1 AND l.exerciseId IS NOT NULL
        ORDER BY s.startedAtEpochMs DESC, l.setNumber ASC
        """,
    )
    fun observeAllCompletedLogsWithDate(): Flow<List<CompletedLogWithDate>>

    @Query(
        """
        SELECT l.*, s.startedAtEpochMs AS sessionStartedAtMs
        FROM session_set_log l
        INNER JOIN workout_session s ON s.id = l.sessionId
        WHERE s.isCompleted = 1 AND l.isCompleted = 1 AND l.exerciseId IN (:exerciseIds)
        ORDER BY s.startedAtEpochMs DESC, l.setNumber ASC
        """,
    )
    suspend fun getCompletedLogsForExercises(exerciseIds: List<Long>): List<CompletedLogWithDate>

    @Query("UPDATE session_set_log SET loadKg = :loadKg, reps = :reps, durationSec = :durationSec WHERE sessionId = :sessionId AND exerciseSortOrder = :exerciseSortOrder AND setNumber > :afterSetNumber AND isCompleted = 0")
    suspend fun propagateSetValuesToRemaining(
        sessionId: Long,
        exerciseSortOrder: Int,
        afterSetNumber: Int,
        loadKg: Double,
        reps: Int,
        durationSec: Int,
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<WorkoutSessionEntity>): List<Long>

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Delete
    suspend fun deleteSession(session: WorkoutSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: SessionSetLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<SessionSetLogEntity>)

    @Update
    suspend fun updateLog(log: SessionSetLogEntity)

    @Delete
    suspend fun deleteLog(log: SessionSetLogEntity)

    @Query("DELETE FROM session_set_log")
    suspend fun deleteAllSetLogs()

    @Query("DELETE FROM workout_session")
    suspend fun deleteAllSessions()
}
