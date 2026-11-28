package com.worklog.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.worklog.shared.WorklogUi
import kotlin.coroutines.resume
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import androidx.lifecycle.lifecycleScope
import com.worklog.app.platform.EntryActions
import com.worklog.shared.QUICK_DRAFT
import com.worklog.shared.ensureDraft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var sessionOpenRequest by androidx.compose.runtime.mutableIntStateOf(0)
    private var pendingEntryAction: String? = null
    private var captureRequest by androidx.compose.runtime.mutableIntStateOf(0)
    private var incomingDraft by androidx.compose.runtime.mutableStateOf<String?>(null)
    private var pendingCaptureTarget: String? = null
    private var cameraPath: String? = null
    private val photos = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { finishCaptureFiles(it) }
    private val documents = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { finishCaptureFiles(it) }
    private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = cameraPath?.let(::File); cameraPath = null
        val uris = if (ok && file != null) listOf(FileProvider.getUriForFile(this, packageName + ".files", file)) else emptyList()
        finishCaptureFiles(uris, file)
    }
    private fun finishCaptureFiles(uris: List<Uri>, temporary: File? = null) {
        val target = pendingCaptureTarget; pendingCaptureTarget = null
        if (target != null) services.captureFiles.importSelected(target, uris, temporary) else temporary?.delete()
    }
    private val launchCapture: (String, String) -> Unit = { target, kind ->
        check(pendingCaptureTarget == null) { "Finish the current file selection first." }; pendingCaptureTarget = target
        try { when (kind) {
            "PHOTO" -> photos.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            "CAMERA" -> {
                val directory = File(cacheDir, "capture").apply { mkdirs() }; val file = File.createTempFile("photo-", ".jpg", directory); cameraPath = file.path
                camera.launch(FileProvider.getUriForFile(this, packageName + ".files", file))
            }
            else -> documents.launch(arrayOf("*/*"))
        } } catch (e: Exception) { cameraPath?.let { File(it).delete() }; cameraPath = null; pendingCaptureTarget = null; throw e }
    }
    private val services get() = (application as WorklogApplication).services
    private val documentPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> services.pendingDocument?.resume(uri); services.pendingDocument = null }
    private val modelPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> services.pendingModel?.resume(uri); services.pendingModel = null }
    private val exportPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri -> services.pendingExport?.resume(uri); services.pendingExport = null }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { services.sessionChanged() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); enableEdgeToEdge()
        // Keep the floating dock's surrounding system inset transparent in three-button mode too.
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        captureRequest = savedInstanceState?.getInt("captureRequestCounter", 0) ?: 0
        sessionOpenRequest = savedInstanceState?.getInt("sessionOpenRequestCounter", 0) ?: 0
        pendingCaptureTarget = savedInstanceState?.getString("fileTarget"); cameraPath = savedInstanceState?.getString("cameraPath"); incomingDraft = savedInstanceState?.getString("incomingDraft")
        pendingEntryAction = savedInstanceState?.getString("pendingEntryAction")
        services.capturePicker = launchCapture
        services.documentPicker = { documentPicker.launch(it) }
        services.modelPicker = { modelPicker.launch(arrayOf("*/*")) }
        services.exportPicker = { exportPicker.launch(it) }
        services.permissionRequest = { if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        val repository = (application as WorklogApplication).sharedRepository
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (services.backAction?.invoke() == true) return
                isEnabled = false; onBackPressedDispatcher.onBackPressed(); isEnabled = true
            }
        })
        services.sessionChanged()
        if (savedInstanceState == null) handleEntryIntent(intent)
        else pendingEntryAction?.let(::handleEntryAction)
        setContent { WorklogUi(repository, captureRequest, incomingDraft, sessionOpenRequest = sessionOpenRequest, profileChanged = { recreate() }) }
    }
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent); setIntent(intent); handleEntryIntent(intent)
    }
    private fun handleEntryIntent(intent: android.content.Intent) {
        when (val action = intent.action) {
            EntryActions.CAPTURE -> captureRequest++
            "com.worklog.OPEN_DRAFT" -> incomingDraft = intent.getStringExtra("draftId")
            EntryActions.START_OR_RESUME_TIMER, EntryActions.OPEN_ACTIVE_SESSION, EntryActions.ATTACH -> handleEntryAction(action)
        }
    }
    private fun handleEntryAction(action: String) {
        pendingEntryAction = action
        lifecycleScope.launch {
            try {
                val repository = (application as WorklogApplication).sharedRepository
                if (action == EntryActions.ATTACH) {
                    if (pendingCaptureTarget != null) {
                        android.widget.Toast.makeText(this@MainActivity, R.string.entry_picker_busy, android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        repository.initialize()
                        repository.ensureDraft(QUICK_DRAFT)
                        incomingDraft = QUICK_DRAFT; captureRequest++
                        services.chooseCaptureFiles(QUICK_DRAFT, "DOCUMENT")
                    }
                } else {
                    EntryActions.timer(repository, action == EntryActions.START_OR_RESUME_TIMER)
                    sessionOpenRequest++
                }
                if (pendingEntryAction == action) pendingEntryAction = null
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (pendingEntryAction == action) pendingEntryAction = null
                android.widget.Toast.makeText(this@MainActivity, R.string.entry_failed, android.widget.Toast.LENGTH_LONG).show()
                if (action != EntryActions.ATTACH) sessionOpenRequest++
            }
        }
    }
    override fun onResume() { super.onResume(); services.sessionChanged() }
    override fun onSaveInstanceState(outState: Bundle) { outState.putInt("captureRequestCounter", captureRequest); outState.putInt("sessionOpenRequestCounter", sessionOpenRequest); pendingEntryAction?.let { outState.putString("pendingEntryAction", it) }; pendingCaptureTarget?.let { outState.putString("fileTarget", it) }; cameraPath?.let { outState.putString("cameraPath", it) }; incomingDraft?.let { outState.putString("incomingDraft", it) }; super.onSaveInstanceState(outState) }
    override fun onDestroy() { if (services.capturePicker === launchCapture) services.capturePicker = null; services.documentPicker = null; services.modelPicker = null; services.exportPicker = null; services.permissionRequest = null; super.onDestroy() }
}
