package com.myworkout.app

import android.content.Context
import com.myworkout.app.data.WorkoutRepository
import com.myworkout.app.data.local.AppDatabase
import com.myworkout.app.data.preferences.UserPreferencesRepository
import com.myworkout.app.domain.backup.ExportImportManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.create(appContext) }
    val repository: WorkoutRepository by lazy { WorkoutRepository(database) }
    val preferences: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val exportImportManager: ExportImportManager by lazy { ExportImportManager(database) }
}
