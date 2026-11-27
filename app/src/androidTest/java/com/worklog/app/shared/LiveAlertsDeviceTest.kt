package com.worklog.app.shared

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.worklog.app.WorklogApplication
import com.worklog.app.platform.SessionNotifications
import com.worklog.shared.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class LiveAlertsDeviceTest {
    @Test fun explicitSessionPostsNotificationAndNativeActionsChangeDatabaseState() = runBlocking {
        val context=ApplicationProvider.getApplicationContext<WorklogApplication>()
        val repository=context.sharedRepository;repository.initialize()
        val arguments=InstrumentationRegistry.getArguments()
        if(arguments.getString("inspectOnly")=="true") {
            repository.dao.sessionList().forEach { row -> InstrumentationRegistry.getInstrumentation().sendStatus(0,Bundle().apply { putString("stream","SESSION_FIXTURE id=${row.id} start=${row.startedAt} state=${row.state} project=${row.projectId}\n") }) }
            return@runBlocking
        }
        arguments.getString("cleanupSessionIds")?.split(',')?.forEach { id ->
            val row=repository.dao.session(id) ?: return@forEach
            require(row.projectId==null && repository.dao.sessionLinks().none { it.sessionId==id }) { "This is not an unlinked test fixture." }
            repository.dao.deleteSession(id)
        }
        assumeTrue("A user session is already active; leave it untouched.",repository.dao.currentSession()==null)
        val keys=listOf("notifications","liveAlerts","dismissedSession")
        val saved=keys.associateWith { repository.dao.preference(it) }
        val manager=context.getSystemService(NotificationManager::class.java)
        var sessionId:String?=null
        try {
            repository.preference("notifications","true");repository.preference("liveAlerts","true");repository.startSession(null)
            val session=repository.dao.currentSession()!!;sessionId=session.id
            SessionNotifications.post(context,repository,1002)
            val posted=manager.activeNotifications.single { it.id==1002 }.notification
            assertTrue(posted.flags and Notification.FLAG_ONGOING_EVENT!=0);assertEquals(4,posted.actions.size)
            assertTrue(posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString().isNotBlank())
            assertTrue(posted.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
            val promoted=if(Build.VERSION.SDK_INT>=36) posted.flags and Notification.FLAG_PROMOTED_ONGOING!=0 else false
            val capable=if(Build.VERSION.SDK_INT>=36) manager.canPostPromotedNotifications() else false
            val characteristics=if(Build.VERSION.SDK_INT>=36) posted.hasPromotableCharacteristics() else false
            InstrumentationRegistry.getInstrumentation().sendStatus(0,Bundle().apply { putString("stream","WORKLOG_LIVE_POC sdk=${Build.VERSION.SDK_INT} capable=$capable characteristics=$characteristics promoted=$promoted ongoing=true actions=4\n") })
            delay(15000)
            posted.actions[2].actionIntent.send()
            withTimeout(8000) { while(repository.dao.session(session.id)?.state!="PAUSED") delay(50) }
            SessionNotifications.post(context,repository,1002)
            val paused=manager.activeNotifications.single { it.id==1002 }.notification
            assertEquals("Worklog · Paused",paused.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            paused.actions[3].actionIntent.send()
            withTimeout(8000) { while(repository.dao.session(session.id)?.state!="ENDED") delay(50) }
            SessionNotifications.post(context,repository,1002);assertTrue(manager.activeNotifications.none { it.id==1002 })
        } finally {
            sessionId?.let { repository.dao.deleteSession(it) }
            saved.forEach { (key,value) -> if(value==null) repository.dao.deletePreference(key) else repository.dao.putPreference(PreferenceRow(key,value)) }
            manager.cancel(1002);manager.cancel(1001)
        }
    }
}
