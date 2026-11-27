package com.worklog.app.shared

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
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
import java.io.File

/** Synthetic in-memory journal only; does not control the user's actual timer or notes. */
class DailyFrictionUiDeviceTest {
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
    private fun waitText(text: String) = compose.waitUntil(10000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun waitDescription(description: String) = compose.waitUntil(10000) { compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() }
    private fun waitNotes(r: Repository, count: Int) { compose.waitForIdle(); compose.waitUntil(10000) { runBlocking { r.dao.noteList().size == count } } }
    private fun popup(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isPopup()))

    @Test fun composerIsStableOptionalAndConfirmationDoesNotBlockOpeningTheSavedNote() {
        val r = repository(); runBlocking { r.startSession(null) }
        compose.setContent { WorklogUi(r) }; waitText("Save note")
        compose.onAllNodesWithText("No project").assertCountEquals(0)
        compose.onAllNodesWithText("Templates").assertCountEquals(0)
        val top = compose.onNodeWithTag("capture-note").fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithTag("capture-note").performTextInput("Investigated retry handling")
        compose.waitForIdle()
        assertEquals(top, compose.onNodeWithTag("capture-note").fetchSemanticsNode().boundsInRoot.top, 2f)
        compose.onNodeWithText("Save note").performScrollTo().performClick(); waitNotes(r,1)
        val note = runBlocking { r.dao.noteList().single() }
        compose.onNodeWithTag("capture-confirmation").assertExists()
        compose.onNodeWithText("Open note").performClick()
        try { waitText("Saved note") } catch (failure: ComposeTimeoutException) {
            val state = runBlocking { "notes=${r.dao.noteList().map { it.id }} revisions=${r.dao.revisionList().map { it.noteId to it.id }}" }
            throw AssertionError("Open note did not show detail: $state\n${compose.onRoot().printToString()}", failure)
        }
        compose.onNodeWithText("Set up optional AI").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Organise with local model").assertCountEquals(0)
        compose.onNodeWithContentDescription("Close").performClick()
        runBlocking { r.saveActivity(null,note.currentRevisionId,null,null,today(),ActivityData(title="Structured title"),"","EXACT") }
        compose.waitForIdle()
        compose.onNodeWithTag("note-${note.id}").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Investigated retry handling").assertIsDisplayed()
    }

    @Test fun staleDraftContextCannotOverrideTheRunningSessionsContext() {
        val r = repository()
        runBlocking {
            r.project(null,"Job prep",""); val p = r.dao.projectList().single(); val type = r.dao.workTypeList().first { it.name=="Learn" }; val item = r.saveWorkItem(null,p.id,"Learn Pandas")
            r.startSession(p.id, null, type.id)
            val d = r.ensureDraft(); r.saveDraft(d.copy(projectId=null,workItemId=item.id,workTypeId=null,updatedAt=d.updatedAt+1))
        }
        compose.setContent { WorklogUi(r) }; waitText("Save note")
        compose.onNodeWithTag("capture-note").performTextInput("Unassigned work update")
        compose.onNodeWithText("Save note").performScrollTo().performClick(); waitNotes(r,1)
        runBlocking { val c=r.dao.context(r.dao.noteList().single().id)!!;assertEquals(r.dao.projectList().single().id,c.projectId);assertNull(c.workItemId);assertEquals(r.dao.workTypeList().first { it.name=="Learn" }.id,c.workTypeId);assertEquals(r.dao.sessionList().single().id,c.sessionId);assertEquals(1,r.dao.workItemList().size) }
    }

