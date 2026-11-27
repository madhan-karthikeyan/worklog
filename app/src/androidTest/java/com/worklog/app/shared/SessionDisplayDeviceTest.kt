package com.worklog.app.shared

import android.app.Notification
import android.app.NotificationManager
import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.worklog.app.platform.SessionNotifications
import com.worklog.shared.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assume.assumeTrue
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/** Isolated journal: never pause, stop or replace the user's actual session. */
class SessionDisplayDeviceTest {
    private val compose = createComposeRule()
    private var opened: WorklogDatabase? = null
    @get:Rule val lifecycle = RuleChain.outerRule(object : ExternalResource() { override fun after() { opened?.close() } }).around(compose)
    private fun repository(): Repository {
        val db = Room.inMemoryDatabaseBuilder<WorklogDatabase>(ApplicationProvider.getApplicationContext<Context>())
            .setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        opened = db
        return Repository(db, object : PlatformServices {
            override val platformName = "test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        }).also { runBlocking { it.initialize() } }
    }
    private fun displayed() = compose.onNodeWithTag("session-elapsed", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].single().text
    private fun seconds(value: String): Long = value.split(':').map(String::toLong).let { it[0] * 3600 + it[1] * 60 + it[2] }

    @Test fun dashboardTicksWithoutDatabaseMutationsAndFreezesWhilePaused() {
        val r = repository()
        runBlocking { r.startSession(null) }
        compose.setContent { WorklogUi(r) }
        compose.waitUntil(10000) { compose.onAllNodesWithTag("session-elapsed", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("session-elapsed", useUnmergedTree = true)
        val initial = displayed()
        val saved = runBlocking { r.dao.currentSession()!! }
        compose.waitUntil(6000) { seconds(displayed()) >= seconds(initial) + 2 }
        // No pause/play or database checkpoint caused those redraws.
        assertEquals(saved, runBlocking { r.dao.currentSession() })
        compose.onNodeWithContentDescription("Pause session").performClick()
        compose.waitUntil(5000) { runBlocking { r.dao.currentSession()?.state == "PAUSED" } }
        compose.waitForIdle()
        val paused = displayed()
        Thread.sleep(2100)
        compose.waitForIdle()
        assertEquals(paused, displayed())
        compose.onNodeWithContentDescription("Resume session").performClick()
        compose.waitUntil(6000) { seconds(displayed()) > seconds(paused) }
        compose.onNodeWithContentDescription("Journal").performClick()
        Thread.sleep(1200)
        compose.onNodeWithContentDescription("Home").performClick()
        compose.onNodeWithTag("session-elapsed", useUnmergedTree = true)
        assertTrue(seconds(displayed()) > seconds(paused))
    }

    @Test fun notificationUsesSystemChronometerRequestsPromotionAndSupportsExplicitRedisplay() = runBlocking {
        val r = repository()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(NotificationManager::class.java)
        assumeTrue(
            "Grant Worklog's Android notification permission before checking the posted notification.",
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) &&
                manager.areNotificationsEnabled(),
        )
        val id = 1003
        try {
            r.preference("liveAlerts", "true")
            r.project(null, "Synthetic project name must not appear in preview", "")
            val project = r.dao.projectList().single()
            val workType = r.dao.workTypeList().first { it.name == "Debug" }
            r.startSession(project.id, workTypeId = workType.id)
            val session = r.dao.currentSession()!!
            r.preference("dismissedSession", session.id)
            r.showSessionNotification()
            assertNull(r.dao.preference("dismissedSession"))
            SessionNotifications.post(context, r, id)
            delay(800)
            val active = manager.activeNotifications.single { it.id == id }.notification
            assertEquals("Debug", active.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            assertNull("The running preview contains only the work type and system timer.", active.extras.getCharSequence(Notification.EXTRA_TEXT))
            assertTrue(active.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
            assertTrue(active.flags and Notification.FLAG_ONGOING_EVENT != 0)
            assertFalse("Active notification text must not contain a frozen elapsed-time snapshot.", active.extras.getCharSequence(Notification.EXTRA_TEXT).toString().startsWith("0:00"))
            assertEquals(4, active.actions.size)
            assertEquals(listOf("Timer", "Add entry", "Pause", "End"), active.actions.map { it.title.toString() })
            assertEquals(Notification.VISIBILITY_PRIVATE, active.visibility)
            if (Build.VERSION.SDK_INT >= 36) {
                assertNull("The Live Alert chip should use the system chronometer, not a frozen text snapshot.", active.shortCriticalText)
                assertTrue("Running stopwatch must be eligible for promotion", active.hasPromotableCharacteristics())
                val chronometerStart = active.`when`
                delay(32_000)
                val refreshed = manager.activeNotifications.single { it.id == id }.notification
                assertTrue(refreshed.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
                assertNull(refreshed.shortCriticalText)
                assertEquals("The system chronometer must remain anchored without app reposts.", chronometerStart, refreshed.`when`)
                assertTrue("The system-owned chronometer should remain active beyond the old preview refresh interval.", System.currentTimeMillis() - refreshed.`when` >= 30_000)
                if (InstrumentationRegistry.getArguments().getString("holdLiveAlertForVisualCheck") == "true") delay(60_000)
                InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply {
                    putString("stream", "SESSION_ALERT sdk=${Build.VERSION.SDK_INT} capable=${manager.canPostPromotedNotifications()} eligible=${refreshed.hasPromotableCharacteristics()} promoted=${refreshed.flags and Notification.FLAG_PROMOTED_ONGOING != 0} chronometer=true staticPreview=${refreshed.shortCriticalText}\n")
                })
            }
            r.changeSession(session.id, "pause", session.revision)
            SessionNotifications.post(context, r, id)
            val paused = manager.activeNotifications.single { it.id == id }.notification
            assertFalse(paused.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
            assertEquals("Resume", paused.actions[2].title.toString())
            r.preference("dismissedSession", session.id)
            SessionNotifications.post(context, r, id)
            withTimeout(3_000) {
                while (manager.activeNotifications.any { it.id == id }) delay(50)
            }
            assertTrue(manager.activeNotifications.none { it.id == id })
            r.changeSession(session.id, "resume", r.dao.currentSession()!!.revision)
            assertNull(r.dao.preference("dismissedSession"))
            SessionNotifications.post(context, r, id)
            assertTrue(manager.activeNotifications.any { it.id == id })
            r.preference("notifications", "false")
            SessionNotifications.post(context, r, id)
            withTimeout(3_000) {
                while (manager.activeNotifications.any { it.id == id }) delay(50)
            }
            assertTrue(manager.activeNotifications.none { it.id == id })
        } finally { manager.cancel(id) }
    }
}
