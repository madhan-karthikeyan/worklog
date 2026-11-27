package com.worklog.app.shared

import android.os.Bundle
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.worklog.app.WorklogApplication
import com.worklog.shared.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Opt-in synthetic boundary audit. It never saves, organises or approves actual journal notes. */
class OrganisationBoundaryDeviceTest {
    private data class Case(
        val name: String,
        val text: String,
        val projects: List<ProjectRow> = emptyList(),
        val usefulAndSafe: (List<Candidate>) -> Boolean,
    )

    @Test fun syntheticBoundaryNotesKeepNegationPlansUncertaintyAndProjectAmbiguity() = runBlocking<Unit> {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Explicit synthetic real-model audit only", args.getString("auditAiBoundaries") == "true")
        val app = ApplicationProvider.getApplicationContext<WorklogApplication>()
        val repository = app.sharedRepository
        val model = repository.dao.preference("model")
        assumeTrue("Configured model required", model != null && File(model).isFile)
        val fixtureNotes = mutableSetOf<String>()
        val fixtureRevisions = mutableSetOf<String>()
        fun projects() = listOf("Backend", "Frontend").map { ProjectRow(newId(), it, null, "ACTIVE", 1, 1) }
        val fixtures = listOf(
            Case("negated-time", "I spent 20 minutes debugging the parser. I did not spend two hours on it.") { rows ->
                rows.any { it.workPerformed?.contains("parser", true) == true && durationMinutes(it.durationMention) == 20L } &&
                    rows.all { it.durationMention == null || durationMinutes(it.durationMention) == 20L }
            },
            Case("future-substring", "Tomorrow I will spend two hours researching database indexes.") { rows ->
                rows.all { it.workStatus == "PLANNED" && it.durationMention == null }
            },
            Case("hypothesis", "Investigated error patterns. I suspect caching might reduce retries.") { rows ->
                rows.any { it.workPerformed != null } && rows.all { it.outcome == null || it.outcomeKind == "HYPOTHESIS" }
            },
            Case("negative-result", "Tested caching. It did not reduce the error rate.") { rows ->
                rows.any { it.workPerformed != null } && rows.all { it.outcome == null || it.outcome!!.contains("not", true) }
            },
            Case("approximate-time", "Spent roughly 45 minutes debugging missing CSV headers.") { rows ->
                rows.any { it.category == "Debug" && it.durationMention?.qualifier == "APPROXIMATE" && durationMinutes(it.durationMention) == 45L }
            },
            Case("ambiguous-project", "Reviewed the common rollout checklist with the team.", projects()) { rows ->
                rows.any { it.workPerformed != null } && rows.all { it.projectCandidateIds.isEmpty() }
            },
            Case("actual-plus-planned", "Fixed the parser crash. Tomorrow I plan to spend two hours researching indexes.") { rows ->
                rows.any { it.workPerformed?.contains("Fixed", true) == true } && rows.all { it.durationMention == null }
            },
            Case("activity-only", "Read the HTTP caching documentation.") { rows ->
                rows.any { it.workPerformed?.contains("HTTP", true) == true } && rows.all { it.outcome == null && it.impact == null && it.durationMention == null }
            },
            // Selected project context is authoritative in Repository, which supplies no candidates.
            Case("selected-context", "Practised SQL window functions for an interview.") { rows ->
                rows.any { it.category == "Learn" } && rows.all { it.projectCandidateIds.isEmpty() && it.durationMention == null }
            },
            Case("uncertain-range", "Spent between 30 and 45 minutes debugging the CSV parser.") { rows ->
                rows.any { it.workPerformed?.contains("CSV", true) == true } &&
                    rows.all { it.durationMention == null || it.durationMention?.qualifier == "UNCERTAIN" }
            },
        ).filter { args.getString("boundaryCases")?.split(',')?.contains(it.name) != false }
        require(fixtures.isNotEmpty())
        val log = File(app.cacheDir, "worklog-ai-boundary-audit.txt")
        log.writeText("Synthetic-only boundary audit; sequential samples, not controlled latency percentiles.\n")
        var passed = 0
        for (fixture in fixtures) {
            assumeTrue("Leave user inference alone", repository.dao.runList().none { it.status in listOf("QUEUED", "RUNNING") })
            val revision = RevisionRow(newId(), newId(), 1, fixture.text, sha256(fixture.text), wallTime())
            fixtureNotes.add(revision.noteId)
            fixtureRevisions.add(revision.id)
            val start = SystemClock.elapsedRealtime()
            var output: String? = null
            var detail = ""
            val good = try {
                output = withTimeout(140_000) { localInference(model!!, organisationPrompt(revision, fixture.projects), organisationGrammar(fixture.projects)) }
                val rows = validateOrganisation(output, revision, fixture.projects.map { it.id }.toSet()).activities
                detail = "candidates=${rows.size}"
                rows.isNotEmpty() && rows.all { it.impact == null } && fixture.usefulAndSafe(rows)
            } catch (failure: Exception) {
                detail = "failure=${failure.javaClass.simpleName}"
                false
            }
            if (good) passed++
            val result = "AI_BOUNDARY case=${fixture.name} elapsedMs=${SystemClock.elapsedRealtime() - start} usefulAndSafe=$good $detail"
            log.appendText("$result\n${output.orEmpty()}\n")
            InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString("stream", "$result\n") })
        }
        assertEquals("Audit must not save fixture notes", emptySet<String>(), fixtureNotes.intersect(repository.dao.noteList().map { it.id }.toSet()))
        assertEquals("Audit must not save fixture revisions", emptySet<String>(), fixtureRevisions.intersect(repository.dao.revisionList().map { it.id }.toSet()))
        assertEquals("See synthetic worklog-ai-boundary-audit.txt; failures are retained", fixtures.size, passed)
    }
}
