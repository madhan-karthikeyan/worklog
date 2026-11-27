package com.worklog.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.worklog.app.data.local.dao.ProjectDao
import com.worklog.app.data.local.dao.WorkEntryDao
import com.worklog.app.data.local.entity.ProjectEntity
import com.worklog.app.data.local.entity.WorkEntryEntity

@Database(entities = [ProjectEntity::class, WorkEntryEntity::class], version = 1, exportSchema = true)
abstract class WorklogDatabase : RoomDatabase() {
    abstract fun projects(): ProjectDao
    abstract fun entries(): WorkEntryDao
}

