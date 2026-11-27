package com.worklog.app.shared

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.pm.ShortcutManager
import android.os.Process
import android.view.LayoutInflater
import android.widget.TextView
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.worklog.app.R
import com.worklog.app.platform.EntryActions
import com.worklog.app.platform.WorklogWidget
import com.worklog.shared.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Entry routing logic uses only in-memory sessions. No real user timer is started or changed. */
class AndroidEntryDeviceTest {
    private class Fixture : AutoCloseable {
        val context: Context = ApplicationProvider.getApplicationContext()
        val database = Room.inMemoryDatabaseBuilder<WorklogDatabase>(context)
            .setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        val repository = Repository(database, object : PlatformServices {
            override val platformName = "isolated Android entry test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        })
        override fun close() = database.close()
    }

    @Test fun openingActiveEntryWithoutTimerDoesNotStartOne() = runBlocking<Unit> {
        Fixture().use { f ->
            assertEquals(EntryActions.TimerResult.OPENED, EntryActions.timer(f.repository, false))
            assertNull(f.repository.dao.currentSession())
            assertTrue(f.repository.dao.sessionList().isEmpty())
            assertTrue(f.repository.dao.intervals().isEmpty())
        }
    }

    @Test fun repeatedConcurrentStartAndResumeActionsKeepSingleTimerAndOneNewInterval() = runBlocking<Unit> {
        Fixture().use { f ->
            coroutineScope { repeat(20) { launch(Dispatchers.Default) { EntryActions.timer(f.repository, true) } } }
            val first = f.repository.dao.currentSession()!!
            assertEquals("ACTIVE", first.state); assertNull(first.projectId)
            assertEquals(1, f.repository.dao.sessionList().size)
            assertEquals(1, f.repository.dao.intervals().size)
            f.repository.changeSession(first.id, "pause", first.revision)
            coroutineScope { repeat(20) { launch(Dispatchers.Default) { EntryActions.timer(f.repository, true) } } }
            val resumed = f.repository.dao.currentSession()!!
            assertEquals(first.id, resumed.id); assertEquals("ACTIVE", resumed.state)
            assertEquals(1, f.repository.dao.sessionList().size)
            assertEquals(2, f.repository.dao.intervals().size)
            assertEquals(1, f.repository.dao.intervals().count { it.endedMono == null })
        }
    }

    @Test fun entryPreservesExistingProjectAndDraftAndOpenActionDoesNotResumePause() = runBlocking<Unit> {
        Fixture().use { f ->
            val r = f.repository; r.initialize()
            r.project(null, "Synthetic scoped work", "")
            val project = r.dao.projectList().single()
            val draft = r.ensureDraft()
            val saved = r.saveDraft(draft.copy(text = "Synthetic unfinished draft", projectId = project.id, updatedAt = draft.updatedAt + 1))
            val session = r.startSession(project.id)
            r.changeSession(session.id, "pause", session.revision)
            val paused = r.dao.currentSession()!!
            assertEquals(EntryActions.TimerResult.OPENED, EntryActions.timer(r, false))
            assertEquals(paused, r.dao.currentSession())
            assertEquals(EntryActions.TimerResult.RESUMED, EntryActions.timer(r, true))
            assertEquals(project.id, r.dao.currentSession()!!.projectId)
            assertEquals(session.id, r.dao.currentSession()!!.id)
            assertEquals(saved, r.dao.draft(QUICK_DRAFT))
            assertTrue(r.dao.noteList().isEmpty())
        }
    }

    @Test fun interruptedOrRecoveryFlaggedSessionNeedsUserReviewRatherThanAutomaticResume() = runBlocking<Unit> {
        Fixture().use { f ->
            val r = f.repository; r.initialize()
            val original = r.startSession(null)
            r.changeSession(original.id, "pause", original.revision)
            val paused = r.dao.currentSession()!!
            for (state in listOf("INTERRUPTED", "PAUSED")) {
                val uncertain = paused.copy(state = state, recoveryRequired = true, revision = paused.revision + 1)
                r.dao.putSession(uncertain)
                val intervals = r.dao.intervals()
                assertEquals(EntryActions.TimerResult.NEEDS_RECOVERY, EntryActions.timer(r, true))
                assertEquals(uncertain, r.dao.currentSession())
                assertEquals(intervals, r.dao.intervals())
            }
            assertEquals(1, r.dao.sessionList().size)
        }
    }

    @Test fun launcherShortcutsAndPrivateStaticWidgetAreRegisteredWithExplicitActions() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val shortcuts = context.getSystemService(ShortcutManager::class.java).manifestShortcuts.associateBy { it.id }
        val expected = mapOf("quick_note" to EntryActions.CAPTURE, "start_timer" to EntryActions.START_OR_RESUME_TIMER, "active_session" to EntryActions.OPEN_ACTIVE_SESSION)
        for ((id, action) in expected) {
            val shortcut = shortcuts[id] ?: error("Missing Worklog shortcut $id")
            val intent = shortcut.intent!!
            assertEquals(action, intent.action)
            assertEquals("com.worklog.app.MainActivity", intent.component!!.className)
            assertEquals(context.packageName, intent.component!!.packageName)
        }
        val provider = AppWidgetManager.getInstance(context)
            .getInstalledProvidersForPackage(context.packageName, Process.myUserHandle())
            .single { it.provider.className == WorklogWidget::class.java.name }
        assertEquals(0, provider.updatePeriodMillis)
        assertEquals(R.layout.worklog_widget, provider.initialLayout)
        val view = LayoutInflater.from(context).inflate(R.layout.worklog_widget, null)
        assertEquals("Worklog", view.findViewById<TextView>(R.id.widget_title).text.toString())
        assertEquals("Quick note", view.findViewById<TextView>(R.id.widget_capture).text.toString())
        assertEquals("Start/resume", view.findViewById<TextView>(R.id.widget_timer).text.toString())
        assertEquals("Attach", view.findViewById<TextView>(R.id.widget_attach).text.toString())
    }
}
