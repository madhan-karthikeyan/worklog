package com.worklog.shared
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import java.io.File
fun openDatabase(path: String): WorklogDatabase {
    File(path).absoluteFile.parentFile.mkdirs()
    return Room.databaseBuilder<WorklogDatabase>(path).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8).build()
}
