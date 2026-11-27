package com.worklog.app.shared
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.worklog.shared.*
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*

class SharedPersistenceTest {
    @Test fun rawCaptureApprovalAndSessionSurviveDatabaseReopen() = runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>();val file=context.getDatabasePath("shared-device-test.db");context.deleteDatabase(file.name)
        fun database()=Room.databaseBuilder<WorklogDatabase>(context,file.absolutePath).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        val platform=object:PlatformServices {
            override val platformName="test"
            override suspend fun importModel():String?=null
            override suspend fun export(name:String,content:String,mime:String):String?=null
            override suspend fun infer(model:String,prompt:String,grammar:String):String=error("unused")
            override fun sessionChanged()=Unit
            override fun requestNotifications()=Unit
        }
        var db=database();var r=Repository(db,platform)
        try {
            r.initialize();r.project(null,"Device test project","");val project=r.dao.projectList().single();val n=r.capture("Device test: checked offline persistence.");val a=r.saveActivity(null,n.currentRevisionId,null,project.id,"2026-11-26",ActivityData(workPerformed="Checked persistence"),"5","EXACT");r.startSession(project.id);val session=r.dao.currentSession()!!
            db.close();db=database();r=Repository(db,platform);r.initialize()
            assertEquals("Device test: checked offline persistence.",r.dao.revision(n.currentRevisionId)!!.text);assertEquals(project.id,r.dao.activity(a.id)!!.projectId);assertEquals(session.id,r.dao.currentSession()!!.id)
            r.changeSession(session.id,"pause");assertEquals("PAUSED",r.dao.currentSession()!!.state)
            r.archive(project);assertNotNull(r.dao.activity(a.id));r.deleteNote(n.id);assertNull(r.dao.activity(a.id))
        } finally { db.close();context.deleteDatabase(file.name) }
    }
}
