package com.worklog.app.shared

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.File
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.worklog.shared.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/** Synthetic in-memory review only; never imports or runs the user's model. */
class ReviewUiDeviceTest {
    private val compose = createComposeRule()
    private var opened: WorklogDatabase? = null
    @get:Rule val lifecycle = RuleChain.outerRule(object : ExternalResource() { override fun after() { opened?.close() } }).around(compose)
    private fun repository(): Repository {
        val db = Room.inMemoryDatabaseBuilder<WorklogDatabase>(ApplicationProvider.getApplicationContext<Context>()).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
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
    private fun waitText(text: String) = compose.waitUntil(10000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun popup(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isPopup()))
    private fun fixture(r: Repository): Pair<RawNoteRow, ExtractionRow> = runBlocking {
        val note = r.capture("Fixed retry handling. Next, document the fix.")
        val revision = r.dao.revision(note.currentRevisionId)!!
        val first = Candidate(3, emptyList(), "Fixed retry handling", null, "COMPLETED", "Fixed retry handling", null, null, "UNKNOWN", null, null, null, null, null, null, null, emptyList(), emptyList(), listOf(Grounding("title", "Fixed retry handling"), Grounding("workPerformed", "Fixed retry handling"), Grounding("workStatus", "Fixed retry handling")))
        val second = Candidate(8, emptyList(), "document the fix", null, "PLANNED", null, null, null, "UNKNOWN", null, null, null, null, "document the fix", null, null, emptyList(), emptyList(), listOf(Grounding("title", "document the fix"), Grounding("workStatus", "Next, document the fix"), Grounding("nextSteps", "document the fix")))
        val run = ExtractionRow(newId(), revision.id, revision.hash, "synthetic", "READY", worklogJson.encodeToString(ExtractionResult(1, revision.id, listOf(first, second))), null, wallTime(), wallTime())
        r.dao.putRun(run); note to run
    }
    private fun openNote(note: RawNoteRow) {
        waitText("Start session")
        compose.onNodeWithTag("note-${note.id}").performScrollTo().performClick(); waitText("Saved note")
    }

    @Test fun compactReviewShowsSourceAndUsesStableCandidateIndicesForSaveAndSkip() {
        val r = repository(); val (note, run) = fixture(r)
        compose.setContent { WorklogUi(r) }; openNote(note)
        compose.onNodeWithText("Review suggestions").performScrollTo().performClick(); waitText("Review suggestion 1/2")
        compose.onAllNodesWithText("Impact (only with support)").assertCountEquals(0)
        compose.onNodeWithText("Source: “Fixed retry handling”").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Original note and sources").performScrollTo().performClick()
        compose.onAllNodesWithText("Fixed retry handling. Next, document the fix.").onLast().performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Optional details").performScrollTo().performClick()
        compose.onNodeWithText("Hide details").assertExists()
        compose.onNodeWithText("Save suggestion").performClick(); waitText("Review suggestion 2/2")
        compose.onNodeWithTag("review-progress").assertTextContains("1 saved", substring = true)
        compose.onNodeWithText("Skip suggestion").performClick(); waitText("Review complete")
        compose.onNodeWithTag("review-complete-summary").assertTextContains("1 saved · 1 skipped · 0 remaining", substring = true)
        runBlocking {
            val progress = r.extractionReviewProgress(run.id)
            assertEquals(1, progress.saved); assertEquals(1, progress.skipped); assertEquals(0, progress.remaining)
            assertEquals("REVIEWED", r.dao.run(run.id)!!.status)
            assertEquals(3, r.dao.activityList().single().details().sourceCandidateIndex)
            assertTrue(r.dao.activityList().single().details().let { it.outputs.isBlank() && it.outcome.isBlank() && it.impact.isBlank() && it.evidence.isBlank() && it.decisions.isBlank() && it.blockers.isBlank() && it.nextSteps.isBlank() && it.tags.isEmpty() })
            assertEquals("Fixed retry handling. Next, document the fix.", r.dao.revision(note.currentRevisionId)!!.text)
        }
    }

    @Test fun skippedSuggestionStaysSkippedAfterLaterAndAllSkippedCreatesNoActivities() {
        val r = repository(); val (note, run) = fixture(r)
        compose.setContent { WorklogUi(r) }; openNote(note)
        compose.onNodeWithText("Review suggestions").performScrollTo().performClick(); waitText("Review suggestion 1/2")
        compose.onNodeWithText("Skip suggestion").performClick(); waitText("Review suggestion 2/2")
        compose.onNodeWithText("Later").performClick(); waitText("Saved note")
        compose.onNodeWithText("Continue review").performScrollTo().performClick(); waitText("Review suggestion 2/2")
        compose.onNodeWithText("Skip suggestion").performClick(); waitText("Review complete")
        compose.onNodeWithTag("review-complete-summary").assertTextContains("0 saved · 2 skipped · 0 remaining", substring = true)
        runBlocking {
            val progress = r.extractionReviewProgress(run.id)
            assertEquals(0, progress.saved); assertEquals(2, progress.skipped); assertTrue(progress.complete)
            assertTrue(r.dao.activityList().isEmpty()); assertEquals("REVIEWED", r.dao.run(run.id)!!.status)
            assertEquals(1, r.dao.noteList().size)
        }
    }

    @Test fun uncategorisedNotesStayInTheUnorganisedBucket() {
        val r = repository()
        val note = runBlocking { r.capture("Original note with no AI suggestions yet") }
        val project = runBlocking { r.project(null, "Temporary project", "") }
        compose.setContent { WorklogUi(r) }; openNote(note)
        compose.onNodeWithText("Unorganised").assertIsDisplayed()
        compose.onNodeWithText("Organise manually").assertDoesNotExist()
        compose.onAllNodesWithText("No project").onLast().performScrollTo().performClick(); popup(project.name).performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.context(note.id)?.projectId == project.id } }
        runBlocking {
            assertTrue(r.dao.activityList().isEmpty())
            assertEquals("Original note with no AI suggestions yet", r.dao.revision(note.currentRevisionId)!!.text)
        }
    }

    @Test fun originalNoteEditsAreGuardedAndFailedRevisionSavePreservesTextAndHistory() {
        val r = repository(); val note = runBlocking { r.capture("Original synthetic note") }
        compose.setContent { WorklogUi(r) }; openNote(note)
        compose.onNodeWithContentDescription("Edit original note").performClick()
        compose.onNodeWithText("New revision of original note").performTextReplacement("Changed synthetic note")
        compose.onNodeWithText("Cancel editing").performClick(); waitText("Discard changes?")
        compose.onNodeWithText("Keep editing").performClick()
        compose.onNodeWithText("New revision of original note").assertTextContains("Changed synthetic note")
        compose.onNodeWithText("New revision of original note").performTextClearance()
        compose.onNodeWithText("Save new revision").performScrollTo().performClick()
        waitText("Write a note or keep an attachment (100,000 characters maximum).")
        assertEquals("", compose.onNodeWithText("New revision of original note").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNodeWithText("New revision of original note").performTextInput("Corrected synthetic note")
        compose.onNodeWithText("Save new revision").performScrollTo().performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.revisionList().count { it.noteId == note.id } == 2 } }
        compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("Edit original note").fetchSemanticsNodes().isNotEmpty() }
        runBlocking {
            val revisions = r.dao.revisionList().filter { it.noteId == note.id }.sortedBy { it.sequence }
            assertEquals("Original synthetic note", revisions.first().text); assertEquals("Corrected synthetic note", revisions.last().text)
        }
    }
    @Test fun appearanceAndCustomCategoryColoursPersistWithoutChangingNotes() {
        val r = repository(); val note = runBlocking { r.capture("Preserved appearance test note") }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Settings").performClick(); waitText("Appearance")
        compose.onNodeWithText("Theme: System").performClick(); popup("Dark").performClick()
        compose.onNodeWithText("Colour palette: Default").performClick(); popup("Tokyo night").performClick()
        compose.onNodeWithTag("oled-switch").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.preference("palette") == "Tokyo Night" && r.dao.preference("oled") == "true" && r.dao.preference("theme") == "Dark" } }
        compose.onNodeWithText("Manage work types").performScrollTo().performClick(); waitText("Work types")
        compose.onNodeWithContentDescription("New work type").performScrollTo().performClick(); waitText("New work type")
        compose.onNodeWithText("Name").performTextInput("Deep focus")
        compose.onNodeWithText("Custom colour · hex RRGGBB").performTextReplacement("7AA2F7")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.workTypeList().any { it.name == "Deep focus" && it.color == 0xff7aa2f7L } } }
        compose.onNodeWithContentDescription("Delete Deep focus").performScrollTo().performClick()
        compose.waitForIdle()
        waitText("Delete work type?")
        compose.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.workTypeList().none { it.name == "Deep focus" } } }
        runBlocking { assertEquals("Preserved appearance test note", r.dao.revision(note.currentRevisionId)!!.text); assertEquals(1, r.dao.noteList().size) }
    }

    @Test fun timeChartsKeepManualAndEstimatedSourcesSeparateAndOpenSavedRecords() {
        val r = repository()
        val exact = runBlocking {
            r.saveManualTime(null, null, null, null, today(), "30", "MANUAL_EXACT", "Synthetic exact chart source").also {
                r.saveManualTime(null, null, null, null, today(), "15", "USER_ESTIMATE", "Synthetic estimate chart source")
            }
        }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Insights").performClick(); waitText("Recorded work time")
        compose.onNodeWithText("Manual exact").performScrollTo().performClick()
        compose.onNodeWithTag("insights-time-total").assertTextEquals(minutesLabel(1800))
        compose.onNodeWithText("Line").performScrollTo().performClick()
        compose.onNodeWithContentDescription("${today()}, Manual exact,", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("View time sources").performScrollTo().performClick(); waitText("Time sources")
        compose.onNodeWithText("${today()} · ${minutesLabel(1800)} · manual exact").performScrollTo().performClick(); waitText("Edit time entry")
        compose.onNodeWithText("Time note (optional)").performScrollTo().assertTextContains("Synthetic exact chart source")
        runBlocking { assertEquals(1800L, r.dao.manualTimeList().first { it.id == exact.id }.durationSeconds); assertEquals(2, r.dao.manualTimeList().size); assertTrue(r.dao.activityList().isEmpty()) }
    }

    @Test fun blackFirstScreensAndDetailsCaptureSyntheticVisualEvidence() {
        val r = repository()
        val item = runBlocking {
            r.preference("theme", "Dark"); r.preference("oled", "true")
            r.project(null, "Worklog redesign", "A synthetic project for visual checks")
            val project = r.dao.projectList().single()
            r.saveWorkItem(null, project.id, "Capture performance", "Keep note capture fast and predictable", "IN_PROGRESS", nextStep = "Review the keyboard and timer layout").also { workItem ->
                r.capture("Reviewed the capture flow and recorded the next small improvement.", project.id, workItemId = workItem.id)
                r.saveManualTime(null, project.id, workItem.id, null, today(), "30", "MANUAL_EXACT", "Synthetic design review")
                r.startSession(project.id)
            }

        }
        fun screenshot(name: String, dialog: Boolean = false) {
            compose.waitForIdle()
            val bitmap = (if (dialog) compose.onAllNodes(isDialog()).onLast() else compose.onRoot()).captureToImage().asAndroidBitmap()
            val directory = ApplicationProvider.getApplicationContext<Context>().cacheDir
            File(directory, "ux-09-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        compose.setContent { WorklogUi(r) }; waitText("Save note")
        screenshot("home-dark")
        listOf("Journal", "Projects", "Insights", "Settings").forEach { name ->
            compose.onNodeWithContentDescription(name).assertIsDisplayed().performClick()
            waitText(when(name) { "Journal" -> "Dates: Today"; "Projects" -> "Your workstreams"; "Insights" -> "Recorded work time"; else -> "Appearance" })
            compose.onNodeWithTag("navigation-dock").assertIsDisplayed()
            compose.onNodeWithTag("active-session-controls").assertIsDisplayed()
            screenshot("${name.lowercase()}-dark")
        }
        runBlocking { r.preference("theme", "Light") }; waitText("Theme: Light"); screenshot("settings-light")
        runBlocking { r.preference("theme", "Dark") }; waitText("Theme: Dark")
        compose.onNodeWithContentDescription("Journal").performClick(); waitText("Dates: Today")
        compose.onNodeWithText("Day").performClick(); waitText("Dates: Today")
        compose.onNodeWithText("Week").performClick()
        waitText("Dates: " + (if (today() == shiftDate(weekStart(today()), 6)) "This week" else "Custom range"))
        compose.onNodeWithText("Week").assertIsSelected()
        compose.onNodeWithTag("journal-scope").assertTextEquals(weekStart(today()) + " – " + shiftDate(weekStart(today()), 6))
        compose.onNodeWithContentDescription("Home").performClick(); waitText("Save note")
        val note = runBlocking { r.dao.noteList().single() }
        compose.onNodeWithTag("note-${note.id}").performScrollClearOf(compose.onNodeWithTag("navigation-dock")).performClick(); waitText("Saved note"); screenshot("note-detail-dark", true)
        compose.onNodeWithContentDescription("Close").performClick(); compose.waitForIdle()
        compose.onNodeWithContentDescription("Projects").performClick(); waitText("Your workstreams")
        compose.onNodeWithTag("active-session-open").assertIsDisplayed().performClick(); waitText("Active timer"); screenshot("active-timer-dark", true)
        compose.onNodeWithContentDescription("Close").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Worklog redesign").performScrollTo().performClick(); waitText("Work items & time")
        compose.onNodeWithText("Open work items").performScrollClearOf(compose.onNodeWithTag("active-session-controls")).performClick(); waitText("Work items")
        compose.onAllNodesWithText(item.title).onLast().performScrollTo().performClick(); waitText("Time history"); screenshot("work-item-dark", true)
        runBlocking { assertEquals(1, r.dao.noteList().size); assertEquals(1, r.dao.workItemList().size); assertEquals(1, r.dao.manualTimeList().size); assertEquals("ACTIVE", r.dao.currentSession()!!.state) }
    }

    @Test fun savedOledThemeIsUsedForTheMainScreenAndAutoOrganisationStaysOff() {
        val r = repository()
        runBlocking {
            r.preference("theme", "Dark")
            r.preference("oled", "true")
            r.preference("palette", "Tokyo Night")
            r.preference("model", "synthetic.gguf")
            r.startSession(null)
        }
        compose.setContent { WorklogUi(r) }; waitText("Save note")
        val bitmap = compose.onNodeWithTag("worklog-main-scaffold").captureToImage().asAndroidBitmap()
        assertEquals(android.graphics.Color.BLACK, bitmap.getPixel(0, 0))

        compose.onNodeWithContentDescription("Settings").performClick(); waitText("Appearance")
        compose.onNodeWithTag("auto-extract-switch").assertIsOff()
        compose.onNodeWithContentDescription("Home").performClick()
        compose.onNodeWithTag("capture-note").performTextInput("Synthetic note stays unorganised until I request AI.")
        compose.onNodeWithText("Save note").performClick(); waitText("Note saved")
        compose.waitForIdle()
        runBlocking { assertTrue(r.dao.runList().isEmpty()) }
    }

    @Test fun projectIconColourAndTagManagementAreReachableAndPersisted() {
        val r = repository()
        val project = runBlocking { r.project(null, "Colourful project", "Focused work") }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Projects").performClick(); waitText("Your workstreams")
        compose.onNodeWithText(project.name).performScrollTo().performClick(); waitText(project.description.orEmpty())
        compose.onNodeWithContentDescription("Edit project").performClick(); waitText("Edit project")
        compose.onNodeWithText("Coral").performClick()
        compose.onNodeWithText("Icon: Folder").performScrollTo().performClick(); compose.onNodeWithText("</>").performScrollTo().performClick()
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.preference("projectIcon:${project.id}") == "Code" } }
        assertEquals("c04e55", runBlocking { r.dao.preference("projectColor:${project.id}") })

        compose.onNodeWithContentDescription("Settings").performClick(); waitText("Appearance")
        compose.onNodeWithText("Manage tags").performScrollTo().performClick(); waitText("Your tags")
        compose.onNodeWithContentDescription("Create tag").performClick(); waitText("New tag")
        compose.onNodeWithText("Tag name").performTextInput("handoff")
        compose.onNodeWithText("Violet").performClick()
        compose.onNodeWithText("Save").performClick(); waitText("#handoff")
        val tag = runBlocking { r.dao.tags().single { it.name == "handoff" } }
        assertEquals("9a5bb5", runBlocking { r.dao.preference("tagColor:${tag.id}") })
        compose.onNodeWithContentDescription("Delete #handoff").performClick(); waitText("Delete #handoff?")
        compose.onNodeWithText("Delete").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.tags().none { it.id == tag.id } } }
    }

}
