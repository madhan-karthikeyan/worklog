package com.worklog.shared

import java.nio.file.Files
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ModelAvailabilityTest {
    @Test fun settingsChecksHeaderWithoutLoadingWeightsAndHandlesMissingFiles() = runBlocking {
        val root = Files.createTempDirectory("worklog-model-status").toFile()
        try {
            val good = File(root, "model.gguf").apply { writeBytes(byteArrayOf(71, 71, 85, 70, 1)) }
            val bad = File(root, "bad.gguf").apply { writeText("invalid") }
            assertTrue(checkLocalModelFile(good.path)); assertFalse(checkLocalModelFile(bad.path))
            assertFalse(checkLocalModelFile(File(root, "missing").path)); assertFalse(checkLocalModelFile(root.path))
            assertEquals(5, good.length())
        } finally { root.deleteRecursively() }
    }
}
