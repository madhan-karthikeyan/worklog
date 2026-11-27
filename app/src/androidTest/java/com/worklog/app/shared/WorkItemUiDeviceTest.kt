package com.worklog.app.shared

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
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

class WorkItemUiDeviceTest {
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

    @Test fun createProjectTaskAddManualTimeAndCaptureWithoutReplacingExistingQuickDraft() {
        val r = repository()
        runBlocking {
            r.project(null, "Job prep", "")
            val d = r.ensureDraft(); r.saveDraft(d.copy(text = "Keep my unfinished quick note", updatedAt = d.updatedAt + 1))
            r.startSession(r.dao.projectList().single().id)
        }
        compose.setContent { WorklogUi(r) }; waitForText("Save note")
        compose.onNodeWithContentDescription("Projects").performClick()
        compose.onNodeWithText("Work items").performClick(); compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("New work item").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("New work item").performClick()
        compose.onNodeWithText("Work item title").performTextInput("Learn Pandas")
        compose.onNode(hasText("No project") and hasClickAction()).performClick()
        compose.onNode(hasText("Job prep") and hasAnyAncestor(isPopup())).performClick()
        compose.waitForIdle()
        compose.onAllNodes(isPopup()).assertCountEquals(0)
        compose.onNodeWithText("Work item title").assertTextContains("Learn Pandas")
        compose.onNodeWithText("Save work item").performScrollTo().assertIsEnabled().performClick()
        compose.waitForIdle()
        compose.waitUntil(10000) { runBlocking { r.dao.workItemList().size == 1 } }
        val item = runBlocking { r.dao.workItemList().single() }
        waitForText("Add time")
        compose.onNodeWithText("Add time").performScrollTo().performClick()
        compose.onNodeWithText("Duration in minutes").performTextInput("45")
        compose.onNodeWithText("Time note (optional)").performTextInput("Forgot to start the timer")
        compose.onNodeWithText("Save time").performScrollTo().performClick()
        compose.waitForIdle()
        compose.waitUntil(10000) { runBlocking { r.dao.manualTimeList().size == 1 } }
        waitForText("Manual exact: 45 min")
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("Work items").performClick()
        compose.onNodeWithText("Learn Pandas").performClick(); waitForText("Add note")
        compose.onNodeWithText("Add note").performScrollTo().performClick(); waitForText("Save note")
        compose.waitUntil(10000) { compose.onNodeWithTag("capture-note").fetchSemanticsNode().config[SemanticsProperties.EditableText].text.isEmpty() }
        compose.onNodeWithTag("capture-note").performTextInput("Practised groupby and transform")
        compose.onNodeWithText("Save note").performScrollTo().performClick()
        compose.waitForIdle()
        compose.waitUntil(10000) { runBlocking { r.dao.noteList().size == 1 } }
        runBlocking {
            val n = r.dao.noteList().single(); assertEquals("Practised groupby and transform", r.dao.revision(n.currentRevisionId)!!.text); assertNull(r.dao.context(n.id)!!.workItemId); assertEquals(item.projectId, r.dao.context(n.id)!!.projectId)
            assertNotNull(r.dao.context(n.id)!!.sessionId)
            assertEquals("Keep my unfinished quick note", r.dao.draft(QUICK_DRAFT)!!.text)
            assertEquals(2700L, r.dao.manualTimeList().single().durationSeconds); assertEquals("MANUAL_EXACT", r.dao.manualTimeList().single().source)
            assertTrue(r.dao.activityList().isEmpty())
        }
        compose.waitUntil(10000) { compose.onNodeWithTag("capture-note").fetchSemanticsNode().config[SemanticsProperties.EditableText].text == "Keep my unfinished quick note" }
        compose.onNodeWithContentDescription("Journal").performClick()
        compose.onNodeWithText("Search notes and activities").performTextInput("Practised groupby")
        compose.onNodeWithText("Search notes and activities").performImeAction()
        waitForText("Show notes (1)")
        compose.onNodeWithText("Show notes (1)").performScrollClearOf(compose.onNodeWithTag("active-session-controls")).performClick()
        waitForText("Hide notes")
        waitForText("Practised groupby and transform")
        compose.onNodeWithText("Practised groupby and transform").performScrollClearOf(compose.onNodeWithTag("active-session-controls")).assertIsDisplayed()
    }

    @Test fun switchingSessionChangesProjectWithoutAttachingAWorkItem() {
        val r = repository()
        val projects = runBlocking {
            val firstProject = r.project(null, "First project", "")
            val secondProject = r.project(null, "Second project", "")
            r.preference("captureProject", firstProject.id)
            listOf(firstProject, secondProject)
        }
        compose.setContent { WorklogUi(r) }; waitForText("Start session")
        compose.onNodeWithText("Start session").performScrollTo().performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.currentSession()?.let { it.projectId == projects[0].id && it.workItemId == null } == true } }
        val old = runBlocking { r.dao.currentSession()!! }
        compose.onNodeWithTag("active-session-open").performClick()
        waitForText("Active timer")
        compose.onNodeWithText("Change project or work type").performClick()
        compose.onNode(hasText(projects[0].name) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(10000) { compose.onAllNodes(hasText(projects[1].name) and hasAnyAncestor(isPopup())).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText(projects[1].name) and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithText("Stop & switch").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.currentSession()?.let { it.projectId == projects[1].id && it.workItemId == null } == true } }
        runBlocking {
            assertEquals("ENDED", r.dao.session(old.id)!!.state)
            assertEquals(1, r.dao.sessionList().count { it.state == "ACTIVE" })
        }
        compose.onNodeWithTag("active-session-open").performScrollTo().assertIsDisplayed()
    }
}
