package com.worklog.app

import android.app.Application
import com.worklog.app.platform.AndroidServices
import com.worklog.shared.Repository
import com.worklog.shared.configureAndroid
import com.worklog.shared.openDatabase

class WorklogApplication : Application() {
    override fun onCreate() { super.onCreate(); configureAndroid(this) }
    val services by lazy { AndroidServices(this) }
    val profiles by lazy { WorklogProfiles(this) }
    private val repositories = mutableMapOf<String, Repository>()
    val sharedRepository: Repository get() = synchronized(repositories) {
        val profile = profiles.activeId()
        repositories.getOrPut(profile) { Repository(openDatabase(this, getDatabasePath(databaseNameForProfile(profile)).absolutePath), services) }.also { services.repository = it }
    }
    fun closeProfile(id: String) { synchronized(repositories) { repositories.remove(id)?.db?.close() } }
}
