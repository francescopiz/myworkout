package com.myworkout.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.myworkout.app.data.local.dao.ExerciseDao
import com.myworkout.app.data.local.dao.SplitExerciseDao
import com.myworkout.app.data.local.dao.WorkoutPlanDao
import com.myworkout.app.data.local.dao.WorkoutSessionDao
import com.myworkout.app.data.local.entity.ExerciseEntity
import com.myworkout.app.data.local.entity.SessionSetLogEntity
import com.myworkout.app.data.local.entity.SplitExerciseEntity
import com.myworkout.app.data.local.entity.SplitSetOverrideEntity
import com.myworkout.app.data.local.entity.WorkoutPlanEntity
import com.myworkout.app.data.local.entity.WorkoutSessionEntity
import com.myworkout.app.data.local.entity.WorkoutSplitEntity

@Database(
    entities = [
        WorkoutPlanEntity::class,
        WorkoutSplitEntity::class,
        ExerciseEntity::class,
        SplitExerciseEntity::class,
        SplitSetOverrideEntity::class,
        WorkoutSessionEntity::class,
        SessionSetLogEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun workoutPlanDao(): WorkoutPlanDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun splitExerciseDao(): SplitExerciseDao
    abstract fun workoutSessionDao(): WorkoutSessionDao

    companion object {
        private const val DB_NAME = "myworkout.db"

        /**
         * Drops rest-timer columns cleanly (SQLite 3.35+ supports ALTER TABLE DROP COLUMN;
         * minSdk is 35 which ships SQLite 3.44+).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise DROP COLUMN defaultRestSec")
                db.execSQL("ALTER TABLE split_exercise DROP COLUMN restOverrideSec")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
