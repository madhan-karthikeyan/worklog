package com.worklog.shared

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable private data class BackupManifest(val format: String = "Worklog backup", val version: Int = 1, val databaseSha256: String, val createdAt: Long)

/** All archive paths are allowlisted, sizes bounded, and restore files checked before DB replacement. */
class JournalFileStore(private val root: File, private val openSnapshot: (String) -> WorklogDatabase) {
    private val scratch get() = File(root, "backup-staging").apply { mkdirs() }
    private val fileLimit = 50L * 1024 * 1024
    private val packageLimit = 1024L * 1024 * 1024
    fun resolve(storageName: String): File {
        val parent = File(root, "attachments").canonicalFile
        val file = File(root, storageName).canonicalFile
        require(file.path.startsWith(parent.path + File.separator) && file.isFile) { "Attachment is missing or outside Worklog storage." }
        return file
    }
    suspend fun importAttachment(input: InputStream, name: String, mime: String, activityId: String?, projectId: String?): AttachmentRow {
        var inputStarted = false
        var promoted: File? = null
        try {
            return withContext(Dispatchers.IO) {
                inputStarted = true
                input.use { source ->
                    val id = newId()
                    val directory = File(root, "attachments").apply { mkdirs() }
                    val temporary = File.createTempFile("import-", ".part", directory)
                    val target = File(directory, id)
                    try {
                        temporary.outputStream().use { output -> copyBounded(source, output, fileLimit) }
                        val hash = fileHash(temporary)
                        currentCoroutineContext().ensureActive()
                        check(temporary.renameTo(target)) { "Could not save this attachment." }
                        promoted = target
                        AttachmentRow(id, activityId, projectId, name.substringAfterLast('/').substringAfterLast('\\').take(180).ifBlank { "Attachment" }, mime.take(120), "attachments/$id", hash, target.length(), wallTime())
                    } finally { temporary.delete() }
                }
            }
        } catch (failure: Throwable) {
            // A cancelled dispatcher handoff can discard a completed result before its caller can
            // associate or clean it. This import owns only its new file, never existing evidence.
            withContext(NonCancellable + Dispatchers.IO) {
                try {
                    if (!inputStarted) input.close()
                    promoted?.let { file -> check(!file.exists() || file.delete()) { "Could not clean up an interrupted import." } }
                } catch (cleanup: Throwable) { failure.addSuppressed(cleanup) }
            }
            throw failure
        }
    }
    suspend fun createBackup(database: File): File = withContext(Dispatchers.IO) {
        val dir = File(scratch, newId()).apply { mkdirs() }; val snapshotFile = File(dir, "journal.sqlite"); val archive = File(scratch, "${newId()}.worklog")
        try {
            BundledSQLiteDriver().open(database.absolutePath).use { connection ->
                connection.execSQL("PRAGMA busy_timeout=5000")
                connection.prepare("VACUUM INTO ?").use { statement -> statement.bindText(1, snapshotFile.absolutePath); statement.step() }
            }
            val db = openSnapshot(snapshotFile.absolutePath)
            val snapshot = try { snapshotDatabase(db) } finally { db.close() }
            validateSnapshot(snapshot)
            require(snapshot.attachments.size <= 2000) { "This backup exceeds the current 2,000-attachment package limit." }
            var size = snapshotFile.length()
            snapshot.attachments.forEach { item -> val file = resolve(item.storageName); require(file.length() == item.size && fileHash(file) == item.hash) { "An attachment failed integrity checks. Original records were not changed." }; size += file.length() }
            require(size <= packageLimit) { "This journal exceeds the current 1 GiB backup limit." }
            ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json")); zip.write(worklogJson.encodeToString(BackupManifest(databaseSha256 = fileHash(snapshotFile), createdAt = wallTime())).toByteArray()); zip.closeEntry()
                zip.putNextEntry(ZipEntry("journal.sqlite")); snapshotFile.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                snapshot.attachments.forEach { item -> require(item.id.matches(Regex("[A-Za-z0-9_-]{1,80}"))); zip.putNextEntry(ZipEntry("attachments/${item.id}")); resolve(item.storageName).inputStream().use { it.copyTo(zip) }; zip.closeEntry() }
            }
            archive
        } catch (e: Exception) { archive.delete(); throw e }
        finally { dir.deleteRecursively() }
    }
    suspend fun prepareRestore(input: InputStream): BackupSnapshot = withContext(Dispatchers.IO) {
        val dir = File(scratch, newId()).apply { mkdirs() }; var destination: File? = null
        try {
            val seen = mutableSetOf<String>(); var total = 0L
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break; val name = entry.name
                    require(!entry.isDirectory && seen.add(name) && seen.size <= 2002) { "Invalid or duplicate backup entry." }
                    require(name in setOf("manifest.json", "journal.sqlite") || name.matches(Regex("attachments/[A-Za-z0-9_-]{1,80}"))) { "This file is not a supported Worklog backup." }
                    val file = File(dir, name); file.parentFile.mkdirs()
                    val limit = if (name == "manifest.json") 16_384L else if (name == "journal.sqlite") 256L*1024*1024 else fileLimit
                    file.outputStream().use { output -> total += copyBounded(zip, output, minOf(limit, packageLimit - total)) }
                    require(total <= packageLimit) { "Backup is too large." }; zip.closeEntry()
                }
            }
            val manifest = worklogJson.decodeFromString<BackupManifest>(File(dir, "manifest.json").readText())
            require(manifest.format == "Worklog backup" && manifest.version == 1) { "Unsupported backup version." }
            val database = File(dir, "journal.sqlite"); require(fileHash(database) == manifest.databaseSha256) { "Backup database checksum failed." }
            BundledSQLiteDriver().open(database.absolutePath).use { connection ->
                connection.prepare("PRAGMA quick_check").use { statement -> require(statement.step() && statement.getText(0) == "ok") { "Backup database is damaged." } }
                connection.prepare("PRAGMA foreign_key_check").use { statement -> require(!statement.step()) { "Backup relationships are damaged." } }
                connection.prepare("PRAGMA user_version").use { statement -> require(statement.step() && statement.getLong(0) in 3L..8L) { "Unsupported database version." } }
            }
            val db = openSnapshot(database.absolutePath); val snapshot = try { snapshotDatabase(db) } finally { db.close() }; validateSnapshot(snapshot)
            require(seen == setOf("manifest.json", "journal.sqlite") + snapshot.attachments.map { "attachments/${it.id}" }) { "Backup attachment list does not match its database." }
            snapshot.attachments.forEach { a -> val file = File(dir, "attachments/${a.id}"); require(file.isFile && file.length() == a.size && fileHash(file) == a.hash) { "A backup attachment is missing or damaged." } }
            if (snapshot.attachments.isEmpty()) return@withContext snapshot
            val token = "restore-${newId()}"; val files = File(root, "attachments/$token").apply { mkdirs() }; destination = files
            snapshot.attachments.forEach { a -> File(dir, "attachments/${a.id}").copyTo(File(files, a.id)) }
            snapshot.copy(attachments = snapshot.attachments.map { it.copy(storageName = "attachments/$token/${it.id}") })
        } catch (e: Exception) { destination?.deleteRecursively(); throw e }
        finally { dir.deleteRecursively() }
    }
    suspend fun discardUnusedRestore(snapshot: BackupSnapshot, current: List<AttachmentRow>) = withContext(Dispatchers.IO) {
        val used = current.map { it.storageName }.toSet()
        snapshot.attachments.filter { it.storageName !in used && it.storageName.matches(Regex("attachments/restore-[A-Za-z0-9-]+/[A-Za-z0-9_-]{1,80}")) }.forEach { a ->
            val file = File(root, a.storageName); file.delete(); file.parentFile.takeIf { it.listFiles()?.isEmpty() == true }?.delete()
        }
    }
    suspend fun removeUnusedAttachments(candidates: List<AttachmentRow>, current: List<AttachmentRow>) = withContext(Dispatchers.IO) {
        val used = current.map { it.storageName }.toSet()
        val directory = File(root, "attachments").canonicalFile
        candidates.distinctBy { it.storageName }.filter { it.storageName !in used }.forEach { item ->
            require(item.storageName.matches(Regex("attachments/(restore-[A-Za-z0-9-]+/)?[A-Za-z0-9_-]{1,80}"))) { "Unsupported attachment storage path." }
            val file = File(root, item.storageName).canonicalFile
            require(file.path.startsWith(directory.path + File.separator)) { "Attachment is outside Worklog storage." }
            if (file.exists()) check(file.isFile && file.delete()) { "Could not remove a local attachment file." }
            if (file.parentFile != directory && file.parentFile.listFiles()?.isEmpty() == true) file.parentFile.delete()
        }
    }
    suspend fun localStorageUsage(current: List<AttachmentRow>): LocalStorageUsage = withContext(Dispatchers.IO) {
        val attachments = storageFiles("attachments")
        val models = storageFiles("models")
        val stale = staleImports(current, wallTime())
        LocalStorageUsage(attachments.sumOf { it.length() }, attachments.size, models.sumOf { it.length() }, stale.sumOf { it.length() }, stale.size)
    }
    suspend fun cleanStaleImports(current: List<AttachmentRow>): StorageCleanup = withContext(Dispatchers.IO) {
        var removed = 0; var freed = 0L
        // Only top-level imports are eligible. Restore staging, backups and complete model weights
        // have different lifecycles and must never be mistaken for abandoned attachment imports.
        for (file in staleImports(current, wallTime())) {
            val size = file.length()
            check(file.delete()) { "Could not remove an abandoned import. Try again after other file operations finish." }
            removed++; freed += size
        }
        StorageCleanup(removed, freed)
    }
    private fun storageFiles(folder: String): List<File> {
        val directory = File(root, folder).toPath()
        if (!Files.isDirectory(directory, NOFOLLOW_LINKS)) return emptyList()
        return Files.walk(directory, 8).use { paths -> paths.iterator().asSequence().filter { Files.isRegularFile(it, NOFOLLOW_LINKS) }.map { it.toFile() }.toList() }
    }
    private fun staleImports(current: List<AttachmentRow>, now: Long): List<File> {
        val used = current.map { File(root, it.storageName).absoluteFile.normalize().path }.toSet()
        val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        val partial = Regex("import-[A-Za-z0-9_-]+\\.part")
        return listOf("attachments", "models").flatMap { folder ->
            val directory = File(root, folder)
            if (!Files.isDirectory(directory.toPath(), NOFOLLOW_LINKS)) emptyList() else {
                val entries = checkNotNull(directory.listFiles()) { "Could not read local storage." }
                entries.filter { file ->
                    Files.isRegularFile(file.toPath(), NOFOLLOW_LINKS) &&
                        (partial.matches(file.name) || folder == "attachments" && uuid.matches(file.name)) &&
                        file.absoluteFile.normalize().path !in used && file.lastModified() > 0 &&
                        file.lastModified() <= now - 24L * 60 * 60 * 1000
                }
            }
        }
    }
    private suspend fun copyBounded(input: InputStream, output: java.io.OutputStream, limit: Long): Long {
        val buffer = ByteArray(64*1024); var total = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val count = input.read(buffer)
            currentCoroutineContext().ensureActive()
            if (count < 0) break
            total += count
            require(total <= limit) { "File exceeds the supported size limit." }
            output.write(buffer, 0, count)
        }
        return total
    }
    private suspend fun fileHash(file: File): String {
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64*1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buffer)
                if (n < 0) break
                hash.update(buffer, 0, n)
            }
        }
        return hash.digest().joinToString("") { "%02x".format(it) }
    }
}
