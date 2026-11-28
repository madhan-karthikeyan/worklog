package com.worklog.shared

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class ProfileLifecycleTest {
    private fun services() = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = error("No model in this test")
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }

    private suspend fun syncCatalogs(source: Repository, target: Repository) {
        val sourceTags = source.dao.tags(); val targetTags = target.dao.tags()
        val sourceTagNames = sourceTags.map { it.name.lowercase() }.toSet()
        targetTags.filterNot { it.name.lowercase() in sourceTagNames }.forEach { target.dao.deleteTag(it.id) }
        sourceTags.forEach { target.mergeSharedTag(it) }

        val sourceTypes = source.dao.workTypeList(); val targetTypes = target.dao.workTypeList()
        val sourceTypeNames = sourceTypes.map { it.name.lowercase() }.toSet()
        targetTypes.filterNot { it.name.lowercase() in sourceTypeNames }.forEach { target.dao.putWorkType(it.copy(archived = true)) }
        sourceTypes.forEach { target.mergeSharedWorkType(it) }
        target.dao.clearTemplates()
        source.dao.templateList().forEach { target.dao.putTemplate(it.copy(projectId = null)) }
        val sourceColorPrefs = source.dao.preferenceList().filter { it.key.startsWith("tagColor:") }.associateBy { it.key }
        target.dao.preferenceList().filter { it.key.startsWith("tagColor:") && it.key !in sourceColorPrefs }.forEach { target.dao.deletePreference(it.key) }
        sourceColorPrefs.values.forEach { target.dao.putPreference(it) }
    }

    @Test fun profileDatabasesAreFullyIsolated() = runBlocking {
        val dir = Files.createTempDirectory("worklog-profile-test")
        val dbWorkFile = dir.resolve("worklog.db").toString()
        val dbDemoFile = dir.resolve("worklog-demo.db").toString()

        val dbWork = openDatabase(dbWorkFile)
        val repoWork = Repository(dbWork, services())
        repoWork.initialize()

        val dbDemo = openDatabase(dbDemoFile)
        val repoDemo = Repository(dbDemo, services())
        repoDemo.initialize()

        // Work profile creates data
        repoWork.project(null, "Work Project", "Primary client work")
        val workProject = repoWork.dao.projectList().first()
        val workNote = repoWork.capture("Logged hours for Work Project")
        repoWork.changeNoteContext(workNote.id, workProject.id, null)
        repoWork.startSession(workProject.id)

        // Demo profile has 0 notes, 0 projects, 0 sessions
        assertTrue("Demo notes must be empty", repoDemo.dao.noteList().isEmpty())
        assertTrue("Demo projects must be empty", repoDemo.dao.projectList().isEmpty())
        assertNull("Demo current session must be null", repoDemo.dao.currentSession())

        // Demo captures a note
        val demoNote = repoDemo.capture("Demo exploration note")

        // Work profile does NOT see demo note
        assertFalse(repoWork.dao.noteList().any { it.id == demoNote.id })
        // Demo profile does NOT see work note
        assertFalse(repoDemo.dao.noteList().any { it.id == workNote.id })

        dbWork.close()
        dbDemo.close()
    }

    @Test fun profileSwitchingGuardBlocksActiveTimer() = runBlocking {
        val dir = Files.createTempDirectory("worklog-timer-guard")
        val dbWork = openDatabase(dir.resolve("work.db").toString())
        val repoWork = Repository(dbWork, services())
        repoWork.initialize()

        repoWork.startSession(null)
        val session = repoWork.dao.currentSession()
        assertNotNull(session)
        assertEquals("ACTIVE", session!!.state)

        // Switch profile requirement check
        val activeSessionError = assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                require(repoWork.dao.currentSession()?.state != "ACTIVE") {
                    "Pause or stop the running timer before switching profiles."
                }
            }
        }
        assertEquals("Pause or stop the running timer before switching profiles.", activeSessionError.message)

        // Pause session
        repoWork.changeSession(session.id, "pause", session.revision)
        assertEquals("PAUSED", repoWork.dao.currentSession()!!.state)

        // Switch profile requirement check now succeeds
        require(repoWork.dao.currentSession()?.state != "ACTIVE")

        dbWork.close()
    }

    @Test fun sharedCatalogSynchronizationCopiesAndMergesTaxonomyAndTemplates() = runBlocking {
        val dir = Files.createTempDirectory("worklog-catalog-sync")
        val dbSource = openDatabase(dir.resolve("source.db").toString())
        val repoSource = Repository(dbSource, services())
        repoSource.initialize()

        val dbTarget = openDatabase(dir.resolve("target.db").toString())
        val repoTarget = Repository(dbTarget, services())
        repoTarget.initialize()

        // Modify source catalog
        repoSource.saveTag(null, "infrastructure")
        val customTag = repoSource.dao.tags().first { it.name == "infrastructure" }
        repoSource.preference("tagColor:${customTag.id}", "#ff5555")

        repoSource.saveWorkType(null, "DevOps", 0xff00ff00L)
        val devOpsType = repoSource.dao.workTypeList().first { it.name == "DevOps" }

        repoSource.saveTemplate(TemplateRow("tpl-infra", "Infra Setup", "Cluster specs:\nNodes:", null, null, true))

        // Create a collision in target DB: same name but different ID
        val targetCollidingTag = TagRow("target-infra-id", "infrastructure")
        repoTarget.dao.putTag(targetCollidingTag)
        val targetNote = repoTarget.capture("Note in target using local tag")
        repoTarget.dao.putNoteTag(NoteTagRow(targetNote.id, targetCollidingTag.id))

        val targetCollidingType = WorkTypeRow("target-devops-id", "DevOps", 0xffff0000L, 99, false)
        repoTarget.dao.putWorkType(targetCollidingType)
        repoTarget.changeNoteContext(targetNote.id, null, targetCollidingType.id)

        // Perform synchronization
        syncCatalogs(repoSource, repoTarget)

        // Verify tags synced and collided tag reassigned
        val targetTags = repoTarget.dao.tags()
        assertTrue("Target must have synced tag id", targetTags.any { it.id == customTag.id && it.name == "infrastructure" })
        assertFalse("Target must not keep old colliding tag id", targetTags.any { it.id == "target-infra-id" })
        assertEquals(customTag.id, repoTarget.dao.noteTagList().first { it.noteId == targetNote.id }.tagId)
        assertEquals("#ff5555", repoTarget.dao.preference("tagColor:${customTag.id}"))

        // Verify work type merged
        val targetTypes = repoTarget.dao.workTypeList()
        assertTrue("Target must have DevOps with source id", targetTypes.any { it.id == devOpsType.id && it.name == "DevOps" })
        assertFalse("Old colliding type must be deleted or renamed", targetTypes.any { it.id == "target-devops-id" && it.name == "DevOps" })
        assertEquals(devOpsType.id, repoTarget.dao.context(targetNote.id)!!.workTypeId)

        // Verify template synced
        val targetTemplates = repoTarget.dao.templateList()
        assertTrue("Target must have template", targetTemplates.any { it.id == "tpl-infra" && it.name == "Infra Setup" })

        dbSource.close()
        dbTarget.close()
    }

    @Test fun profileDeletionPreservesCrossProfileSharedAttachments() = runBlocking {
        val dir = Files.createTempDirectory("worklog-attachment-isolation")
        val db1 = openDatabase(dir.resolve("p1.db").toString())
        val r1 = Repository(db1, services())
        r1.initialize()

        val db2 = openDatabase(dir.resolve("p2.db").toString())
        val r2 = Repository(db2, services())
        r2.initialize()

        val fileShared = AttachmentRow("att-1", null, null, "shared.pdf", "application/pdf", "shared.pdf", "shared-hash", 1024L, 100L)
        val filePrivate = AttachmentRow("att-2", null, null, "p2-private.txt", "text/plain", "p2-private.txt", "private-hash", 512L, 100L)

        r1.dao.putAttachment(fileShared)
        r2.dao.putAttachment(fileShared)
        r2.dao.putAttachment(filePrivate)

        // Calculate other references when deleting p2
        val otherReferences = listOf(r1).flatMap { other ->
            other.dao.attachmentList().map { row -> row.storageName }
        }.toSet()

        assertTrue("shared.pdf must be in otherReferences", "shared.pdf" in otherReferences)

        val p2AttachmentsToDelete = r2.dao.attachmentList().filterNot { it.storageName in otherReferences }
        assertEquals(1, p2AttachmentsToDelete.size)
        assertEquals("p2-private.txt", p2AttachmentsToDelete.single().storageName)

        db1.close()
        db2.close()
    }
}
