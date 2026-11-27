package com.worklog.shared

import kotlinx.coroutines.*
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import org.junit.Test
import org.junit.Assert.*
import java.nio.file.Files

class OrganisationFailureTest {
    private fun services(result: suspend (String) -> String) = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = result(prompt)
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }
    @Test fun invalidAndEmptyModelResponsesNeverBecomeReadySuggestions() = runBlocking {
        val file = Files.createTempDirectory("worklog-ai-failure").resolve("journal.db").toString()
        var response: String? = null
        val db = openDatabase(file)
        val r = Repository(db, services { response ?: "invalid private generated content" })
        try {
            r.initialize(); r.preference("model", "fixture.gguf")
            val n = r.capture("Practised SQL joins")
            val failed = r.extract(n.currentRevisionId)
            assertEquals("FAILED", failed.status)
            assertTrue(failed.error!!.contains("incomplete or invalid data"))
            assertFalse(failed.error!!.contains("private generated content"))
            response = """{"title":null,"type":null,"tags":[],"project":null,"facts":[]}"""
            val empty = r.extract(n.currentRevisionId)
            assertEquals("NO_SUGGESTIONS", empty.status)
            assertTrue(empty.error!!.contains("no source-supported"))
            assertTrue(r.dao.activityList().isEmpty())
            assertEquals("Practised SQL joins", r.dao.revision(n.currentRevisionId)!!.text)
        } finally { db.close() }
    }
    @Test fun diagnosticsDistinguishCausesWithoutExposingExceptionText() = runBlocking {
        val secret = "private work note"
        assertTrue(organisationFailure(SerializationException(secret)).contains("incomplete or invalid data"))
        assertTrue(organisationFailure(IllegalArgumentException(secret)).contains("accuracy checks"))
        assertTrue(organisationFailure(IllegalStateException("Could not load this GGUF model.")).contains("could not be loaded"))
        val timeout = try { withTimeout(1) { delay(1000) }; error("Expected timeout") } catch (e: TimeoutCancellationException) { e }
        assertTrue(organisationFailure(timeout).contains("took too long"))
        assertFalse(organisationFailure(IllegalStateException(secret)).contains(secret))
    }
}
