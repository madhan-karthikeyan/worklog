package com.worklog.shared

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.Assert.*
import java.io.File
import java.nio.file.Files

class UpgradeMigrationTest {
    @Test fun realVersionTwoSchemaMigratesPreservingOriginalNotesAssociationsAndPausedSession() = runBlocking {
        val path = Files.createTempDirectory("worklog-v2-upgrade").resolve("journal.db").toString()
        val schema = worklogJson.parseToJsonElement(File("schemas/com.worklog.shared.WorklogDatabase/2.json").readText()).jsonObject["database"]!!.jsonObject
        BundledSQLiteDriver().open(path).use { c ->
            schema["entities"]!!.jsonArray.forEach { value -> val entity = value.jsonObject; val table = entity["tableName"]!!.jsonPrimitive.content
                c.execSQL(entity["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray?.forEach { index -> c.execSQL(index.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            c.execSQL("INSERT INTO projects VALUES ('p','Job prep','Original description','ACTIVE',10,20)")
            c.execSQL("INSERT INTO raw_notes VALUES ('n','r',10,20)")
            c.prepare("INSERT INTO raw_revisions VALUES ('r','n',1,?,?,10)").use { statement -> statement.bindText(1,"  Original SQL note 👩‍💻\n"); statement.bindText(2,sha256("  Original SQL note 👩‍💻\n")); statement.step() }
            c.execSQL("INSERT INTO activities VALUES ('a','r',NULL,'p','2026-11-25','{\"category\":\"Learning\"}',1800,'APPROXIMATE',0,10,20)")
            c.execSQL("INSERT INTO work_sessions VALUES ('s','p','PAUSED',10,NULL,1234,'old-boot',NULL,3,0)")
            c.execSQL("INSERT INTO preferences VALUES ('legacyImported','true')"); c.execSQL("PRAGMA user_version=2")
        }
        val db = openDatabase(path)
        val platform = object : PlatformServices {
            override val platformName = "test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        }
        val r = Repository(db, platform); r.initialize()
        assertEquals("  Original SQL note 👩‍💻\n", r.dao.revision("r")!!.text)
        val a = r.dao.activity("a")!!; assertEquals("p", a.projectId); assertEquals(1800L, a.durationSeconds); assertEquals("APPROXIMATE", a.durationQualifier); assertEquals(20L, a.updatedAt)
        assertEquals("Learn", r.dao.workTypeList().first { it.id == r.dao.meta("a")!!.workTypeId }.name)
        val s = r.dao.session("s")!!; assertEquals("PAUSED", s.state); assertEquals(1234L, r.elapsed(s))
        assertTrue(r.dao.workTypeList().map { it.name }.containsAll(defaultWorkTypes)); assertTrue(r.dao.templateList().map { it.name }.containsAll(starterTemplates.map { template -> template.first })); assertTrue(r.dao.tags().map { it.name }.containsAll(starterTags)); assertEquals(1, r.dao.noteList().size); db.close()
    }
}
