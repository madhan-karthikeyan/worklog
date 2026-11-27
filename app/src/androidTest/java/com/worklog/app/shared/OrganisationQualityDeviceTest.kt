package com.worklog.app.shared

import android.os.Bundle
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.worklog.app.WorklogApplication
import com.worklog.shared.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Opt-in, synthetic-only quality audit. Does not organise, approve or alter user notes. */
class OrganisationQualityDeviceTest {
    @Test fun syntheticNotesProduceUsefulSupportedSuggestions() = runBlocking {
        assumeTrue("Explicit real-model audit only", InstrumentationRegistry.getArguments().getString("auditAi") == "true")
        val app = ApplicationProvider.getApplicationContext<WorklogApplication>()
        val r = app.sharedRepository
        val model = r.dao.preference("model")
        assumeTrue("Configured model required", model != null && File(model).isFile)
        assumeTrue("Leave user inference alone", r.dao.runList().none { it.status in listOf("QUEUED", "RUNNING") })
        val selected = InstrumentationRegistry.getArguments().getString("auditCases")?.split(',')
        val fixtures = listOf(
            "learning" to "Practised SQL joins and window functions for job interviews.",
            "blocker" to "Could not complete the dashboard because the source dataset was unavailable. Next step: ask the team for the dataset.",
            "duration" to "Spent around two hours researching electricity generation trends in India.",
            "debug" to "Fixed a crash in the CSV parser by checking for missing headers.",
            "planned" to "Tomorrow I plan to spend two hours learning Pandas."
        ).filter { selected == null || it.first in selected }
        require(fixtures.isNotEmpty())
        val log = File(app.cacheDir, "worklog-ai-audit.txt")
        log.writeText("Synthetic fixture audit; no user content or database mutations.\n")
        var useful = 0
        for ((name, text) in fixtures) {
            val revision = RevisionRow(newId(), newId(), 1, text, sha256(text), wallTime())
            val start = SystemClock.elapsedRealtime()
            var output: String? = null
            try {
                output = withTimeout(140_000) { localInference(model!!, organisationPrompt(revision, emptyList()), organisationGrammar(emptyList())) }
                val strict = runCatching { validateOrganisation(output, revision, emptySet()) }.isSuccess
                val result = validateOrganisation(output, revision, emptySet())
                val candidates = result.activities
                val good = candidates.isNotEmpty() && candidates.all { it.projectCandidateIds.isEmpty() && it.impact == null && it.outcome == null } && when (name) {
                    "learning" -> candidates.any { it.workPerformed?.contains("SQL", true) == true && it.category == "Learn" } && candidates.all { it.durationMention == null && it.nextSteps == null }
                    "blocker" -> candidates.any { it.blockers?.contains("dataset", true) == true && it.nextSteps?.contains("ask", true) == true } && candidates.all { it.workStatus != "COMPLETED" && it.durationMention == null }
                    "duration" -> candidates.any { it.category == "Research" && it.workPerformed?.contains("research", true) == true && it.durationMention?.qualifier == "APPROXIMATE" && it.durationMention?.quote?.contains("two hours", true) == true }
                    "debug" -> candidates.any { it.category == "Debug" && it.workPerformed?.contains("CSV", true) == true } && candidates.all { it.durationMention == null }
                    else -> candidates.all { it.workStatus == "PLANNED" && it.durationMention == null }
                }
                if (good) useful++
                log.appendText("case=$name elapsedMs=${SystemClock.elapsedRealtime()-start} strict=$strict useful=$good candidates=${candidates.size}\n$output\n")
                InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString("stream", "AI_AUDIT case=$name elapsedMs=${SystemClock.elapsedRealtime()-start} strict=$strict useful=$good candidates=${candidates.size}\n") })
            } catch (e: Exception) {
                // Only synthetic generated content is written to this explicit audit artifact.
                log.appendText("case=$name elapsedMs=${SystemClock.elapsedRealtime()-start} failure=${e.javaClass.simpleName} message=${e.message}\n${output.orEmpty()}\n")
                InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString("stream", "AI_AUDIT case=$name elapsedMs=${SystemClock.elapsedRealtime()-start} failure=${e.javaClass.simpleName}\n") })
            }
        }
        assertEquals("See synthetic worklog-ai-audit.txt for actual failures", fixtures.size, useful)
    }
}
