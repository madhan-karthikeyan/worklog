package com.worklog.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.worklog.app.platform.parseSharedCapture
import com.worklog.shared.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

class ShareCaptureViewModel(private val app: WorklogApplication, private val incoming: Intent, val draftId: String, private val source: String?) : ViewModel() {
    val state = MutableStateFlow<String?>(null)
    init { viewModelScope.launch {
        try {
            val r = app.sharedRepository; r.initialize()
            // Existing draft means a process was recreated; preserve imported content rather than duplicate it.
            if (r.dao.draft(draftId) == null) {
                val input = parseSharedCapture(incoming, source)
                r.dao.putDraft(CaptureDraftRow(draftId, input.text, sourceTitle = input.title, sourceUrl = input.url, sourceApp = input.sourceApp, updatedAt = wallTime(), importing = true))
                app.services.captureFiles.importNow("draft/$draftId", input.files)
            }
            state.value = "READY"
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { state.value = e.message ?: "Could not receive this content. Share it again from the source app." }
    } }
}
class ShareCaptureActivity : ComponentActivity() {
    private lateinit var draftId: String
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        draftId = savedInstanceState?.getString("draft") ?: newId()
        val app = application as WorklogApplication
        val source = callingPackage ?: referrer?.takeIf { it.scheme == "android-app" }?.host
        val factory = object : ViewModelProvider.Factory { override fun <T : ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST") return ShareCaptureViewModel(app, intent, draftId, source) as T
        } }
        val model = ViewModelProvider(this, factory)[ShareCaptureViewModel::class.java]
        setContent {
            val state by model.state.collectAsState()
            LaunchedEffect(state) { if (state == "READY") { startActivity(Intent(this@ShareCaptureActivity, MainActivity::class.java).setAction("com.worklog.OPEN_DRAFT").putExtra("draftId", draftId).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)); finish() } }
            MaterialTheme(colorScheme = darkColorScheme()) { Surface(Modifier.fillMaxSize()) { Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Share to Worklog", style = MaterialTheme.typography.titleLarge)
                if (state == null) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Saving a local draft and importing selected files…"); Text("Up to 10 files, 50 MB each. Original files stay unchanged.") }
                else if (state != "READY") { Text(state.orEmpty()); Button(onClick = { startActivity(Intent(this@ShareCaptureActivity, MainActivity::class.java)); finish() }) { Text("Open Worklog") } }
            } } }
        }
    }
    override fun onSaveInstanceState(outState: Bundle) { outState.putString("draft", draftId); super.onSaveInstanceState(outState) }
}
