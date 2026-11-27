package com.worklog.app.shared

import android.content.Context
import android.graphics.Bitmap
import java.io.File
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

/** Every destructive callback is fake. The installed app's data is never cleared. */
class FinalAuditDeviceTest {
    private val compose = createComposeRule()
    private var db: WorklogDatabase? = null
    private val syntheticModel = "/synthetic/models/fixture.gguf"
    @get:Rule val lifecycle = RuleChain.outerRule(object : ExternalResource() { override fun after() { db?.close() } }).around(compose)
    private fun repository(): Repository {
        val local = Room.inMemoryDatabaseBuilder<WorklogDatabase>(ApplicationProvider.getApplicationContext<Context>())
            .setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        db = local
        return Repository(local, object : PlatformServices {
            override val platformName = "test"
            override val canClearJournal = true
            override suspend fun modelAvailable(path: String) = path == syntheticModel
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        }).also { runBlocking { it.initialize() } }
    }
    private fun waitText(text: String) = compose.waitUntil(10000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun screenshot(name: String, dialog: Boolean = false) {
        val bitmap = (if (dialog) compose.onAllNodes(isDialog()).onLast() else compose.onRoot()).captureToImage().asAndroidBitmap()
        File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "final-012-" + name + ".png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test fun sessionCapturesStaySearchableAndCapturesOnlyViewDoesNotHideThem() {
        val r = repository()
        runBlocking {
            val session = r.startSession(null)
            for (text in listOf("Synthetic parser fix", "Synthetic database learning")) {
                val draft = r.ensureDraft(); r.saveDraft(draft.copy(text = text)); r.captureDraft(draft.id, session.id)
            }
            r.changeSession(session.id, "end", session.revision)
        }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Journal").performClick(); waitText("Dates: Today")
        compose.onNodeWithText("Search notes and activities").performTextInput("parser")
        waitText("Show notes (1)")
        compose.onNodeWithText("Show notes (1)").performScrollClearOf(compose.onNodeWithTag("navigation-dock")).performClick()
        compose.onNodeWithText("Synthetic parser fix").performScrollClearOf(compose.onNodeWithTag("navigation-dock")).assertIsDisplayed()
        compose.onAllNodesWithText("Synthetic database learning").assertCountEquals(0)
        compose.onNodeWithText("Clear search").performClick()
        compose.onNodeWithTag("journal-filters").performClick(); waitText("Saved captures only")
        compose.onNodeWithText("Saved captures only").performScrollTo().performClick()
        compose.onNodeWithText("Apply filters").performClick()
        waitText("Synthetic parser fix")
        compose.onAllNodesWithText("Show notes (2)").assertCountEquals(0)
        compose.onNodeWithText("Synthetic database learning").performScrollClearOf(compose.onNodeWithTag("navigation-dock")).assertIsDisplayed()
        runBlocking { assertEquals(2, r.dao.noteList().size) }
    }
    @Test fun modelPathAndLoadedStatusAreVisibleAndResetRequiresExactTypedConfirmation() {
        val r = repository(); val typesBefore = runBlocking { r.dao.workTypeList() }; val tagsBefore = runBlocking { r.dao.tags() }; val templatesBefore = runBlocking { r.dao.templateList() }; runBlocking { r.preference("model", syntheticModel); r.project(null, "Synthetic project", "Fixture"); r.capture("Keep this synthetic record") }
        compose.setContent { WorklogUi(r) }; waitText("Start session")
        compose.onNodeWithContentDescription("Settings").performClick(); waitText("Appearance")
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("Local AI"))
        waitText("Loaded on device · ready to organise")
        compose.onNodeWithText("Loaded on device · ready to organise").performScrollClearOf(compose.onNodeWithTag("navigation-dock")).assertIsDisplayed()
        compose.onNodeWithTag("model-file-path").performScrollClearOf(compose.onNodeWithTag("navigation-dock")).assertTextEquals(syntheticModel)
        screenshot("model")
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasTestTag("reset-data-open"))
        compose.onNodeWithTag("reset-data-open").performScrollClearOf(compose.onNodeWithTag("navigation-dock")).performClick(); waitText("Clear recorded work?")
        compose.onNodeWithTag("reset-data-confirm").assertIsNotEnabled()
        screenshot("reset", true)
        compose.onNodeWithTag("reset-confirmation").performScrollTo().performTextInput("reset")
        compose.onNodeWithTag("reset-data-confirm").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        runBlocking { assertEquals(1, r.dao.noteList().size); assertEquals(1, r.dao.projectList().size) }
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasTestTag("reset-data-open"))
        compose.onNodeWithTag("reset-data-open").performScrollClearOf(compose.onNodeWithTag("navigation-dock")).performClick()
        compose.onNodeWithTag("reset-confirmation").performScrollTo().performTextInput("RESET")
        compose.onNodeWithTag("reset-data-confirm").assertIsEnabled().performClick()
        compose.waitUntil(10000) { runBlocking { r.dao.noteList().isEmpty() && r.dao.projectList().isEmpty() } }
        runBlocking {
            assertTrue(r.dao.noteList().isEmpty()); assertTrue(r.dao.projectList().isEmpty()); assertTrue(r.dao.sessionList().isEmpty()); assertTrue(r.dao.attachmentList().isEmpty())
            assertEquals(typesBefore, r.dao.workTypeList()); assertEquals(tagsBefore, r.dao.tags()); assertEquals(templatesBefore, r.dao.templateList())
            assertTrue(typesBefore.map { it.name }.containsAll(defaultWorkTypes)); assertTrue(tagsBefore.map { it.name }.containsAll(starterTags)); assertTrue(templatesBefore.map { it.name }.containsAll(starterTemplates.map { template -> template.first }))
            assertEquals(syntheticModel, r.dao.preference("model"))
        }
    }
}
