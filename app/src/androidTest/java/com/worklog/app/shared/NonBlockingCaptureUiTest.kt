package com.worklog.app.shared

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.worklog.shared.*
import kotlinx.coroutines.*
import org.junit.Test
import org.junit.Rule
import org.junit.Assert.*
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

class NonBlockingCaptureUiTest {
    private val compose = createComposeRule()
    private var opened: WorklogDatabase? = null
    @get:Rule val lifecycle = RuleChain.outerRule(object : ExternalResource() { override fun after() { opened?.close() } }).around(compose)
    @Test fun navigationAndSecondCaptureRemainAvailableWhileAiIsRunning() {
        val db = Room.inMemoryDatabaseBuilder<WorklogDatabase>(ApplicationProvider.getApplicationContext<Context>()).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        opened = db
        val processing = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        lateinit var r: Repository
        val platform = object : PlatformServices {
            override val platformName = "test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = awaitCancellation()
            override fun processingRequested() { processing.launch { r.processPending() } }
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        }
        r = Repository(db, platform)
        runBlocking { r.initialize(); r.preference("model", "fake.gguf"); r.preference("autoExtract", "true"); r.project(null, "Job prep", ""); val p = r.dao.projectList().single(); r.preference("captureProject", p.id); r.startSession(p.id) }
        try {
            compose.setContent { WorklogUi(r) }
            compose.waitUntil(10000) { compose.onAllNodesWithText("Save note").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("capture-note").performTextInput("First saved work note")
            compose.onNodeWithText("Save note").performScrollTo().performClick()
            // Drain the UI work triggered by capture/focus changes before polling Room.
            compose.waitForIdle()
            try {
                compose.waitUntil(10000) { runBlocking { r.dao.runList().any { it.status == "RUNNING" } } }
            } catch (failure: ComposeTimeoutException) {
                val state = runBlocking { "notes=${r.dao.noteList().size}, runs=${r.dao.runList().map { it.status }}, model=${r.dao.preference("model") != null}, auto=${r.dao.preference("autoExtract")}" }
                throw AssertionError("Capture did not start the synthetic model: $state\n${compose.onRoot().printToString()}", failure)
            }
            compose.onNodeWithContentDescription("Insights").performClick()
            compose.onNodeWithText("This week").assertIsDisplayed()
            compose.onNodeWithContentDescription("Journal").performClick()
            compose.onNodeWithText("Search notes and activities").assertIsDisplayed()
            compose.onNodeWithContentDescription("Home").performClick()
            compose.waitForIdle()
            compose.waitUntil(10000) { compose.onAllNodesWithTag("capture-note").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("capture-note").performTextInput("Second saved work note")
            compose.onNodeWithText("Save note").performScrollTo().performClick()
            compose.waitUntil(10000) { runBlocking { r.dao.noteList().size == 2 } }
            runBlocking { val project = r.dao.projectList().single(); assertTrue(r.dao.contextList().all { it.projectId == project.id }); r.dao.runList().forEach { r.cancelExtraction(it.id) } }
        } finally { runBlocking { processing.coroutineContext[Job]!!.cancelAndJoin() } }
    }
    @Test fun colouredWorkTypesRenderOnActivityCardsAndInSettings() {
        val db = Room.inMemoryDatabaseBuilder<WorklogDatabase>(ApplicationProvider.getApplicationContext<Context>()).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        opened = db
        val platform = object : PlatformServices {
            override val platformName = "test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String,content: String,mime: String): String? = null
            override suspend fun infer(model: String,prompt: String,grammar: String): String = error("unused")
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        }
        val r = Repository(db,platform)
        runBlocking {
            r.initialize();val type = r.dao.workTypeList().first { it.name == "Debug" };val n = r.capture("Fixed a synthetic test query",workTypeId=type.id);r.startSession(null)
            r.saveActivity(null,n.currentRevisionId,null,null,today(),ActivityData(title="Debug fixture"),"","EXACT")
        }
        compose.setContent { WorklogUi(r) }
        compose.waitUntil(10000) { compose.onAllNodesWithText("Save note").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Journal").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Debug fixture").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Debug fixture").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Manage work types").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Develop").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Develop").assertIsDisplayed()
    }
}
