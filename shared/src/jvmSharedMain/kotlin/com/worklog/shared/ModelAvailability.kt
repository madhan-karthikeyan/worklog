package com.worklog.shared

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Header check only; never loads model weights just to display Settings. */
suspend fun checkLocalModelFile(path: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val file = File(path)
        file.isFile && file.canRead() && file.length() >= 4 && file.inputStream().use {
            val magic = ByteArray(4)
            it.read(magic) == 4 && magic.contentEquals(byteArrayOf(71, 71, 85, 70))
        }
    }.getOrDefault(false)
}
