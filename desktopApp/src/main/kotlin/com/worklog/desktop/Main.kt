package com.worklog.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.worklog.shared.*
import kotlinx.coroutines.swing.Swing
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.swing.JFileChooser
import java.security.MessageDigest
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.flow.MutableSharedFlow

class DesktopServices(private val dataDir: File) : PlatformServices {
    override suspend fun modelAvailable(path: String): Boolean = checkLocalModelFile(path)
    lateinit var repository: Repository
    private val imports = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    private val importMessages = MutableSharedFlow<String>(extraBufferCapacity = 10)
    override val fileImportMessages get() = importMessages
    override fun chooseCaptureFiles(draftId: String, kind: String) { captureFiles(draftId, false) }
    override fun chooseNoteFiles(noteId: String, kind: String) { captureFiles(noteId, true) }
    private fun captureFiles(id: String, note: Boolean) { imports.launch {
        val errors = mutableListOf<String>()
        try {
            if (!note) repository.draftImportState(id, true)
            val files = withContext(Dispatchers.Swing) {
                val chooser = JFileChooser().apply { dialogTitle = "Attach files (up to 10, 50 MB each)"; isMultiSelectionEnabled = true }
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFiles.toList() else emptyList()
            }
            require(files.size <= 10) { "Select up to 10 files at a time." }
            files.forEach { file -> try {
                val row = store.importAttachment(file.inputStream(), file.name, java.nio.file.Files.probeContentType(file.toPath()) ?: "application/octet-stream", null, null)
                if (note) repository.attachNoteFile(id, row) else repository.attachDraftFile(id, row)
            } catch (e: Exception) { errors += "Could not import ${file.name}: ${e.message.orEmpty()}" } }
        } catch (e: Exception) { errors += e.message ?: "Could not import selected files." }
        finally { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
            val error = errors.distinct().joinToString("\n").takeIf { it.isNotEmpty() }
            if (!note && repository.dao.draft(id)?.closed == false) repository.draftImportState(id, false, error)
            if (note) importMessages.emit(error ?: "Selected files saved locally.")
        } }
    } }
    override suspend fun attachmentPreview(file: AttachmentRow, maxSize: Int): androidx.compose.ui.graphics.ImageBitmap? = withContext(Dispatchers.IO) {
        if (!file.mime.startsWith("image/")) return@withContext null
        javax.imageio.ImageIO.createImageInputStream(store.resolve(file.storageName)).use { input ->
            val readers = javax.imageio.ImageIO.getImageReaders(input); if (!readers.hasNext()) return@withContext null
            val reader = readers.next()
            try { reader.input = input; val max = maxOf(reader.getWidth(0), reader.getHeight(0)); var sample = 1; while (max / sample > maxSize.coerceIn(128, 2048)) sample *= 2
                val parameters = reader.defaultReadParam.apply { setSourceSubsampling(sample, sample, 0, 0) }; reader.read(0, parameters).toComposeImageBitmap()
            } finally { reader.dispose() }
        }
    }
    override val platformName = "Linux desktop"
    override val localFilesAvailable = true
    private val store by lazy { JournalFileStore(dataDir, ::openDatabase) }
    private suspend fun choose(title: String, saveName: String? = null): File? = withContext(Dispatchers.Swing) {
        val chooser = JFileChooser().apply { dialogTitle = title; if (saveName != null) selectedFile = File(saveName) }
        if ((if (saveName == null) chooser.showOpenDialog(null) else chooser.showSaveDialog(null)) != JFileChooser.APPROVE_OPTION) null
        else if (saveName != null && chooser.selectedFile.exists() && javax.swing.JOptionPane.showConfirmDialog(null, "Replace ${chooser.selectedFile.name}?", "Replace file", javax.swing.JOptionPane.YES_NO_OPTION) != javax.swing.JOptionPane.YES_OPTION) null
        else chooser.selectedFile
    }
    override suspend fun importAttachment(activityId: String?, projectId: String?): AttachmentRow? {
        val file = choose("Attach a local file") ?: return null
        return store.importAttachment(file.inputStream(), file.name, java.nio.file.Files.probeContentType(file.toPath()) ?: "application/octet-stream", activityId, projectId)
    }
    override fun openAttachment(file: AttachmentRow) { java.awt.Desktop.getDesktop().open(store.resolve(file.storageName)) }
    override fun openLink(url: String) { val uri = java.net.URI(url); require(uri.scheme in listOf("https", "http")); java.awt.Desktop.getDesktop().browse(uri) }
    var checkpoint: (suspend () -> Unit)? = null
    var currentAttachments: (suspend () -> List<AttachmentRow>)? = null
    override suspend fun createBackup(): String? {
        checkpoint?.invoke(); val backup = store.createBackup(File(dataDir, "worklog.db"))
        try { val target = choose("Save local Worklog backup", "Worklog-${today()}.worklog") ?: return null; withContext(Dispatchers.IO) { backup.copyTo(target, overwrite = true) }; return target.absolutePath } finally { backup.delete() }
    }
    override suspend fun prepareRestore(): BackupSnapshot? { val file = choose("Restore a Worklog backup") ?: return null; return store.prepareRestore(file.inputStream()) }
    override suspend fun discardRestore(snapshot: BackupSnapshot) { store.discardUnusedRestore(snapshot, currentAttachments?.invoke().orEmpty()) }
    override suspend fun removeUnusedAttachments(candidates: List<AttachmentRow>, current: List<AttachmentRow>) { store.removeUnusedAttachments(candidates, current) }
    override suspend fun localStorageUsage(current: List<AttachmentRow>) = store.localStorageUsage(current)
    override suspend fun cleanStaleImports(current: List<AttachmentRow>) = store.cleanStaleImports(current)
    var process: (() -> Unit)? = null
    override fun processingRequested() { process?.invoke() }
    override suspend fun importModel(): String? = withContext(Dispatchers.IO) {
        val chooser = JFileChooser().apply { dialogTitle = "Import a GGUF model" }
        val accepted = withContext(Dispatchers.Swing) { chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION }
        if (!accepted) return@withContext null
        val selected = chooser.selectedFile
        require(selected.length() <= 4L * 1024 * 1024 * 1024 && selected.inputStream().use { input -> ByteArray(4).also { input.read(it) }.toString(Charsets.US_ASCII) } == "GGUF") { "Choose a valid GGUF model of at most 4 GB." }
        val hash = MessageDigest.getInstance("SHA-256"); selected.inputStream().use { input -> val buffer = ByteArray(1024 * 1024); while (true) { val n = input.read(buffer); if (n < 0) break; hash.update(buffer, 0, n) } }
        val digest = hash.digest().joinToString("") { "%02x".format(it) }
        val directory = File(dataDir, "models").apply { mkdirs() }; val target = File(directory, "$digest.gguf")
        if (!target.exists()) { val temp = File.createTempFile("import-", ".part", directory); try { selected.copyTo(temp, overwrite = true); check(temp.renameTo(target)) { "Could not finish importing the model." } } finally { temp.delete() } }
        target.absolutePath
    }
    override suspend fun export(name: String, content: String, mime: String): String? = withContext(Dispatchers.IO) {
        val chooser = JFileChooser().apply { dialogTitle = "Export Worklog report"; selectedFile = File(name) }
        val accepted = withContext(Dispatchers.Swing) { chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION }
        if (!accepted) return@withContext null
        val target = chooser.selectedFile
        if (target.exists()) {
            val replace = withContext(Dispatchers.Swing) { javax.swing.JOptionPane.showConfirmDialog(null, "Replace ${target.name}?", "Replace file", javax.swing.JOptionPane.YES_NO_OPTION) == javax.swing.JOptionPane.YES_OPTION }
            if (!replace) return@withContext null
        }
        target.writeText(content, Charsets.UTF_8); target.absolutePath
    }
    override suspend fun infer(model: String, prompt: String, grammar: String): String = localInference(model, prompt, grammar)
    override fun sessionChanged() = Unit
    override fun requestNotifications() = Unit
}
fun main() {
    val dataDir = File(System.getenv("WORKLOG_DATA_DIR") ?: "${System.getenv("XDG_DATA_HOME") ?: "${System.getProperty("user.home")}/.local/share"}/worklog").apply { mkdirs() }
    if (java.nio.file.FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) java.nio.file.Files.setPosixFilePermissions(dataDir.toPath(), java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"))
    val db = openDatabase(File(dataDir, "worklog.db").absolutePath)
    val services = DesktopServices(dataDir)
    val repository = Repository(db, services)
    services.repository = repository
    services.checkpoint = { repository.checkpointSession() }
    services.currentAttachments = { repository.dao.attachmentList() }
    val processingScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    var processingJob: kotlinx.coroutines.Job? = null
    services.process = { if (processingJob?.isActive != true) processingJob = processingScope.launch { repository.processPending() } }
    application { Window(onCloseRequest = { processingJob?.cancel(); db.close(); exitApplication() }, title = "Worklog") { WorklogUi(repository) } }
}
