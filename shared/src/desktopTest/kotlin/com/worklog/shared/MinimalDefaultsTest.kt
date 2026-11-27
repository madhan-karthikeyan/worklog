package com.worklog.shared

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class MinimalDefaultsTest {
    private fun services() = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = error("No model in this test")
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }

    @Test fun freshInstallSeedsOnlyTheShortCatalogAndExactOutlines() = runBlocking {
        val db = openDatabase(Files.createTempDirectory("worklog-minimal-defaults").resolve("journal.db").toString())
        val repository = Repository(db, services())
        repository.initialize()

        assertEquals(listOf("Develop", "Debug", "Research", "Learn", "Analysis", "Testing", "Data Cleaning", "Visualization", "Code Review", "Documentation", "Planning", "Meeting", "Other"), repository.dao.workTypeList().map { it.name })
        assertEquals(listOf("python", "sql", "pandas", "etl", "data", "energy", "research", "bug", "meeting", "report", "follow-up", "learning").toSet(), repository.dao.tags().map { it.name }.toSet())
        val templates = repository.dao.templateList().associate { it.name to it.text }
        assertEquals(starterTemplates.map { it.first }.toSet(), templates.keys)
        starterTemplates.forEach { (name, body, _) -> assertEquals(body, templates[name]) }
        db.close()
    }

    @Test fun updateRenamesSeededDefaultsButKeepsHistoryAndCustomItems() = runBlocking {
        val path = Files.createTempDirectory("worklog-minimal-upgrade").resolve("journal.db").toString()
        var db = openDatabase(path)
        var repository = Repository(db, services())
        repository.initialize()

        val meeting = repository.dao.workTypeList().first { it.name == "Meeting" }
        val visualization = repository.dao.workTypeList().first { it.name == "Visualization" }
        val researchTemplate = repository.dao.templateList().first { it.name == "Research" }
        val note = repository.capture("Discussed the cleaned energy dataset")
        repository.changeNoteContext(note.id, null, meeting.id)
        val usedTag = repository.dao.tags().first { it.name == "data" }
        repository.dao.putNoteTag(NoteTagRow(note.id, usedTag.id))
        repository.saveTemplate(TemplateRow("custom-template", "My outline", "Personal fields:\n", null, null, false))
        repository.saveWorkType(null, "My type", workTypeColors[0])

        repository.dao.putWorkType(meeting.copy(name = "Meeting / Discussion"))
        repository.dao.putWorkType(visualization.copy(name = "Data Visualization"))
        val maintenance = WorkTypeRow("old-maintenance", "Maintenance", workTypeColors[1], 16, false)
        repository.dao.putWorkType(maintenance)
        val obsoleteUnusedTag = TagRow("old-dashboard-tag", "dashboard")
        val obsoleteUsedTag = TagRow("old-quality-tag", "data-quality")
        repository.dao.putTag(obsoleteUnusedTag); repository.dao.putTag(obsoleteUsedTag)
        repository.dao.putNoteTag(NoteTagRow(note.id, obsoleteUsedTag.id))
        repository.dao.putTemplate(researchTemplate.copy(name = "Research session", text = "Investigated: \nFound: \nNext: "))
        repository.dao.putTemplate(TemplateRow("old-code-review-template", "Code review", "Reviewed: \nFeedback: \nFollow-up: ", null, null, false))
        repository.dao.putTemplate(TemplateRow("old-dashboard-template", "Dashboard update", "Data/source: \nChange: \nValidation: \nOpen issue: ", null, null, false))
        repository.dao.deletePreference("minimalDefaultsProfile")
        db.close()

        db = openDatabase(path)
        repository = Repository(db, services())
        repository.initialize()
        val types = repository.dao.workTypeList()
        assertTrue(types.any { it.id == meeting.id && it.name == "Meeting" && !it.archived })
        assertTrue(types.any { it.id == visualization.id && it.name == "Visualization" && !it.archived })
        assertTrue(types.any { it.id == maintenance.id && it.archived })
        assertTrue(types.any { it.name == "My type" && !it.archived })
        assertEquals(meeting.id, repository.dao.context(note.id)!!.workTypeId)
        assertEquals(setOf("data", "data-quality"), repository.dao.noteTagList().filter { it.noteId == note.id }.map { repository.dao.tags().first { tag -> tag.id == it.tagId }.name }.toSet())
        assertFalse(repository.dao.tags().any { it.id == obsoleteUnusedTag.id })
        val templates = repository.dao.templateList()
        assertEquals("Topic:\nSources:\nFindings:\nConclusion:", templates.first { it.id == researchTemplate.id }.text)
        assertTrue(templates.any { it.id == "custom-template" })
        assertFalse(templates.any { it.name == "Code review" || it.name == "Dashboard update" })
        assertEquals((starterTemplates.map { it.first } + "My outline").toSet(), templates.map { it.name }.toSet())
        db.close()
    }

    @Test fun projectIconPickerUsesTheSmallSetAndMapsOldSelections() {
        assertEquals(listOf("briefcase-business", "database", "chart-no-axes-combined", "graduation-cap", "book-open", "code", "workflow", "brain-circuit", "zap", "folder"), projectIconChoices)
        assertEquals("folder", projectIconName(null))
        assertEquals("code", projectIconName("Terminal"))
        assertEquals("briefcase-business", projectIconName("Briefcase"))
        assertEquals("book-open", projectIconName("Book"))
        projectIconChoices.forEach { assertEquals(24f, navIcon(it).viewportWidth) }
    }
}
