package com.worklog.shared

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CaptureMigrationTest {
    private fun versionThree(path: String) {
        val schema = worklogJson.parseToJsonElement(File("schemas/com.worklog.shared.WorklogDatabase/3.json").readText()).jsonObject["database"]!!.jsonObject
        BundledSQLiteDriver().open(path).use { c ->
            schema["entities"]!!.jsonArray.forEach { value -> val entity = value.jsonObject; val table = entity["tableName"]!!.jsonPrimitive.content
                c.execSQL(entity["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray?.forEach { c.execSQL(it.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            c.execSQL("INSERT INTO projects VALUES ('p','Original project','Keep description','ARCHIVED',10,20)")
            c.execSQL("INSERT INTO raw_notes VALUES ('n','r',10,20)")
            c.prepare("INSERT INTO raw_revisions VALUES ('r','n',1,?,?,10)").use { s -> s.bindText(1,"  Keep exact note 👩‍💻\n"); s.bindText(2,sha256("  Keep exact note 👩‍💻\n")); s.step() }
            c.execSQL("INSERT INTO attachments VALUES ('old-file',NULL,'p','old.txt','text/plain','attachments/old-file','${sha256("old evidence")}',12,20)")
            c.execSQL("INSERT INTO preferences VALUES ('legacyImported','true')"); c.execSQL("INSERT INTO preferences VALUES ('journalUpgrade','3')")
            c.execSQL("INSERT INTO work_sessions VALUES ('s','p','PAUSED',10,NULL,1234,'old-boot',NULL,3,0)")
            c.execSQL("PRAGMA user_version=3")
        }
    }
    private fun versionSeven(path: String) {
        val schema = worklogJson.parseToJsonElement(File("schemas/com.worklog.shared.WorklogDatabase/7.json").readText()).jsonObject["database"]!!.jsonObject
        BundledSQLiteDriver().open(path).use { c ->
            schema["entities"]!!.jsonArray.forEach { value -> val entity = value.jsonObject; val table = entity["tableName"]!!.jsonPrimitive.content
                c.execSQL(entity["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray?.forEach { c.execSQL(it.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            c.execSQL("INSERT INTO projects VALUES ('p','Existing project','Keep it','ACTIVE',10,20)")
            c.execSQL("INSERT INTO work_types VALUES ('type','Debug',4282532416,0,0)")
            c.execSQL("INSERT INTO work_sessions VALUES ('s','p','ENDED',10,20,10000,'boot',NULL,2,0,NULL,'type')")
            c.execSQL("INSERT INTO raw_notes VALUES ('n','r',10,20)")
            c.execSQL("INSERT INTO raw_revisions VALUES ('r','n',1,'Keep this note','${sha256("Keep this note")}',10)")
            c.execSQL("INSERT INTO note_context VALUES ('n','p','type',NULL)")
            c.execSQL("INSERT INTO tags VALUES ('tag','bug')")
            c.execSQL("INSERT INTO capture_drafts VALUES ('draft','Keep unfinished','p','type',NULL,NULL,NULL,30,0,NULL,0,NULL)")
            c.execSQL("PRAGMA user_version=7")
        }
    }

    @Test fun versionSevenMigrationAddsSessionAndNoteTagRelationsWithoutChangingExistingRows() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-v7-migration").toFile(); val path = File(root, "journal.db").path
        versionSeven(path)
        val db = openDatabase(path)
        try {
            val dao = db.dao()
            assertEquals("Keep this note", dao.revision("r")!!.text)
            assertEquals("p", dao.context("n")!!.projectId); assertNull(dao.context("n")!!.sessionId)
            assertEquals("Keep unfinished", dao.draft("draft")!!.text); assertEquals("", dao.draft("draft")!!.tagIds)
            assertEquals("ENDED", dao.session("s")!!.state); assertEquals("Debug", dao.workTypeList().single().name)
            dao.putNoteTag(NoteTagRow("n", "tag"))
            assertEquals(listOf(NoteTagRow("n", "tag")), dao.noteTagList())
        } finally { db.close(); root.deleteRecursively() }
    }
    @Test fun migrationPreservesOldAttachmentMetadataRawTextAndPausedSession() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-v4-migration").toFile(); val path = File(root,"journal.db").path; versionThree(path)
        val db = openDatabase(path)
        try {
            val d = db.dao(); assertEquals("  Keep exact note 👩‍💻\n", d.revision("r")!!.text); assertEquals("Keep description", d.project("p")!!.description)
            val a = d.attachmentList().single(); assertEquals("old-file", a.id); assertEquals("attachments/old-file", a.storageName); assertEquals("old.txt", a.name); assertEquals("p", a.projectId); assertEquals("", a.caption); assertNull(a.noteId); assertNull(a.draftId)
            assertEquals("PAUSED", d.session("s")!!.state); assertEquals(1234L, d.session("s")!!.knownActiveMs)
            d.putDraft(CaptureDraftRow(newId(), "New draft", updatedAt = wallTime())); d.putSource(CaptureSourceRow("n", "Source", "https://example.invalid", null))
        } finally { db.close(); root.deleteRecursively() }
    }
    @Test fun genuineVersionThreeBackupMigratesAndRestoresItsOriginalEvidence() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-v3-backup").toFile(); val path = File(root,"old.db"); versionThree(path.path)
        val archive = File(root,"old.worklog"); val hash = MessageDigest.getInstance("SHA-256").digest(path.readBytes()).joinToString("") { "%02x".format(it) }
        ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write("{\"format\":\"Worklog backup\",\"version\":1,\"databaseSha256\":\"$hash\",\"createdAt\":1}".toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("journal.sqlite")); zip.write(path.readBytes()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("attachments/old-file")); zip.write("old evidence".toByteArray()); zip.closeEntry()
        }
        try {
            val store = JournalFileStore(root, ::openDatabase); val snapshot = store.prepareRestore(archive.inputStream())
            assertEquals("  Keep exact note 👩‍💻\n", snapshot.journal.revisions.single().text); assertEquals("old evidence", store.resolve(snapshot.attachments.single().storageName).readText())
            assertTrue(snapshot.drafts.isEmpty()); assertTrue(snapshot.sources.isEmpty()); assertEquals("", snapshot.attachments.single().caption)
        } finally { root.deleteRecursively() }
    }
}
