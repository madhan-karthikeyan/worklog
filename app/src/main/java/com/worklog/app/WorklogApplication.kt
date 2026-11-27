package com.worklog.app

import android.app.Application
import com.worklog.app.platform.AndroidServices
import com.worklog.shared.Repository
import com.worklog.shared.configureAndroid
import com.worklog.shared.openDatabase

class WorklogApplication : Application() {
    override fun onCreate() { super.onCreate(); configureAndroid(this) }
    val services by lazy { AndroidServices(this) }
    val sharedRepository by lazy { Repository(openDatabase(this), services).also { services.repository = it } }
}
