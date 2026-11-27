package com.worklog.app.shared

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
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

/** Isolated synthetic data only. No actual journal, model, timer or file picker. */
class JournalScopeUiDeviceTest {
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
    private fun options(text: String) { compose.onNodeWithTag("journal-options").performClick(); popup(text).performClick() }
    private fun screenshot(name: String, tag: String? = null) {
        val bitmap = (if (tag == null) compose.onRoot() else compose.onNodeWithTag(tag)).captureToImage().asAndroidBitmap()
        File(ApplicationProvider.getApplicationContext<Context>().cacheDir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun dateScopeRemainsVisibleWhileSearchingAndSwitchingPresentation() {
        val r = repository()
        val old = runBlocking {
            val note = r.capture("Synthetic earlier retry investigation")
            val timestamp = dayBounds(shiftDate(today(), -1)).first + 12 * 60 * 60 * 1000L
            r.dao.putNote(note.copy(createdAt = timestamp)); note
        }
        runBlocking { r.capture("Synthetic current release note") }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Journal").performClick(); waitText("Dates: Today")
        compose.onNodeWithTag("journal-scope").assertTextEquals(today())
        compose.onNodeWithTag("journal-scope").assertTextContains(today())
        compose.onNodeWithText("Search notes and activities").performTextInput("earlier retry")
        waitText("No records here")
        compose.onNodeWithText("Calendar").performClick()
        compose.onNodeWithTag("journal-scope").assertTextContains(today())
        compose.onNodeWithText("Dates: Today").performClick(); popup("All dates").performClick()
        compose.onNodeWithTag("journal-entries").performScrollToNode(hasTestTag("note-${old.id}"))
        compose.onNodeWithTag("note-${old.id}").assertIsDisplayed()
        compose.onNodeWithTag("journal-scope").assertTextEquals("All dates")
        runBlocking { assertEquals(2, r.dao.noteList().size) }
    }

    @Test fun filterChangesAreStagedAndCancelKeepsTheAppliedQuery() {
        val r = repository()
        val p = runBlocking { r.project(null, "Pipeline", ""); r.dao.projectList().single() }
        val kept = runBlocking { r.capture("Synthetic pipeline investigation", p.id) }
        runBlocking { r.capture("Synthetic standalone note") }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Journal").performClick(); waitText("Dates: Today")
        compose.onNodeWithTag("journal-filters").performClick(); waitText("Journal filters")
        compose.onNodeWithText("All projects").performScrollTo().performClick(); popup("Pipeline").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("journal-scope").assertTextEquals(today())
        compose.onNodeWithTag("journal-filters").performClick(); waitText("Journal filters")
        compose.onNodeWithText("All projects").performScrollTo().performClick(); popup("Pipeline").performClick()
        compose.onNodeWithText("Apply filters").performClick()
        compose.onNodeWithTag("journal-scope").assertTextContains("Project: Pipeline", substring = true)
        compose.onNodeWithTag("journal-entries").performScrollToNode(hasTestTag("note-${kept.id}"))
        compose.onNodeWithTag("note-${kept.id}").assertIsDisplayed()
        compose.onNodeWithText("Search notes and activities").performTextInput("investigation")
        compose.onNodeWithText("Clear search").performClick()
        compose.onNodeWithTag("journal-scope").assertTextContains("Project: Pipeline", substring = true)
    }

    @Test fun dayWeekAndCalendarControlsNavigateTheirSelectedPeriod() {
        val r = repository()
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Journal").performClick(); waitText("Dates: Today")
        compose.onNodeWithTag("journal-scope").assertTextEquals(today())
        compose.onNodeWithText("Day").assertIsSelected()

        compose.onNodeWithText("Day").performClick()
        compose.onNodeWithTag("journal-scope").assertTextEquals(today())
        compose.onNodeWithContentDescription("Previous period").performClick()
        compose.onNodeWithTag("journal-scope").assertTextEquals(shiftDate(today(), -1))
        compose.onNodeWithContentDescription("Next period").performClick()
        compose.onNodeWithTag("journal-scope").assertTextEquals(today())

        compose.onNodeWithText("Week").performClick()
        val thisWeek = weekStart(today())
        compose.onNodeWithTag("journal-scope").assertTextEquals("$thisWeek – ${shiftDate(thisWeek, 6)}")
        compose.onNodeWithContentDescription("Previous period").performClick()
        val previousWeek = shiftDate(thisWeek, -7)
        compose.onNodeWithTag("journal-scope").assertTextEquals("$previousWeek – ${shiftDate(previousWeek, 6)}")
        compose.onNodeWithContentDescription("Next period").performClick()
        compose.onNodeWithTag("journal-scope").assertTextEquals("$thisWeek – ${shiftDate(thisWeek, 6)}")

        compose.onNodeWithText("Calendar").performClick()
        val previousMonth = shiftMonth(today().take(7) + "-01", -1).take(7)
        compose.onNodeWithContentDescription("Previous period").performClick()
        compose.onNodeWithText(previousMonth).assertIsDisplayed()
        compose.onNodeWithContentDescription("Next period").performClick()
        compose.onNodeWithText(today().take(7)).assertIsDisplayed()
        compose.onAllNodesWithText("List").assertCountEquals(0)
    }

    @Test fun savedViewRestoresItsDatesAndDeletionRequiresConfirmation() {
        val r = repository(); runBlocking { r.capture("Synthetic saved view note") }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Journal").performClick(); waitText("Dates: Today")
        compose.onNodeWithText("Search notes and activities").performTextInput("Synthetic")
        options("Save view"); waitText("Save this view")
        compose.onNodeWithText("Name").performTextInput("Synthetic today")
        compose.onNode(hasText("Save") and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.viewList().size == 1 } }
        compose.waitForIdle()
        val saved = runBlocking { r.dao.viewList().single() }
        compose.onNodeWithText("Dates: Today").performClick(); popup("All dates").performClick()
        compose.onNodeWithTag("saved-view-${saved.id}").performClick()
        compose.onNodeWithTag("journal-scope").assertTextEquals(today())
        options("Manage saved views"); waitText("Saved views")
        compose.onNodeWithTag("delete-view-${saved.id}").performClick(); waitText("Delete saved view?")
        compose.onNodeWithText("Cancel").performClick()
        runBlocking { assertEquals(1, r.dao.viewList().size) }
        compose.onNodeWithTag("delete-view-${saved.id}").performClick()
        compose.onNodeWithText("Delete view").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.viewList().isEmpty() } }
        runBlocking { assertEquals(1, r.dao.noteList().size) }
    }

    @Test fun largeTextFiltersRemainScrollableAndCalendarDaySelectionChangesTheVisibleScope() {
        val r = repository(); runBlocking { r.capture("Synthetic accessible journal note") }
        compose.setContent { val density = LocalDensity.current; CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) { WorklogUi(r) } }
        waitText("Start session")
        compose.onNodeWithTag("navigation-menu").performClick(); popup("Journal").performClick(); waitText("Dates: Today")
        compose.onNodeWithTag("journal-filters").performClick(); waitText("Journal filters")
        compose.onNodeWithText("Choose date range").performScrollTo().performClick(); waitText("Choose journal dates")
        compose.onNodeWithTag("cancel-journal-date-range").performClick()
        compose.onNodeWithText("From YYYY-MM-DD (optional)").performScrollTo().performTextReplacement("2026-11-30")
        compose.onNodeWithText("To YYYY-MM-DD (optional)").performScrollTo().performTextReplacement("2026-11-01")
        compose.onNodeWithText("Apply filters").assertIsNotEnabled()
        compose.onNodeWithText("Clear filters").performClick()
        compose.onNodeWithText("Archived activities").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Apply filters").assertIsDisplayed()
        screenshot("ux-08-journal-filters-large-text.png", "journal-filter-sheet")
        compose.onNodeWithText("Apply filters").performClick()
        compose.onNodeWithText("Calendar").performClick()
        val todayNode = compose.onNodeWithContentDescription("Open entries for ${today()}")
        var todayDisplayed = false
        repeat(6) {
            if (!todayDisplayed) {
                todayDisplayed = todayNode.isDisplayed()
                if (!todayDisplayed) compose.onNodeWithTag("journal-calendar").performTouchInput { swipeUp() }
            }
        }
        todayNode.assertIsDisplayed().performClick()
        screenshot("ux-08-journal-after-calendar-selection.png")
        compose.onNodeWithTag("journal-scope").assertTextEquals(today())
        compose.onNodeWithText("Dates: Today").assertIsDisplayed()
        screenshot("ux-08-journal-list-large-text.png")
    }
}
