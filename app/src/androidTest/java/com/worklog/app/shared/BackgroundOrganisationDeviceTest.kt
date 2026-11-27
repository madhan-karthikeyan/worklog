package com.worklog.app.shared

import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.worklog.app.MainActivity
import com.worklog.app.WorklogApplication
import com.worklog.shared.*
import kotlinx.coroutines.*
import org.junit.Test
import org.junit.Assert.*
import org.junit.Assume.assumeTrue

class BackgroundOrganisationDeviceTest {
    @Test fun selectedProjectPersistsWhileRealModelRunsWithAppInBackground() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<WorklogApplication>(); val r = context.sharedRepository; r.initialize()
        assumeTrue("Model is not configured", r.dao.preference("model") != null)
        assumeTrue("Leave existing user processing untouched", r.dao.runList().none { it.status in listOf("RUNNING", "QUEUED") })
        val project = ProjectRow(newId(), "Worklog verification", null, "ACTIVE", wallTime(), wallTime()); r.dao.putProject(project)
        val created = mutableListOf<String>()
        try {
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); delay(1500)
            val type = r.dao.workTypeList().first { it.name == "Learn" }
            val note = r.capture("Practised SQL joins. Could not finish the exercise because the source dataset was unavailable.", project.id, type.id); created.add(note.id)
            val run = r.enqueueExtraction(note.currentRevisionId)
            val automatic = InstrumentationRegistry.getArguments().getString("autoSaveAudit") == "true"
            if (automatic) r.preference("autoSaveRun:" + run.id, "true")
            withTimeout(15000) { while (r.dao.run(run.id)?.status != "RUNNING") delay(100) }
            val foreground = context.getSystemService(NotificationManager::class.java).activeNotifications.any { it.id == 1100 }
            assertTrue("Visible background processing notification", foreground)
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("input keyevent HOME").close(); delay(1000)
            val second = withTimeout(2500) { r.capture("Synthetic saved note while extraction is busy", project.id, type.id) }; created.add(second.id)
            assertEquals(project.id, r.dao.context(second.id)!!.projectId)
            withTimeout(155000) { while (r.dao.run(run.id)?.status in listOf("RUNNING", "QUEUED")) delay(250) }
            val finished = r.dao.run(run.id)!!
            if (automatic) {
                withTimeout(10_000) { while (r.dao.run(run.id)?.status == "READY") delay(100) }
                assertEquals(r.dao.run(run.id)?.error, "REVIEWED", r.dao.run(run.id)?.status)
            } else {
                assertEquals(finished.error, "READY", finished.status)
                assertTrue(r.dao.activityList().none { it.revisionId == note.currentRevisionId })
            }
            val candidates = decodeExtraction(finished.json!!).activities
            assertTrue(candidates.isNotEmpty()); assertTrue(candidates.all { it.projectCandidateIds.isEmpty() })
            val candidate = candidates.first()
            val a = if (automatic) r.dao.activityList().single { it.revisionId == note.currentRevisionId }
                else r.saveActivity(null, note.currentRevisionId, run.id, null, today(), candidate.toData(), "", "EXACT", type.id)
            assertEquals(project.id, a.projectId); assertEquals(type.id, r.dao.meta(a.id)!!.workTypeId)
        } finally {
            // Delete only exact synthetic fixtures; never reset or clear the user's journal.
            created.forEach { id -> r.dao.note(id)?.let { n -> r.dao.runList().filter { it.revisionId == n.currentRevisionId }.forEach { r.cancelExtraction(it.id); r.dao.deletePreference("autoSaveRun:" + it.id); r.dao.deletePreference("autoSaved:" + it.id) }; r.deleteNote(id) } }
            r.dao.deleteProject(project.id)
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
