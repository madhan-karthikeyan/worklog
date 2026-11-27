package com.worklog.shared
actual object NativeLlama {
    init { System.loadLibrary("worklog_llama") }
    actual external fun generate(model: ByteArray, prompt: ByteArray, grammar: ByteArray): ByteArray
    actual external fun cancel()
}

private val inferenceExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "worklog-inference").apply { isDaemon = true } }
suspend fun localInference(model: String, prompt: String, grammar: String): String = kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
    inferenceExecutor.execute {
        if (!continuation.isActive) return@execute
        val running = java.util.concurrent.atomic.AtomicBoolean(true)
        val monitor = Thread {
            while (running.get()) {
                if (!continuation.isActive) runCatching { NativeLlama.cancel() }
                Thread.sleep(50)
            }
        }.apply { isDaemon = true; start() }
        try {
            val result = NativeLlama.generate(model.toByteArray(Charsets.UTF_8), prompt.toByteArray(Charsets.UTF_8), grammar.toByteArray(Charsets.UTF_8)).toString(Charsets.UTF_8)
            if (continuation.isActive) continuation.resumeWith(Result.success(result))
        } catch (e: Throwable) { if (continuation.isActive) continuation.resumeWith(Result.failure(IllegalStateException(e.message ?: "Native inference failed.", e))) }
        finally { running.set(false); monitor.join(100) }
    }
}
