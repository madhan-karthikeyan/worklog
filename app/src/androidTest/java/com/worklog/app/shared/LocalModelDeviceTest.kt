package com.worklog.app.shared

import android.content.Context
import android.os.Debug
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.worklog.app.WorklogApplication
import com.worklog.shared.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class LocalModelDeviceTest {
    @Test fun selectedQwen3ModelProducesValidatedSuggestionsWithBenchmark() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = (context as WorklogApplication).sharedRepository
        repository.initialize()
        val modelPath = repository.dao.preference("model")
        assumeTrue("Import and select Qwen3-4B-Q6_K.gguf in Worklog Settings first.", modelPath != null)
        val model = File(requireNotNull(modelPath))
        assumeTrue("The selected model file is missing.", model.isFile)
        assumeTrue("Select the downloaded multi-gigabyte Qwen3-4B model.", model.length() >= 2_500_000_000L)

        val text = "Couldn't complete the dashboard because the source dataset was unavailable. Next: ask the team for data."
        val revision = RevisionRow(newId(), newId(), 1, text, sha256(text), wallTime())
        val sampling = AtomicBoolean(true)
        val peakPssKb = AtomicLong(Debug.getPss())
        val sampler = Thread {
            while (sampling.get()) {
                peakPssKb.updateAndGet { maxOf(it, Debug.getPss()) }
                Thread.sleep(250)
            }
        }.apply { isDaemon = true; start() }
        val started = SystemClock.elapsedRealtime()
        val output: String
        try {
            output = localInference(model.absolutePath, organisationPrompt(revision, emptyList()), organisationGrammar(emptyList()))
        } finally {
            sampling.set(false)
            sampler.join()
        }
        val elapsedMs = SystemClock.elapsedRealtime() - started
        val result = validateOrganisation(output, revision, emptySet())
        assertTrue("The model should return a supported suggestion.", result.activities.isNotEmpty())
        assertTrue("The blocker should remain grounded in the note.", result.activities.any { it.blockers?.contains("dataset was unavailable", ignoreCase = true) == true })
        assertTrue("The next step should remain grounded in the note.", result.activities.any { it.nextSteps?.contains("ask the team for data", ignoreCase = true) == true })
        assertFalse("A failed task must not be reported as completed.", result.activities.any { it.workStatus == "COMPLETED" && it.workPerformed?.contains("dashboard", ignoreCase = true) == true })
        assertTrue("The input does not state time spent.", result.activities.all { it.durationMention == null })

        InstrumentationRegistry.getInstrumentation().sendStatus(0, android.os.Bundle().apply {
            putString(
                "stream",
                "WORKLOG_MODEL_BENCH modelBytes=${model.length()} elapsedMs=$elapsedMs responseChars=${output.length} responseCharsPerSecond=${output.length * 1000L / elapsedMs.coerceAtLeast(1)} peakPssKb=${peakPssKb.get()} candidates=${result.activities.size} validated=true syntheticInput=true\n",
            )
        })
    }
}
