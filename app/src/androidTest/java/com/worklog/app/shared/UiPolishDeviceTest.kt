package com.worklog.app.shared

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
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
import java.io.File

/** Synthetic in-memory UI only. Never starts or alters the user's actual timer. */
class UiPolishDeviceTest {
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
            override suspend fun infer(model: String, prompt: String, grammar: String) =
                """{"title":"Parser retries","type":"Debug","tags":[],"project":null,"facts":[{"kind":"work","quote":"Investigated parser retries"}]}"""
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        }).also { runBlocking { it.initialize() } }
    }
    private fun waitText(text: String) = compose.waitUntil(10000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun popup(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isPopup()))
    private fun screenshot(name: String) {
        compose.waitForIdle()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "ui-11-$name.png")
            .outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun floatingDockLetsSettingsScrollBehindItAndLastRowClearIt() {
        val r = repository()
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Settings").performClick(); waitText("Appearance")
        val dock = compose.onNodeWithTag("navigation-dock").fetchSemanticsNode().boundsInRoot
        val viewport = compose.onNodeWithTag("settings-scroll").fetchSemanticsNode().boundsInRoot
        assertTrue("Settings must extend behind the dock instead of ending above a reserved strip", viewport.bottom >= dock.bottom)
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("About"))
        compose.onNodeWithTag("settings-scroll").performTouchInput { swipeUp() }
        compose.waitForIdle()
        val last = compose.onNodeWithText("Worklog 1.0.0 · test").fetchSemanticsNode().boundsInRoot
        assertTrue("Last row must scroll fully above the floating controls", last.bottom <= dock.top)
        screenshot("floating-dock")
    }

    @Test fun projectIconCollectionSpacingAndFavouriteAreUsable() {
        val r = repository()
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Projects").performClick(); waitText("Your workstreams")
        compose.onNodeWithContentDescription("New project").performClick(); waitText("New project")
        compose.onNodeWithText("Name").performTextInput("Coffee research")
        compose.onNodeWithText("Icon: Folder").performScrollTo().performClick()
        compose.onNodeWithText("Coffee").performScrollTo().performClick()
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.projectList().size == 1 } }
        val project = runBlocking { r.dao.projectList().single() }
        waitText(project.name)
        assertEquals("Coffee", runBlocking { r.dao.preference("projectIcon:" + project.id) })
        val icon = compose.onNodeWithTag("project-icon-" + project.id, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText(project.name, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val density = ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density
        assertTrue(title.left - icon.right >= 8 * density)
        compose.onNodeWithContentDescription("Pin " + project.name).performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("Unpin " + project.name).fetchSemanticsNodes().isNotEmpty() }
        screenshot("projects")
    }

    @Test fun journalWorkTypeFilterAndExpandedNotesRetainTheirOwnRows() {
        val r = repository()
        runBlocking {
            val types = r.dao.workTypeList()
            for ((name, count) in listOf("Debug" to 2, "Learn" to 1)) {
                val session = r.startSession(null, workTypeId = types.first { it.name == name }.id)
                repeat(count) { index ->
                    val draft = r.ensureDraft()
                    r.saveDraft(draft.copy(text = name + " synthetic note " + index, updatedAt = draft.updatedAt + 1))
                    r.captureDraft(draft.id, session.id)
                }
                r.changeSession(session.id, "end", session.revision)
            }
        }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Journal").performClick(); waitText("All work types")
        compose.onNode(hasText("Debug") and hasAnyAncestor(hasTestTag("journal-work-types"))).performClick()
        compose.onNodeWithText("Show notes (2)").performScrollTo().performClick()
        compose.onNodeWithText("Debug synthetic note 0").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Debug synthetic note 1").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Show notes (1)").assertCountEquals(0)
        screenshot("journal")
    }

    @Test fun pieChartGroupsAndLegendOpenTheExactTimeSources() {
        val r = repository()
        runBlocking {
            val types = r.dao.workTypeList()
            r.saveManualTime(null, null, null, types.first { it.name == "Debug" }.id, today(), "30", "MANUAL_EXACT", "Synthetic debugging")
            r.saveManualTime(null, null, null, types.first { it.name == "Debug" }.id, today(), "15", "USER_ESTIMATE", "Synthetic estimate")
            r.saveManualTime(null, null, null, types.first { it.name == "Learn" }.id, today(), "45", "MANUAL_EXACT", "Synthetic learning")
        }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Insights").performClick(); waitText("Manual exact")
        compose.onNodeWithText("Manual exact").performScrollTo().performClick()
        compose.onNodeWithText("Pie").performScrollTo().performClick()
        compose.onNodeWithText("Group by: Projects").performScrollTo().performClick()
        popup("Work types").performClick()
        compose.onNodeWithTag("insights-pie").performScrollTo().assertIsDisplayed()
        screenshot("pie")
        compose.onNodeWithText("Debug").performScrollClearOf(compose.onNodeWithTag("navigation-dock")).performClick(); waitText("Time sources")
        compose.onAllNodes(hasText("30 min", substring = true) and hasAnyAncestor(isDialog())).assertCountEquals(1)
        compose.onAllNodes(hasText("15 min", substring = true) and hasAnyAncestor(isDialog())).assertCountEquals(0)
        runBlocking { assertEquals(3, r.dao.manualTimeList().size); assertTrue(r.dao.sessionList().isEmpty()) }
    }

    @Test fun localOrganisationRetriesAndSavesAllWithoutOpeningReview() {
        val r = repository()
        runBlocking {
            r.preference("model", "synthetic.gguf")
            val ready = r.capture("Investigated parser retries"); r.extract(ready.currentRevisionId)
            val failed = r.capture("Investigated parser retries again")
            val revision = r.dao.revision(failed.currentRevisionId)!!
            r.dao.putRun(ExtractionRow(newId(), revision.id, revision.hash, "fixture", "FAILED", null, "Synthetic failure", 1, 1))
        }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithText("Open work queue").performScrollTo().performClick(); waitText("Local organisation")
        compose.onNodeWithText("Retry all tasks").performScrollTo().performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.runList().any { it.status == "QUEUED" } } }
        runBlocking { r.processPending() }
        compose.onNodeWithText("Save all automatically").performScrollTo().performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.activityList().size == 2 } }
        compose.onAllNodesWithText("Review suggestions").assertCountEquals(0)
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithContentDescription("Settings").performClick(); waitText("Labels & templates")
        screenshot("settings")
        runBlocking { assertEquals(2, r.dao.noteList().size); assertEquals(2, r.dao.activityList().size) }
    }
}
