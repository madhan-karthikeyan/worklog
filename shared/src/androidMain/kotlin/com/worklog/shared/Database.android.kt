package com.worklog.shared
import android.content.Context
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
fun openDatabase(context: Context, path: String = context.getDatabasePath("worklog.db").absolutePath): WorklogDatabase = Room.databaseBuilder<WorklogDatabase>(context.applicationContext, path)
    .setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8).build()
