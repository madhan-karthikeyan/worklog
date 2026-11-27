package com.worklog.shared
import java.io.File
import org.junit.Test
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import kotlinx.coroutines.runBlocking

class NativeInferenceTest {
    @Test fun realModelReturnsValidatedGroundedJson() = runBlocking {
        assumeTrue(System.getenv("WORKLOG_BENCHMARK") == "1"); val model=System.getProperty("worklog.model"); assumeTrue(File(model).exists() && File(System.getProperty("worklog.native")).exists())
        val text="Couldn't complete the dashboard because the source dataset was unavailable."
        val revision=RevisionRow("ce2858dd-66c4-4b2a-ae79-28d6d4742e68",newId(),1,text,sha256(text),wallTime())
        val start=System.nanoTime(); val output=localInference(model,organisationPrompt(revision,emptyList()),organisationGrammar(emptyList()));val elapsed=(System.nanoTime()-start)/1_000_000
        java.io.File("/tmp/worklog-synthetic-inference.json").writeText(output); val result=validateOrganisation(output,revision,emptySet()); assertEquals(revision.id,result.sourceRevisionId);assertTrue(result.activities.isNotEmpty());assertTrue(result.activities.all { it.durationMention == null && it.projectCandidateIds.isEmpty() })
        println("WORKLOG_BENCH desktop CPU Qwen2.5-1.5B Q4_K_M elapsedMs=$elapsed candidates=${result.activities.size} validated=true")
    }
    @Test fun selectedProjectNoteReturnsValidatedGroundedJson() = runBlocking {
        assumeTrue(System.getenv("WORKLOG_BENCHMARK") == "1")
        val model = System.getProperty("worklog.model"); assumeTrue(File(model).exists())
        val text = "Practised SQL joins. Could not finish the exercise because the source dataset was unavailable."
        val revision = RevisionRow("ce2858dd-66c4-4b2a-ae79-28d6d4742e68",newId(),1,text,sha256(text),wallTime())
        val prompt = "The user has already selected a project. Use project: null.\n" + organisationPrompt(revision,emptyList())
        val output = localInference(model,prompt,organisationGrammar(emptyList()))
        File("/tmp/worklog-synthetic-selected-project.json").writeText(output)
        val result = validateOrganisation(output,revision,emptySet()); assertTrue(result.activities.isNotEmpty()); assertNull(result.activities.first().nextSteps); assertTrue(result.activities.all { it.projectCandidateIds.isEmpty() && it.durationMention == null && it.outcome == null })
    }
}
