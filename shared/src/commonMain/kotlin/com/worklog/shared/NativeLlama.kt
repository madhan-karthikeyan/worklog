package com.worklog.shared
expect object NativeLlama {
    fun generate(model: ByteArray, prompt: ByteArray, grammar: ByteArray): ByteArray
    fun cancel()
}