    @Test fun sessionSetupGatesCaptureAndJournalExpandsSessionNotes() {
        val r = repository()
        val (project, type) = runBlocking {
        r.project(null, "Synthetic project", "")
        val project = r.dao.projectList().single()
        val type = r.dao.workTypeList().first { it.name == "Learn" }
        project to type
        }
        runBlocking { r.preference("captureType", r.dao.workTypeList().first { it.name == "Research" }.id) }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onAllNodesWithText("Research").assertCountEquals(0)
        compose.onNodeWithTag("capture-note").assertDoesNotExist()
        compose.onNodeWithTag("timer-work-context").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Start session").assertIsEnabled()

        compose.onNode(hasText("No project") and hasClickAction() and hasAnyAncestor(hasTestTag("timer-work-context"))).performClick()
        popup(project.name).performClick()
        compose.onNode(hasText("Working on") and hasClickAction() and hasAnyAncestor(hasTestTag("timer-work-context"))).performClick()
        popup(type.name).performClick()
        compose.onNode(hasText(project.name) and hasAnyAncestor(hasTestTag("timer-work-context"))).assertIsDisplayed()
        compose.onNode(hasText(type.name) and hasAnyAncestor(hasTestTag("timer-work-context"))).assertIsDisplayed()

        compose.onNodeWithText("Start session").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("capture-note").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("More options").performClick()
        val otherTag = runBlocking { r.dao.tags().first { it.name != "bug" }.name }
        compose.onNodeWithText("#" + otherTag).performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("#bug").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("#" + otherTag).assertIsNotSelected()
        compose.onNodeWithTag("capture-note").performTextInput("Working on the selected project")
        compose.onNodeWithText("Save note").performScrollTo().performClick(); waitNotes(r, 1)
        runBlocking {
            val session = r.dao.sessionList().single(); val context = r.dao.context(r.dao.noteList().single().id)!!
            assertEquals(project.id, session.projectId); assertEquals(type.id, session.workTypeId); assertNull(session.workItemId)
            assertEquals(session.id, context.sessionId); assertEquals(project.id, context.projectId); assertEquals(type.id, context.workTypeId); assertNull(context.workItemId)
            assertEquals("bug", r.dao.tags().single { it.id == r.dao.noteTagList().single().tagId }.name)
        }
        val sessionId = runBlocking { r.dao.sessionList().single().id }
        compose.onNodeWithTag("capture-note").performTextInput("Save this note when stopping")
        compose.onNodeWithContentDescription("Stop session").performScrollTo().performClick()
        waitText("Save note & stop")
        compose.onNodeWithText("Save note & stop").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.session(sessionId)?.state == "ENDED" && r.dao.noteList().size == 2 } }
        compose.onNodeWithContentDescription("Journal").performClick()
        compose.onNodeWithText("Show notes (2)").performScrollTo().performClick()
        compose.onNodeWithText("Working on the selected project").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Save this note when stopping").performScrollTo().assertIsDisplayed()
    }

    @Test fun timerControlsRemainAvailableAcrossDestinationsAndStopDoesNotForceAReview() {
        val r = repository(); runBlocking { r.startSession(null) }
        compose.setContent { WorklogUi(r) }; waitDescription("Pause session")
        listOf("Journal","Projects","Insights","Settings").forEach { destination ->
            compose.onNodeWithContentDescription(destination).performClick()
            compose.onNodeWithTag("active-session-controls").assertIsDisplayed()
            compose.onNodeWithContentDescription("Pause session").assertIsDisplayed()
        }
        compose.onNodeWithContentDescription("Journal").performClick();compose.onNodeWithContentDescription("Pause session").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.currentSession()?.state=="PAUSED" } }
        compose.waitForIdle();waitDescription("Resume session")
        compose.onNodeWithContentDescription("Resume session").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.currentSession()?.state=="ACTIVE" } }
        compose.waitForIdle();waitDescription("Pause session")
        compose.onNodeWithContentDescription("Projects").performClick();compose.onNodeWithContentDescription("Stop session").performClick();waitText("Review session")
        runBlocking { assertNull(r.dao.currentSession());assertEquals("ENDED",r.dao.sessionList().single().state) }
        compose.onAllNodesWithText("Session detail").assertCountEquals(0)
        compose.onNodeWithText("Review session").performClick();waitText("Session detail")
    }

    @Test fun homeShowsSessionBeforeCaptureAndKeepsRetryInTheQueue() {
        val r = repository()
        runBlocking {
            val note = r.capture("Synthetic queue item")
            val revision = requireNotNull(r.dao.revision(note.currentRevisionId))
            r.dao.putRun(ExtractionRow(newId(), revision.id, revision.hash, "synthetic", "FAILED", null, "Synthetic failure", wallTime(), wallTime()))
            r.startSession(null)
        }
        compose.setContent { WorklogUi(r) }
        waitDescription("Pause session")

        val timerBounds = compose.onNodeWithTag("active-session-controls").fetchSemanticsNode().boundsInRoot
        val timerTop = timerBounds.top
        val captureBottom = compose.onNodeWithTag("capture-note").fetchSemanticsNode().boundsInRoot.bottom
        val rootBounds = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertEquals("Timer controls should stay horizontally centered", rootBounds.center.x, timerBounds.center.x, 2f)
        assertTrue("Session should appear before its Quick capture", timerTop < captureBottom)
        compose.onNodeWithContentDescription("Pause session").assertIsDisplayed()
        compose.onNodeWithContentDescription("Stop session").assertIsDisplayed()
        compose.onNodeWithText("Switch work").assertDoesNotExist()
        compose.onNodeWithTag("processing-queue-status").assertIsDisplayed()
        val queueTop = compose.onNodeWithTag("processing-queue-status").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Work queue should follow Quick capture", queueTop > captureBottom)
        compose.onNodeWithText("Retry 1").assertDoesNotExist()
        compose.onNodeWithTag("active-session-open").performScrollTo().performClick()
        waitText("Active timer")
        compose.onNodeWithContentDescription("Close").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Open work queue").performScrollTo().performClick()
        waitText("Local organisation")
        compose.onNodeWithText("Retry").assertExists()
    }

    @Test fun projectFavoriteChangesItsAccessibleActionWhenSelected() {
        val r = repository()
        runBlocking { r.project(null, "Favorite project", "") }
        compose.setContent { WorklogUi(r) }
        waitDescription("Projects")
        compose.onNodeWithContentDescription("Projects").performClick()
        waitText("Favorite project")
        compose.onNodeWithContentDescription("Pin Favorite project").performClick()
        waitDescription("Unpin Favorite project")
    }

    @Test fun insightsPeriodControlsAndChartSwipesBrowsePastTime() {
        val r = repository()
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Insights").performClick()
        waitText("Recorded work time")
        compose.onNodeWithTag("insights-y-axis").assertExists()
        compose.onNodeWithText("Line").performScrollTo().performClick()
        compose.onNodeWithTag("insights-y-axis").assertExists()
        compose.onNodeWithText("Last 7 days").performClick()

        fun rangeEndDaysAgo(days: Long): String {
            val end = shiftDate(today(), -days)
            return "${shiftDate(end, -6)} — $end"
        }

        compose.onAllNodesWithText(rangeEndDaysAgo(0)).onFirst().assertIsDisplayed()
        compose.onNodeWithContentDescription("Previous insights period").performClick()
        compose.onAllNodesWithText(rangeEndDaysAgo(7)).onFirst().assertIsDisplayed()
        compose.onNodeWithContentDescription("Next insights period").performClick()
        compose.onAllNodesWithText(rangeEndDaysAgo(0)).onFirst().assertIsDisplayed()

        compose.onNodeWithTag("insights-time-total").performTouchInput { swipeRight() }
        compose.onAllNodesWithText(rangeEndDaysAgo(7)).onFirst().assertIsDisplayed()
        compose.onNodeWithTag("insights-time-total").performTouchInput { swipeLeft() }
        compose.onAllNodesWithText(rangeEndDaysAgo(0)).onFirst().assertIsDisplayed()
    }

    @Test fun projectNotesOpenDirectlyAndTimeEditorReturnsToTheSameScope() {
        val r = repository()
        val note = runBlocking { r.project(null,"Pipeline","");r.capture("Investigated ingestion gaps",r.dao.projectList().single().id) }
        compose.setContent { WorklogUi(r) };waitText("Start session")
        compose.onNodeWithContentDescription("Projects").performClick();compose.onNodeWithText("Pipeline").performScrollTo().performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("note-${note.id}"))
        compose.onNodeWithTag("note-${note.id}").performClick()
        try { waitText("Saved note") } catch (failure: ComposeTimeoutException) {
            val stored = runBlocking { r.dao.note(note.id) != null }; val revision = runBlocking { r.dao.revision(note.currentRevisionId) != null }
            throw AssertionError("Project note did not open: note=${note.id}, stored=$stored, revision=$revision\n${compose.onRoot().printToString()}", failure)
        }
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithTag("note-${note.id}").assertIsDisplayed()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Time entries"))
        compose.onNodeWithText("Time entries").performClick();waitText("From YYYY-MM-DD")
        compose.onNodeWithText("From YYYY-MM-DD").assertTextContains("1970-01-01")
        compose.onNodeWithText("Add time").performClick();waitText("Save time")
        compose.onNodeWithContentDescription("Close").performClick();waitText("From YYYY-MM-DD")
        compose.onNodeWithText("From YYYY-MM-DD").assertTextContains("1970-01-01")
        compose.onNode(hasText("Pipeline") and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test fun templateCreatesASeparateDraftAndLeavesTheQuickDraftUntouched() {
        val r=repository();runBlocking { r.startSession(null) }
        val template=runBlocking {
            val d=r.ensureDraft();r.saveDraft(d.copy(text="Keep my unfinished thought",updatedAt=d.updatedAt+1))
            TemplateRow(newId(),"Synthetic meeting","Discussed the retry design",null,null,false).also { r.dao.putTemplate(it) }
        }
        compose.setContent { WorklogUi(r) };waitText("Save note")
        compose.onNodeWithText("More options").performClick();compose.onNodeWithText("Templates").performScrollTo().performClick()
        compose.onNodeWithTag("use-template-${template.id}").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onNodeWithTag("capture-note").fetchSemanticsNode().config[SemanticsProperties.EditableText].text==template.text }
        runBlocking { assertEquals("Keep my unfinished thought",r.dao.draft(QUICK_DRAFT)!!.text);assertTrue(r.dao.noteList().isEmpty()) }
        compose.onNodeWithText("Save note").performScrollTo().performClick();waitNotes(r,1)
        runBlocking { assertEquals("Keep my unfinished thought",r.dao.draft(QUICK_DRAFT)!!.text) }
    }

    @Test fun largeTextCaptureKeepsSaveAndTimerControlsReachable() {
        val r=repository();runBlocking { r.startSession(null) }
        compose.setContent { val d=LocalDensity.current;CompositionLocalProvider(LocalDensity provides Density(d.density,2f)) { WorklogUi(r) } }
        waitText("Save note")
        compose.onNodeWithTag("capture-note").performTextInput("Synthetic large text note")
        compose.onNodeWithText("Save note").performScrollClearOf(compose.onNodeWithTag("navigation-menu")).assertIsDisplayed().performClick();waitNotes(r,1)
        compose.onNodeWithContentDescription("Pause session").performScrollClearOf(compose.onNodeWithTag("navigation-menu")).assertIsDisplayed()
        // Large text must leave every destination reachable with its full name.
        compose.onNodeWithTag("navigation-menu").assertIsDisplayed().performClick()
        popup("Journal").performClick(); waitText("Search notes and activities")
        compose.onNodeWithContentDescription("Pause session").assertIsDisplayed()
        compose.onNodeWithTag("navigation-menu").performClick(); popup("Settings").performClick(); waitText("Appearance")
        compose.onNodeWithText("Appearance").assertIsDisplayed()
        compose.onNodeWithTag("navigation-menu").performClick(); popup("Home").performClick(); waitText("Save note")
        val bitmap=compose.onRoot().captureToImage().asAndroidBitmap()
        File(ApplicationProvider.getApplicationContext<Context>().cacheDir,"ux-07-large-text-polished.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    }
}
