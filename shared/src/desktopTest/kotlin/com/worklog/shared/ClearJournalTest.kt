package com.worklog.shared

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class ClearJournalTest {
    private fun services() = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = error("Unused")
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }

    @Test fun clearingRecordsKeepsTypesTagsTemplatesAndPreferences() = runBlocking {
        val root = Files.createTempDirectory("worklog-clear-test"); val db = openDatabase(root.resolve("journal.db").toString()); val r = Repository(db, services())
        try {
            r.initialize()
            val typesBefore = r.dao.workTypeList(); val tagsBefore = r.dao.tags(); val templatesBefore = r.dao.templateList()
            val model = "/fixture/model.gguf"; r.preference("model", model); r.preference("theme", "Dark")
            val p = r.project(null, "Temporary project", "")
            val item = r.saveWorkItem(null, p.id, "Temporary item", status = "IN_PROGRESS")
            val note = r.capture("Temporary recorded note", p.id, typesBefore.first().id, item.id)
            r.saveActivity(null, note.currentRevisionId, null, p.id, today(), ActivityData(workPerformed = "Temporary activity"), "", "EXACT")
            r.startSession(p.id, workTypeId = typesBefore.first().id, workItemId = item.id).also { r.changeSession(it.id, "end", it.revision) }
            r.clearRecordedData()
            assertTrue(r.dao.noteList().isEmpty()); assertTrue(r.dao.activityList().isEmpty()); assertTrue(r.dao.sessionList().isEmpty())
            assertTrue(r.dao.projectList().isEmpty()); assertTrue(r.dao.workItemList().isEmpty()); assertTrue(r.dao.manualTimeList().isEmpty()); assertTrue(r.dao.attachmentList().isEmpty())
            assertEquals(typesBefore, r.dao.workTypeList()); assertEquals(tagsBefore, r.dao.tags()); assertEquals(templatesBefore.map { it.copy(projectId = null) }, r.dao.templateList().map { it.copy(projectId = null) })
            assertEquals(model, r.dao.preference("model")); assertEquals("Dark", r.dao.preference("theme"))
        } finally { db.close(); root.toFile().deleteRecursively() }
    }
}
