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
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.ByteArrayInputStream
import java.io.File

/** A private fixture directory and isolated DB; never cleans the actual user's app storage. */
class StorageSettingsDeviceTest {
    private val compose = createComposeRule()
    private var opened: WorklogDatabase? = null
    private var fixture: File? = null
    @get:Rule val lifecycle = RuleChain.outerRule(object : ExternalResource() {
        override fun after() { opened?.close(); fixture?.deleteRecursively() }
    }).around(compose)

    @Test fun showsUsageAndCleansOnlyConfirmedAbandonedImports() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directory = File(context.cacheDir, "storage-test-${newId()}").apply { mkdirs() }; fixture = directory
        val db = Room.inMemoryDatabaseBuilder<WorklogDatabase>(context).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build(); opened = db
        val store = JournalFileStore(directory) { openDatabase(context, it) }
        val r = Repository(db, object : PlatformServices {
            override val platformName = "test"
            override val localFilesAvailable = true
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
            override suspend fun localStorageUsage(current: List<AttachmentRow>) = store.localStorageUsage(current)
            override suspend fun cleanStaleImports(current: List<AttachmentRow>) = store.cleanStaleImports(current)
        })
        val saved = runBlocking {
            r.initialize(); val draft = r.ensureDraft()
            store.importAttachment(ByteArrayInputStream(byteArrayOf(1, 2)), "keep.txt", "text/plain", null, null).also { r.attachDraftFile(draft.id, it) }
        }
        val orphan = File(directory, "attachments/${newId()}").apply { writeBytes(byteArrayOf(3, 4, 5)); setLastModified(wallTime() - 48L * 60 * 60 * 1000) }
        compose.setContent { WorklogUi(r) }
        compose.waitUntil(10000) { compose.onAllNodesWithText("Start session").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Local storage"))
        compose.waitUntil(10000) { compose.onAllNodesWithText("Abandoned imports: 3 bytes · 1 file").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Clean abandoned imports").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick(); assertTrue(orphan.exists())
        compose.onNodeWithText("Clean abandoned imports").performClick()
        compose.onNodeWithText("Clean imports").performClick()
        compose.waitUntil(10000) { !orphan.exists() }
        compose.onNodeWithText("Removed 1 file · freed 3 bytes").performScrollTo().assertIsDisplayed()
        assertTrue(store.resolve(saved.storageName).exists())
        runBlocking { assertEquals(listOf(saved.id), r.dao.attachmentList().map { it.id }); assertFalse(r.dao.draft(QUICK_DRAFT)!!.closed) }
    }
}
