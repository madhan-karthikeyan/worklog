package com.worklog.shared

import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupTest {
    private fun platform() = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }
    @Test fun sqliteAndAttachmentPackageRestoresExactHistoryRelationshipsAndLabels() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-backup-test").toFile(); val database = File(root,"worklog.db"); val db = openDatabase(database.path); val r = Repository(db,platform());r.initialize()
        try {
            r.project(null,"Job prep","");val p=r.dao.projectList().single();val type=r.dao.workTypeList().first { it.name=="Debug" };val n=r.capture("  Fixed SQL joins 👩‍💻\n",p.id,type.id)
            val a=r.saveActivity(null,n.currentRevisionId,null,null,"2026-11-26",ActivityData(title="Joins",tags=listOf("sql")),"25","APPROXIMATE")
            r.updateMeta(a.id) { it.copy(pinned=true) };r.saveReflection(ReflectionRow("2026-11-26","DAY","Kept a journal","","","",1))
            val store=JournalFileStore(root,::openDatabase);val attachment=store.importAttachment(ByteArrayInputStream("Local evidence".toByteArray()),"evidence.txt","text/plain",a.id,null);r.dao.putAttachment(attachment)
            val archive=store.createBackup(database);assertTrue(archive.length()>0)
            r.deleteNote(n.id);val snapshot=store.prepareRestore(archive.inputStream());r.restoreBackup(snapshot)
            assertEquals("  Fixed SQL joins 👩‍💻\n",r.dao.revision(n.currentRevisionId)!!.text);assertEquals(p.id,r.dao.activity(a.id)!!.projectId);assertEquals(1500L,r.dao.activity(a.id)!!.durationSeconds);assertTrue(r.dao.meta(a.id)!!.pinned);assertEquals(type.id,r.dao.meta(a.id)!!.workTypeId)
            assertEquals("Local evidence",store.resolve(r.dao.attachmentList().single().storageName).readText());assertEquals("Kept a journal",r.dao.reflectionList().single().accomplishment)
            archive.delete()
        } finally { db.close();root.deleteRecursively() }
    }
    @Test fun malformedRestoreRollsBackAndAnActiveSessionCannotBeReplaced() = runBlocking<Unit> {
        val root=Files.createTempDirectory("worklog-restore-test").toFile();val db=openDatabase(File(root,"worklog.db").path);val r=Repository(db,platform());r.initialize()
        try {
            val n=r.capture("Keep this exact current journal");val snapshot=snapshotDatabase(db)
            assertThrows(IllegalArgumentException::class.java) { runBlocking { r.restoreBackup(snapshot.copy(journal=snapshot.journal.copy(revisions=emptyList()))) } }
            assertEquals("Keep this exact current journal",r.dao.revision(n.currentRevisionId)!!.text)
            r.startSession(null)
            assertThrows(IllegalArgumentException::class.java) { runBlocking { r.restoreBackup(snapshot) } };assertNotNull(r.dao.currentSession());assertNotNull(r.dao.note(n.id))
        } finally { db.close();root.deleteRecursively() }
    }
    @Test fun zipTraversalAndCorruptBackupAreRejectedBeforeChangingJournal() = runBlocking<Unit> {
        val root=Files.createTempDirectory("worklog-archive-test").toFile();val store=JournalFileStore(root,::openDatabase)
        try {
            val bad=File(root,"bad.worklog");ZipOutputStream(bad.outputStream()).use { it.putNextEntry(ZipEntry("../escape"));it.write("x".toByteArray());it.closeEntry() }
            assertThrows(IllegalArgumentException::class.java) { runBlocking { store.prepareRestore(bad.inputStream()) } };assertFalse(File(root.parentFile,"escape").exists())
            assertThrows(Exception::class.java) { runBlocking { store.prepareRestore(ByteArrayInputStream("not a backup".toByteArray())) } }
        } finally { root.deleteRecursively() }
    }
}
