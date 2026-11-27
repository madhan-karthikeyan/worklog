package com.worklog.app.shared

import android.content.Context
import androidx.compose.runtime.key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.worklog.shared.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/** All records/timers are isolated from the user's journal and notifications. */
class SessionReviewUiDeviceTest {
    private val compose = createComposeRule()
    private var opened: WorklogDatabase? = null
    @get:Rule val lifecycle = RuleChain.outerRule(object : ExternalResource() { override fun after() { opened?.close() } }).around(compose)
    private fun repository(): Repository {
        val db = Room.inMemoryDatabaseBuilder<WorklogDatabase>(ApplicationProvider.getApplicationContext<Context>()).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build(); opened = db
        return Repository(db, object : PlatformServices {
            override val platformName = "test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        }).also { runBlocking { it.initialize() } }
    }
    private fun waitForText(text: String) = compose.waitUntil(10000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun seed(r: Repository, interrupted: Boolean = false): SessionRow = runBlocking {
        val start = dayBounds(shiftDate(today(), -1)).first + 9 * 3_600_000
        val session = SessionRow(newId(), null, if (interrupted) "INTERRUPTED" else "ENDED", start, if (interrupted) null else start + 1_200_000, 1_200_000, "test-previous-boot", null, 3, interrupted)
        r.dao.putSession(session); r.dao.putInterval(SessionIntervalRow(newId(), session.id, session.bootId, start, 1000, start + 1_200_000, 1_201_000, 1_201_000, interrupted)); session
    }

    @Test fun earlierEndSummaryExclusionAndRestoreKeepOriginalTimerAndReviewHistory() {
        val r = repository(); val session = seed(r)
        compose.setContent { WorklogUi(r) }; waitForText("Time entries")
        compose.onNodeWithText("Time entries").performScrollTo().performClick()
        compose.onNodeWithText("Range: This week").performClick()
        compose.onNode(hasText("All time") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithTag("time-session-${session.id}").performScrollTo().performClick(); waitForText("Session detail")
        compose.onNodeWithText("Session summary (optional)").performTextInput("Fixed missing validation")
        compose.onNode(isToggleable() and hasAnyAncestor(isDialog())).performScrollTo().performClick()
        compose.onNodeWithText("End time HH:mm:ss").performTextReplacement("09:10:00")
        compose.onNodeWithText("Save session review").performScrollTo().performClick(); compose.waitForIdle()
        compose.waitUntil(10000) { runBlocking { r.dao.sessionReviewList().size == 1 } }
        waitForText("Included timer time: 0:10:00")
        compose.onNodeWithText("Exclude accidental session").performScrollTo().performClick()
        compose.onNodeWithText("Exclude timer").performClick(); compose.waitForIdle()
        compose.waitUntil(10000) { runBlocking { r.dao.sessionReviewList().size == 2 } }
        waitForText("Excluded from time totals")
        compose.onNodeWithText("Restore recorded time").performScrollTo().performClick()
        compose.onNodeWithText("Restore timer").performClick(); compose.waitForIdle()
        compose.waitUntil(10000) { runBlocking { r.dao.sessionReviewList().size == 3 } }
        waitForText("Included timer time: 0:20:00")
        compose.onNodeWithText("Session review history").performScrollTo().performClick()
        compose.onNodeWithText("Revision 1 · Earlier end time").performScrollTo().assertIsDisplayed()
        runBlocking {
            assertEquals(session, r.dao.session(session.id)); assertEquals(1_201_000L, r.dao.intervals().single().endedMono)
            assertEquals("Fixed missing validation", r.dao.sessionReviewList().first().summary)
            assertTrue(r.dao.sessionReviewList().find { it.sequence == 2 }!!.excluded)
        }
    }

    @Test fun interruptedSessionCanBeStoppedAndExcludedWithoutCountingUnknownTime() {
        val r = repository(); val session = seed(r, true)
        compose.setContent { WorklogUi(r) }; waitForText("Review interrupted session")
        compose.onNodeWithText("Review interrupted session").performClick(); waitForText("Resume from now")
        compose.onNodeWithText("Exclude accidental session").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        runBlocking { assertEquals(session, r.dao.currentSession()); assertTrue(r.dao.sessionReviewList().isEmpty()) }
        compose.onNodeWithText("Exclude accidental session").performScrollTo().performClick()
        compose.onNodeWithText("Stop & exclude").performClick(); compose.waitForIdle()
        compose.waitUntil(10000) { runBlocking { r.dao.currentSession() == null } }
        waitForText("Excluded from time totals")
        runBlocking {
            assertEquals("ENDED", r.dao.session(session.id)!!.state)
            assertEquals(1_200_000L, r.dao.session(session.id)!!.knownActiveMs)
            assertTrue(r.dao.sessionReviewList().single().excluded)
        }
    }

    @Test fun stoppingWithAnUnsentNoteRequiresSavingItIntoThatSession() {
        val r = repository()
        val session = runBlocking {
            r.project(null, "Pipeline", "")
            val project = r.dao.projectList().single()
            val type = r.dao.workTypeList().first { it.name == "Debug" }
            r.startSession(project.id, null, type.id)
        }
        compose.setContent { key(r) { WorklogUi(r) } }; waitForText("Save note")
        compose.onNodeWithTag("capture-note").performTextInput("Keep my unfinished quick note")
        compose.onNodeWithContentDescription("Stop session").performClick(); waitForText("Save note & stop")
        compose.onNodeWithText("Save note & stop").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.session(session.id)?.state == "ENDED" && r.dao.noteList().size == 1 } }
        waitForText("Review session")
        val note = runBlocking { r.dao.noteList().single() }
        assertEquals(session.id, runBlocking { r.dao.context(note.id)!!.sessionId })
        runBlocking { assertEquals("ENDED", r.dao.session(session.id)!!.state) }
        compose.onNodeWithText("Review session").performClick(); waitForText("Session detail")
        compose.onNodeWithText("Session summary (optional)").performTextInput("Found missing header")
        compose.onNodeWithText("Save session review").performScrollTo().performClick(); compose.waitForIdle()
        compose.waitUntil(10000) { runBlocking { r.dao.sessionReviewList().size == 1 } }
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Session review saved.").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithContentDescription("Home").assertIsSelected()
        compose.onNodeWithContentDescription("Journal").performClick()
        compose.onNodeWithText("Show notes (1)").performScrollTo().performClick()
        compose.onNodeWithText("Keep my unfinished quick note").performScrollTo().assertIsDisplayed()
        runBlocking { assertEquals(session.projectId,r.dao.context(note.id)!!.projectId); assertEquals(session.workTypeId,r.dao.context(note.id)!!.workTypeId) }
    }
}
