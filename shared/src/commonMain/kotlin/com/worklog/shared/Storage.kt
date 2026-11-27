package com.worklog.shared

data class LocalStorageUsage(
    val attachmentBytes: Long,
    val attachmentFiles: Int,
    val modelBytes: Long,
    val recoverableBytes: Long,
    val recoverableFiles: Int,
)

data class StorageCleanup(val removedFiles: Int, val freedBytes: Long)

suspend fun Repository.storageUsage(): LocalStorageUsage? = platform.localStorageUsage(dao.attachmentList())

/** Serialize the reference check with attachment association, deletion and restore. */
suspend fun Repository.cleanStaleImports(): StorageCleanup = transaction {
    require(dao.draftList().none { it.importing }) { "Wait for file imports to finish before cleaning storage." }
    platform.cleanStaleImports(dao.attachmentList())
}
