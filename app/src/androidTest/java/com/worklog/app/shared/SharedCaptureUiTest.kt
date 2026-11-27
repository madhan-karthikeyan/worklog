package com.worklog.app.shared

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.worklog.shared.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

class SharedCaptureUiTest {
    private val compose=createComposeRule()
    private var opened: WorklogDatabase? = null
    @get:Rule val lifecycle = RuleChain.outerRule(object : ExternalResource() { override fun after() { opened?.close() } }).around(compose)
    @Test fun rawNoteOnlyCaptureStaysUnorganisedAndSearchable() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val db=Room.inMemoryDatabaseBuilder<WorklogDatabase>(context).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        opened = db
        val platform=object:PlatformServices {
            override val platformName="test"
            override suspend fun importModel():String?=null
            override suspend fun export(name:String,content:String,mime:String):String?=null
            override suspend fun infer(model:String,prompt:String,grammar:String):String=error("unused")
            override fun sessionChanged()=Unit
            override fun requestNotifications()=Unit
        }
        val r=Repository(db,platform)
        runBlocking { r.initialize(); r.startSession(null) }
        compose.setContent { WorklogUi(r) }
        compose.waitUntil(10000) { compose.onAllNodesWithText("Save note").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("capture-note").performTextInput("Investigated ingestion gaps in the energy dataset.")
        compose.onNodeWithText("Save note").performScrollTo().performClick()
        compose.waitForIdle()
        compose.waitUntil(10000) { runBlocking { r.dao.noteList().isNotEmpty() } }
        // Inline confirmation remains visible while the recent note is opened.
        compose.onNodeWithTag("capture-confirmation").assertExists()
        val noteId = runBlocking { r.dao.noteList().single().id }
        compose.onNodeWithText("Open note").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Saved note").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Unorganised").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Organise manually").assertDoesNotExist()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithContentDescription("Journal").performClick()
        compose.onNodeWithText("Search notes and activities").performTextInput("ingestion")
        try { compose.onNodeWithText("Investigated ingestion gaps in the energy dataset.").performScrollTo().assertIsDisplayed() } catch (failure: AssertionError) {
            val notes = runBlocking { r.dao.noteList().map { it.id to r.dao.revision(it.currentRevisionId)?.text } }; val contexts = runBlocking { r.dao.contextList() }
            throw AssertionError("Search should show the raw note; notes=$notes, contexts=$contexts\n${compose.onRoot().printToString()}", failure)
        }
        runBlocking { assertTrue(r.dao.activityList().isEmpty()); assertEquals(1, r.dao.noteList().size) }
    }
}
