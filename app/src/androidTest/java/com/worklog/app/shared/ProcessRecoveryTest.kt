package com.worklog.app.shared

import android.content.Context
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.worklog.shared.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*
import java.io.File

class ProcessRecoveryTest {
    @Test fun entryAndSessionRecoverAcrossProcessRestart() = runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val phase=InstrumentationRegistry.getArguments().getString("phase") ?: "both"
        val name="process-recovery-test.db";val marker=File(context.filesDir,"process-recovery-test.ids")
        if(phase!="verify") { context.deleteDatabase(name);marker.delete() }
        val db=Room.databaseBuilder<WorklogDatabase>(context,context.getDatabasePath(name).absolutePath).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        val platform=object:PlatformServices {
            override val platformName="test"
            override suspend fun importModel():String?=null
            override suspend fun export(name:String,content:String,mime:String):String?=null
            override suspend fun infer(model:String,prompt:String,grammar:String):String=error("unused")
            override fun sessionChanged()=Unit
            override fun requestNotifications()=Unit
        }
        val r=Repository(db,platform)
        try {
            r.initialize()
            if(phase!="verify") {
                r.project(null,"Recovery test","");val project=r.dao.projectList().single();val n=r.capture("Synthetic process recovery note");val a=r.saveActivity(null,n.currentRevisionId,null,project.id,"2026-11-26",ActivityData(),"","EXACT");r.startSession(project.id);r.checkpointSession();val session=r.dao.currentSession()!!
                marker.writeText(listOf(n.id,n.currentRevisionId,a.id,project.id,session.id,r.elapsed(session).toString()).joinToString("\n"))
            }
            if(phase!="prepare") {
                val ids=marker.readLines();assertEquals("Synthetic process recovery note",r.dao.revision(ids[1])!!.text);assertEquals(ids[3],r.dao.activity(ids[2])!!.projectId)
                val session=r.dao.currentSession()!!;assertEquals(ids[4],session.id);assertEquals("ACTIVE",session.state);assertTrue(r.elapsed(session)>=ids[5].toLong());assertFalse(session.recoveryRequired)
            }
        } finally { db.close();if(phase!="prepare") { context.deleteDatabase(name);marker.delete() } }
    }
}
