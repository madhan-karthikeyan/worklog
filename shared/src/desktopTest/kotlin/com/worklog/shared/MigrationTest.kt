package com.worklog.shared
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*
import java.nio.file.Files

class MigrationTest {
    @Test fun versionOneMigratesWithoutLosingTextProjectsOrDates() = runBlocking {
        val path=Files.createTempDirectory("worklog-migration").resolve("journal.db").toString()
        BundledSQLiteDriver().open(path).use { c ->
            c.execSQL("CREATE TABLE projects (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, description TEXT, status TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
            c.execSQL("CREATE TABLE work_entries (id TEXT NOT NULL PRIMARY KEY, projectId TEXT, workDate TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, rawNote TEXT NOT NULL, title TEXT, category TEXT, durationMinutes INTEGER, workCompleted TEXT, outcome TEXT, blockers TEXT, nextSteps TEXT, evidence TEXT, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
            c.execSQL("CREATE INDEX index_work_entries_projectId ON work_entries(projectId)");c.execSQL("CREATE INDEX index_work_entries_workDate_createdAt ON work_entries(workDate,createdAt)")
            c.execSQL("INSERT INTO projects VALUES ('project-1','Legacy project',NULL,'ARCHIVED',100,200)")
            c.execSQL("INSERT INTO work_entries VALUES ('entry-1','project-1','2025-01-02',100,200,'  Original wording  ',NULL,'Research',15,'Read the report',NULL,NULL,NULL,'doc/report.md')")
            c.execSQL("PRAGMA user_version=1")
        }
        val db=openDatabase(path)
        val services=object:PlatformServices {
            override val platformName="test"
            override suspend fun importModel():String?=null
            override suspend fun export(name:String,content:String,mime:String):String?=null
            override suspend fun infer(model:String,prompt:String,grammar:String):String=error("unused")
            override fun sessionChanged()=Unit
            override fun requestNotifications()=Unit
        }
        val r=Repository(db,services);r.initialize();r.initialize()
        val n=r.dao.note("entry-1")!!;assertEquals("  Original wording  ",r.dao.revision(n.currentRevisionId)!!.text)
        val a=r.dao.activityList().single();assertEquals("project-1",a.projectId);assertEquals("2025-01-02",a.workDate);assertEquals(900L,a.durationSeconds);assertEquals("",a.details().outcome);assertEquals(100L,a.createdAt);assertEquals(200L,a.updatedAt)
        assertEquals("ARCHIVED",r.dao.project("project-1")!!.status);db.close()
    }
}
