package com.worklog.app.shared

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.worklog.shared.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*
import java.io.ByteArrayInputStream
import java.io.File

class LocalBackupDeviceTest {
    @Test fun isolatedDatabaseAndLocalEvidenceRoundTripWithoutTouchingRealJournal() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directory = File(context.cacheDir,"backup-device-test-${newId()}").apply { mkdirs() }
        val database = File(directory,"fixture.db"); val db = openDatabase(context,database.path)
        val store = JournalFileStore(context.filesDir) { openDatabase(context,it) }
        val platform = object : PlatformServices {
            override val platformName = "test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String,content: String,mime: String): String? = null
            override suspend fun infer(model: String,prompt: String,grammar: String): String = error("unused")
            override suspend fun removeUnusedAttachments(candidates: List<AttachmentRow>, current: List<AttachmentRow>) { store.removeUnusedAttachments(candidates, current) }
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        }
        val repository = Repository(db,platform)
        var imported: AttachmentRow? = null; var restored: BackupSnapshot? = null; var archive: File? = null
        try {
            repository.initialize();repository.project(null,"Fixture project","");val project = repository.dao.projectList().single()
            val type = repository.dao.workTypeList().first { it.name == "Debug" };val note = repository.capture("  Synthetic backup evidence 👩‍💻\n",project.id,type.id)
            val activity = repository.saveActivity(null,note.currentRevisionId,null,null,today(),ActivityData(title="Backup test"),"10","EXACT")
            val file = store.importAttachment(ByteArrayInputStream("Synthetic local evidence".toByteArray()),"fixture.txt","text/plain",activity.id,null);imported = file;repository.dao.putAttachment(file)
            val uri = FileProvider.getUriForFile(context,context.packageName+".files",store.resolve(file.storageName))
            assertEquals("Synthetic local evidence",context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() })
            val backup = store.createBackup(database);archive = backup;repository.deleteNote(note.id)
            assertFalse(File(context.filesDir,file.storageName).exists())
            val snapshot = store.prepareRestore(backup.inputStream());restored = snapshot;repository.restoreBackup(snapshot)
            assertEquals("  Synthetic backup evidence 👩‍💻\n",repository.dao.revision(note.currentRevisionId)!!.text)
            assertEquals(project.id,repository.dao.activity(activity.id)!!.projectId);assertEquals(type.id,repository.dao.meta(activity.id)!!.workTypeId)
            assertEquals("Synthetic local evidence",store.resolve(repository.dao.attachmentList().single().storageName).readText())
            val restoredFile = repository.dao.attachmentList().single(); repository.removeAttachment(restoredFile.id)
            assertFalse(File(context.filesDir,restoredFile.storageName).exists()); assertNotNull(repository.dao.note(note.id))
        } finally {
            db.close();restored?.let { store.discardUnusedRestore(it,emptyList()) };imported?.let { store.removeUnusedAttachments(listOf(it),emptyList()) };archive?.delete();directory.deleteRecursively()
        }
    }
}
