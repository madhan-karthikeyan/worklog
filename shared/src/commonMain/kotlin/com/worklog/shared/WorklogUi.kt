package com.worklog.shared

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString

@Composable fun WorklogUi(repository: Repository, quickCaptureRequest: Int = 0, incomingDraftId: String? = null, sessionOpenRequest: Int = 0, profileChanged: () -> Unit = {}) {
    var ready by remember(repository) { mutableStateOf(false) }; var error by remember(repository) { mutableStateOf<String?>(null) }; var attempt by remember { mutableIntStateOf(0) }
    var startupPreferences by remember(repository) { mutableStateOf<List<PreferenceRow>?>(null) }
    LaunchedEffect(repository, attempt) {
        try {
            startupPreferences = repository.dao.preferenceList()
            repository.initialize()
            ready = true
            error = null
        } catch (e: Exception) { error = "Could not open the local journal. ${e.message.orEmpty()}" }
    }
    val startupPrefs = startupPreferences.orEmpty().associate { it.key to it.value }
    val savedPreferences = startupPreferences
    val startupTheme = startupPrefs["theme"] ?: "System"
    val startupDark = startupTheme == "Dark" || startupTheme == "System" && isSystemInDarkTheme()
    if (ready && savedPreferences != null) WorklogContent(repository, quickCaptureRequest, incomingDraftId, sessionOpenRequest, savedPreferences, profileChanged)
    else if (savedPreferences == null && error == null) Box(Modifier.fillMaxSize())
    else MaterialTheme(colorScheme = resolvedWorklogColors(startupDark, startupPrefs["palette"] ?: "Default", startupPrefs["oled"] == "true"), typography = WorklogDesign.typography, shapes = WorklogDesign.shapes) {
        Surface(Modifier.fillMaxSize()) { Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text(error ?: "Opening your journal…"); if (error == null) CircularProgressIndicator() else Button(onClick = { error = null; attempt++ }) { Text("Retry") } } }
    }
}
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable private fun WorklogContent(repository: Repository, quickCaptureRequest: Int, incomingDraftId: String?, sessionOpenRequest: Int, startupPreferences: List<PreferenceRow>, profileChanged: () -> Unit) {
    val dao = repository.dao
    // Keep Room subscriptions stable while the session/processing clock recomposes the UI.
    val projectRows by remember(dao) { dao.projects() }.collectAsState(initial = null); val projects = projectRows.orEmpty(); val notes by remember(dao) { dao.notes() }.collectAsState(emptyList()); val revisions by remember(dao) { dao.revisions() }.collectAsState(emptyList()); val activities by remember(dao) { dao.activities() }.collectAsState(emptyList()); val runs by remember(dao) { dao.runs() }.collectAsState(emptyList()); val sessions by remember(dao) { dao.sessions() }.collectAsState(emptyList()); val preferenceRows by remember(dao) { dao.preferences() }.collectAsState(initial = startupPreferences); val preferences = preferenceRows.orEmpty()
    val tagRows by remember(dao) { dao.tagFlow() }.collectAsState(emptyList())
    val noteTagRows by remember(dao) { dao.noteTags() }.collectAsState(emptyList())
    val typeRows by remember(dao) { dao.workTypes() }.collectAsState(initial = null); val types = typeRows.orEmpty(); val contexts by remember(dao) { dao.contexts() }.collectAsState(emptyList()); val meta by remember(dao) { dao.activityMeta() }.collectAsState(emptyList()); val intervals by remember(dao) { dao.intervalFlow() }.collectAsState(emptyList()); val templates by remember(dao) { dao.templates() }.collectAsState(emptyList()); val views by remember(dao) { dao.savedViews() }.collectAsState(emptyList()); val reflections by remember(dao) { dao.reflections() }.collectAsState(emptyList()); val attachments by remember(dao) { dao.attachments() }.collectAsState(emptyList())
    val sessionReviews by remember(dao) { dao.sessionReviews() }.collectAsState(emptyList())
    val reviewDecisions by remember(dao) { dao.reviewDecisions() }.collectAsState(emptyList())
    val workItems by remember(dao) { dao.workItems() }.collectAsState(emptyList()); val manualTimes by remember(dao) { dao.manualTimes() }.collectAsState(emptyList()); val timeEdits by remember(dao) { dao.timeEdits() }.collectAsState(emptyList())
    LaunchedEffect(sessions.firstOrNull { it.state == "ACTIVE" }?.id) {
        if (sessions.any { it.state == "ACTIVE" }) while (true) { delay(30_000); repository.checkpointSession() }
    }
    val drafts by remember(dao) { dao.drafts() }.collectAsState(emptyList()); val sources by remember(dao) { dao.sources() }.collectAsState(emptyList())
    val prefs = preferences.associate { it.key to it.value }
    val data = JournalData(projects, notes, revisions, activities, contexts, meta, types, runs, sessions, intervals, templates, views, reflections, attachments, sources, workItems, manualTimes, timeEdits, sessionReviews, reviewDecisions, tagRows, prefs, noteTagRows)
    val captureSession = sessions.firstOrNull { it.state == "ACTIVE" || it.state == "PAUSED" }
    val activeSession = sessions.firstOrNull { it.state == "ACTIVE" }
    LaunchedEffect(activeSession?.id) {
        if (activeSession != null && repository.platform.platformName == "Android") {
            val enableNotifications = prefs["notifications"] == null
            val enableLiveAlerts = prefs["liveAlerts"] == null && prefs["notifications"] != "false"
            val showContext = prefs["notificationsProjectNames"] == null
            if (enableNotifications) repository.showSessionNotification()
            if (enableLiveAlerts) repository.preference("liveAlerts", "true")
            if (showContext) repository.preference("notificationsProjectNames", "true")
            if (enableNotifications) repository.platform.requestNotifications()
            if (!enableNotifications && !enableLiveAlerts && !showContext && prefs["notifications"] == "true") repository.platform.sessionChanged()
        }
    }
    val reviewProgress = remember(runs, notes, revisions, activities, reviewDecisions) {
        runs.filter { it.json != null && it.status in listOf("READY", "APPROVED", "REVIEWED", "STALE") }.associate { run -> run.id to runCatching { data.extractionReviewProgress(run.id) }.getOrNull() }
    }
    val readyCount = runs.count { reviewProgress[it.id]?.let { p -> p.current && p.remaining > 0 } == true || it.status == "READY" && reviewProgress[it.id] == null }
    val failedCount = runs.count { it.status in listOf("FAILED", "INTERRUPTED") }
    val processingCount = runs.count { it.status in listOf("QUEUED", "RUNNING") }
    val focusManager = LocalFocusManager.current; val keyboard = LocalSoftwareKeyboardController.current
    val theme = prefs["theme"] ?: "System"; val dark = theme == "Dark" || theme == "System" && isSystemInDarkTheme()
    val screenState = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope(); val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf("Home") }; var busy by remember { mutableStateOf(false) }
    var activeDraft by rememberSaveable { mutableStateOf(QUICK_DRAFT) }; var draftOverride by remember { mutableStateOf<CaptureDraftRow?>(null) }
    val storedDraft = drafts.find { it.id == activeDraft }; val draft = draftOverride?.takeIf { it.id == activeDraft && (storedDraft == null || it.updatedAt >= storedDraft.updatedAt) }?.let { it.copy(importing = storedDraft?.importing ?: it.importing, importError = storedDraft?.importError, closed = storedDraft?.closed ?: it.closed) } ?: storedDraft
    val raw = draft?.text.orEmpty(); val draftFiles = attachments.filter { it.draftId == activeDraft }
    val captureReady = projectRows != null && typeRows != null && draft != null && !draft.closed
    var selectedFile by rememberSaveable { mutableStateOf<String?>(null) }
    var savedCapture by remember { mutableIntStateOf(0) }; var lastSavedNote by rememberSaveable { mutableStateOf<String?>(null) }; var saveMessage by rememberSaveable { mutableStateOf<String?>(null) }; var stoppedSession by rememberSaveable { mutableStateOf<String?>(null) }; var pendingStopSession by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(savedCapture) { if (savedCapture > 0) { focusManager.clearFocus(force = true); keyboard?.hide() } }
    val focus = remember { FocusRequester() }; var focusRequest by remember { mutableIntStateOf(0) }
    var handledCaptureRequest by rememberSaveable { mutableIntStateOf(0) }; var handledSessionRequest by rememberSaveable { mutableIntStateOf(0) }; var handledIncomingDraft by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(tab, focusRequest, captureReady) { if (tab == "Home" && focusRequest > 0 && captureReady) { delay(100); focus.requestFocus() } }
    LaunchedEffect(activeDraft, storedDraft?.closed) { val loaded = repository.ensureDraft(activeDraft); if (loaded.closed) activeDraft = QUICK_DRAFT else if (draftOverride?.id != activeDraft) draftOverride = loaded }
    LaunchedEffect(repository) { repository.platform.fileImportMessages.collect { snackbar.showSnackbar(it) } }
    val selectedTagIds = draft?.tagIds.orEmpty().split(',').filter(String::isNotBlank).takeLast(1).toSet()
    var selectedNote by rememberSaveable { mutableStateOf<String?>(null) }; var selectedActivity by rememberSaveable { mutableStateOf<String?>(null) }; var editingActivity by rememberSaveable { mutableStateOf<String?>(null) }; var reviewRun by rememberSaveable { mutableStateOf<String?>(null) }
    var reviewReturnNote by rememberSaveable { mutableStateOf<String?>(null) }; var reviewReturnQueue by rememberSaveable { mutableStateOf(false) }; var completedReview by rememberSaveable { mutableStateOf<String?>(null) }
    var completedReviewSummary by rememberSaveable { mutableStateOf("") }; var completedSavedCount by rememberSaveable { mutableIntStateOf(0) }
    var projectEditor by remember { mutableStateOf<ProjectRow?>(null) }; var newProject by remember { mutableStateOf(false) }; var selectedProject by rememberSaveable { mutableStateOf<String?>(null) }
    var filterState by rememberSaveable { mutableStateOf(worklogJson.encodeToString(defaultJournalFilter())) }; val filter = worklogJson.decodeFromString<JournalFilter>(filterState); var journalJump by rememberSaveable { mutableIntStateOf(0) }
    var processingDetails by remember { mutableStateOf(false) }; var manageTypes by remember { mutableStateOf(false) }; var manageTags by remember { mutableStateOf(false) }; var deletingTemplate by remember { mutableStateOf<TemplateRow?>(null) }; var manageTemplates by remember { mutableStateOf(false) }; var templateEditor by remember { mutableStateOf<TemplateRow?>(null) }; var newTemplate by remember { mutableStateOf(false) }; var reflectDate by rememberSaveable { mutableStateOf<String?>(null) }; var reflectPeriod by rememberSaveable { mutableStateOf("DAY") }
    var showWorkItems by rememberSaveable { mutableStateOf(false) }; var itemProject by rememberSaveable { mutableStateOf<String?>(null) }; var selectedWorkItem by rememberSaveable { mutableStateOf<String?>(null) }
    var showItemEditor by rememberSaveable { mutableStateOf(false) }; var editingItem by rememberSaveable { mutableStateOf<String?>(null) }; var itemForCapture by rememberSaveable { mutableStateOf(false) }
    var showTimeHistory by rememberSaveable { mutableStateOf(false) }; var showTimeEditor by rememberSaveable { mutableStateOf(false) }; var editingTime by rememberSaveable { mutableStateOf<String?>(null) }; var timeProject by rememberSaveable { mutableStateOf<String?>(null) }; var timeItem by rememberSaveable { mutableStateOf<String?>(null) }
    var timeScopeJson by rememberSaveable { mutableStateOf(worklogJson.encodeToString(TimeBrowseScope())) }; val timeScope = worklogJson.decodeFromString<TimeBrowseScope>(timeScopeJson)
    val timeScroll = rememberScrollState(); val itemScroll = rememberScrollState()
    var timeReturnHistory by rememberSaveable { mutableStateOf(false) }; var timeReturnItem by rememberSaveable { mutableStateOf<String?>(null) }; var sessionReturnItem by rememberSaveable { mutableStateOf<String?>(null) }
    var lastItemScrollId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedWorkItem) { selectedWorkItem?.let { if (it != lastItemScrollId) { itemScroll.scrollTo(0); lastItemScrollId = it } } }
    var switchingSession by rememberSaveable { mutableStateOf<String?>(null) }; var switchProject by rememberSaveable { mutableStateOf<String?>(null) }; var switchWorkItem by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSession by rememberSaveable { mutableStateOf<String?>(null) }; var sessionReturnToHistory by rememberSaveable { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupSnapshot?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    fun perform(message: String? = null, work: suspend () -> Unit) { scope.launch { try { work(); message?.let { snackbar.showSnackbar(it) } } catch (e: CancellationException) { throw e } catch (e: Exception) { actionError = e.message ?: "Could not complete this action. Saved records are safe." } } }
    // The parent scope completes explicit persistence even when a candidate's
    // decision removes its editor. Failures return to the still-visible editor.
    suspend fun editorAction(work: suspend () -> Unit) {
        scope.async {
            try { work(); Result.success(Unit) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Result.failure(e) }
        }.await().getOrThrow()
    }
    fun editDraft(change: (CaptureDraftRow) -> CaptureDraftRow) { val old = draft ?: return; val row = change(old).copy(updatedAt = maxOf(wallTime(), old.updatedAt + 1)); draftOverride = row; perform { repository.saveDraft(row) } }
    fun toggleCaptureTag(id: String) {
        editDraft { row ->
            row.copy(tagIds = if (row.tagIds == id) "" else id)
        }
    }
    fun createItem(project: String?, forCapture: Boolean = false) { itemProject = project; itemForCapture = forCapture; editingItem = null; showItemEditor = true; showWorkItems = false; selectedWorkItem = null }
    fun addTime(project: String?, item: String?, id: String? = null) { timeReturnHistory = showTimeHistory; timeReturnItem = selectedWorkItem; timeProject = project; timeItem = item; editingTime = id; showTimeEditor = true; showTimeHistory = false; selectedWorkItem = null }
    fun finishTimeEditor() { showTimeEditor = false; showTimeHistory = timeReturnHistory; selectedWorkItem = timeReturnItem }
    fun timeHistory(project: String? = null, item: String? = null, from: String = "", to: String = "") {
        timeScopeJson = worklogJson.encodeToString(if (from.isNotBlank() && to.isNotBlank()) TimeBrowseScope(project, item, "Custom", from, to) else TimeBrowseScope(project, item))
        scope.launch { timeScroll.scrollTo(0) }; showTimeHistory = true
    }
    fun newCaptureDraft(text: String, projectId: String? = captureSession?.projectId, workItemId: String? = captureSession?.workItemId, typeId: String? = captureSession?.workTypeId) {
        perform {
            draft?.let { repository.saveDraft(it) }
            val row = repository.ensureDraft(newId())
            val next = repository.saveDraft(row.copy(text = text, projectId = projectId, workTypeId = typeId, workItemId = workItemId, updatedAt = row.updatedAt + 1))
            activeDraft = next.id; draftOverride = next; tab = "Home"; focusRequest++
        }
    }
    fun saveCapture(stopAfter: SessionRow? = null) {
        if (busy) return
        if (stopAfter != null && captureSession?.id != stopAfter.id) {
            actionError = "The open note is not attached to this session. Keep the session open until the note can be saved."
            pendingStopSession = null
            return
        }
        busy = true
        perform {
            try {
                val current = requireNotNull(draft)
                repository.saveDraft(current)
                val compatibleSession = captureSession?.takeIf { session ->
                    (current.projectId == null || current.projectId == session.projectId) &&
                        (current.workItemId == null || current.workItemId == session.workItemId)
                }
                val saved = repository.captureDraft(current.id, compatibleSession?.id)
                val note = saved.note
                draftOverride = saved.draft
                if (saved.draft.closed) activeDraft = QUICK_DRAFT
                savedCapture++
                lastSavedNote = note.id
                saveMessage = "Note saved"
                if (stopAfter != null) {
                    pendingStopSession = null
                    repository.changeSession(stopAfter.id, "end", stopAfter.revision)
                    stoppedSession = stopAfter.id
                }
                if (current.text.isNotBlank() && dao.preference("model") != null && dao.preference("autoExtract") == "true") {
                    try {
                        repository.enqueueExtraction(note.currentRevisionId)
                        saveMessage = "Note saved · AI queued"
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { saveMessage = "Note saved · AI could not start" }
                }
            } finally { busy = false }
        }
    }
    fun stopSession(session: SessionRow) {
        val hasCapture = !raw.isBlank() || draftFiles.isNotEmpty() || draft?.sourceTitle != null || draft?.sourceUrl != null || draft?.importing == true
        if (hasCapture && captureSession?.id != session.id) actionError = "Save the open note before stopping this session."
        else if (hasCapture) pendingStopSession = session.id
        else perform(null) {
            repository.changeSession(session.id, "end", session.revision)
            stoppedSession = session.id
        }
    }
    fun openSession(id: String) { selectedSession = id; sessionReturnToHistory = showTimeHistory; sessionReturnItem = selectedWorkItem; showTimeHistory = false; selectedWorkItem = null }
    fun beginSession(project: String?, type: String? = null, workItem: String? = null) {
        val current = sessions.firstOrNull { it.state != "ENDED" }
        if (current == null) perform("Session started.") { repository.startSession(project, workItem, type); stoppedSession = null }
        else { switchingSession = current.id; switchProject = project; switchWorkItem = workItem }
    }
    fun journal(f: JournalFilter) { filterState = worklogJson.encodeToString(f); tab = "Journal"; journalJump++ }
    fun process(revision: String) { perform("Note queued. Organisation will save automatically in the background.") { repository.enqueueExtraction(revision, autoSave = true) } }
    fun returnFromReview() { reviewRun = null; selectedNote = reviewReturnNote; processingDetails = reviewReturnQueue }
    fun review(id: String) {
        val progress = reviewProgress[id]
        if (progress == null || !progress.current) { actionError = "These suggestions are unavailable or refer to a previous note revision. Your note remains saved."; return }
        reviewReturnNote = selectedNote; reviewReturnQueue = processingDetails
        if (progress.complete) perform { val done = repository.finishExtractionReview(id); completedReviewSummary = reviewProgressText(done); completedSavedCount = done.saved; completedReview = id }
        else { reviewRun = id; selectedNote = null; processingDetails = false }
    }
    suspend fun advanceReview(id: String) {
        val progress = repository.extractionReviewProgress(id)
        if (progress.complete) { val done = repository.finishExtractionReview(id); returnFromReview(); completedReviewSummary = reviewProgressText(done); completedSavedCount = done.saved; completedReview = id }
    }
    fun useTemplate(t: TemplateRow) { newCaptureDraft(t.text); manageTemplates = false }

    LaunchedEffect(quickCaptureRequest, incomingDraftId, sessionOpenRequest) {
        val openSession = sessionOpenRequest > 0 && sessionOpenRequest != handledSessionRequest
        val capture = quickCaptureRequest > 0 && quickCaptureRequest != handledCaptureRequest
        val incoming = incomingDraftId != null && incomingDraftId != handledIncomingDraft
        if (!openSession && !capture && !incoming) return@LaunchedEffect
        try {
            if (openSession) { focusRequest = 0; focusManager.clearFocus(force = true); keyboard?.hide(); tab = "Home" }
            else {
                draft?.let { repository.saveDraft(it) }
                val target = if (capture) QUICK_DRAFT else requireNotNull(incomingDraftId)
                activeDraft = target; if (draftOverride?.id != target) draftOverride = null
                tab = "Home"; focusRequest++
            }
            handledCaptureRequest = quickCaptureRequest; handledSessionRequest = sessionOpenRequest; handledIncomingDraft = incomingDraftId
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { actionError = "Could not open this capture. Your existing draft is still available; try again." }
    }

    DisposableEffect(tab, selectedProject) {
        repository.platform.setBackHandler { when { tab == "Projects" && selectedProject != null -> { selectedProject = null; true }; tab != "Home" -> { tab = "Home"; true }; else -> false } }
        onDispose { repository.platform.setBackHandler(null) }
    }
    MaterialTheme(colorScheme = resolvedWorklogColors(dark, prefs["palette"] ?: "Default", prefs["oled"] == "true"), typography = WorklogDesign.typography, shapes = WorklogDesign.shapes) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background, modifier = Modifier.imePadding().testTag("worklog-main-scaffold"), topBar = {         TopAppBar(title = { Text(if (tab == "Home") "Worklog" else tab, style = MaterialTheme.typography.titleLarge) }, actions = { if (tab !in listOf("Home", "Projects")) WorklogIconAction("New note", "Add") { tab = "Home"; focusRequest++ } }) }, snackbarHost = { SnackbarHost(snackbar) }, bottomBar = {
            Column {
                if (tab != "Home") {
                    sessions.firstOrNull { it.state != "ENDED" }?.let { current -> SessionBar(repository, current, { openSession(current.id) }, { perform { repository.changeSession(current.id, if (current.state == "ACTIVE") "pause" else "resume", current.revision) } }, { stopSession(current) }) }
                    stoppedSession?.let { id -> StoppedSessionPrompt({ openSession(id); stoppedSession = null }, { stoppedSession = null }) }
                }
                WorklogNavigation(tab) { tab = it }
            }
        }) { padding ->
            // Let scrolling content draw under the floating dock; clearance belongs inside each scroll container.
            CompositionLocalProvider(LocalDockClearance provides padding.calculateBottomPadding()) {
            Column(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { screenState.SaveableStateProvider(tab) {
                    when(tab) {
                        "Home" -> HomeScreen(repository, data, raw, { text -> editDraft { it.copy(text = text) } }, busy, !captureReady,
                            save = { saveCapture() }, focus = focus, note = { selectedNote = it }, activity = { selectedActivity = it }, journal = ::journal, template = ::useTemplate, manageTemplates = { manageTemplates = true },
                            draft = draft, draftFiles = draftFiles, attach = { kind -> perform { repository.platform.chooseCaptureFiles(activeDraft, kind) } }, file = { selectedFile = it }, remove = { id -> perform { repository.removeAttachment(id) } }, selectedTagIds = selectedTagIds, toggleTag = ::toggleCaptureTag, captureSession = captureSession, openItem = { selectedWorkItem = it }, addTime = { addTime(captureSession?.projectId, captureSession?.workItemId) }, timeHistory = { timeHistory() }, savedMessage = saveMessage, openSaved = { selectedNote = lastSavedNote }, dismissSaved = { saveMessage = null; lastSavedNote = null },
                            processingCount = processingCount, readyCount = readyCount, failedCount = failedCount, openProcessing = { processingDetails = true }, sessionContent = {
                                val current = sessions.firstOrNull { it.state != "ENDED" }
                                if (current != null) SessionBar(repository, current, { openSession(current.id) }, { perform { repository.changeSession(current.id, if (current.state == "ACTIVE") "pause" else "resume", current.revision) } }, { stopSession(current) })
                                else CompactSession(repository, data, prefs["captureProject"], prefs, ::perform, null, ::beginSession, {
                                    sessions.firstOrNull { it.state != "ENDED" }?.let { active -> switchingSession = active.id; switchProject = active.projectId; switchWorkItem = active.workItemId }
                                }, ::openSession, ::stopSession)
                                stoppedSession?.let { id -> StoppedSessionPrompt({ openSession(id); stoppedSession = null }, { stoppedSession = null }) }
                            })
                        "Journal" -> JournalScreen(data, filter, { filterState = worklogJson.encodeToString(it) }, journalJump, { selectedNote = it }, { selectedActivity = it }, { name -> perform("View saved.") { dao.putView(SavedViewRow(newId(), name.trim(), filterState)) } }, { id -> perform { dao.deleteView(id) } }, { date, period -> reflectDate = date; reflectPeriod = period })
                        "Projects" -> ProjectsScreen(data, prefs, selectedProject, { selectedProject = it }, { projectEditor = it; newProject = it == null }, { p -> perform("Project updated.") { repository.archive(p) } }, { id, pinned -> perform { repository.preference("pinProject:$id", pinned.toString()) } }, { p -> perform("Empty project deleted.") { repository.deleteEmptyProject(p); selectedProject = null } }, ::journal, { selectedActivity = it }, { id -> beginSession(id) }, { id -> perform("Attachment saved locally.") { repository.addAttachment(null, id) } }, { file -> selectedFile = file.id }, repository.platform.localFilesAvailable, { id -> itemProject = id; showWorkItems = true }, { project -> timeHistory(project, from = "1970-01-01", to = today()) }, note = { selectedNote = it })
                        "Insights" -> InsightsScreen(data, ::journal, { selectedActivity = it }, { f -> timeHistory(f.project, f.workItem, f.from, f.to) }, { id -> val t = manualTimes.find { it.id == id }; addTime(t?.projectId, t?.workItemId, id) }, ::openSession)
                        "Settings" -> SettingsScreen(repository, prefs, { manageTypes = true }, { manageTags = true }, { manageTemplates = true }, { perform { repository.platform.createBackup()?.let { snackbar.showSnackbar("Backup saved to the location you chose.") } } }, { perform { repository.platform.prepareRestore()?.let { pendingRestore = it } } }, ::perform, profileChanged)
                    }
                } }
            }
            }
        }
        if (showWorkItems) WorkItemBrowser(data, itemProject, { showWorkItems = false }, { selectedWorkItem = it; showWorkItems = false }, { createItem(it) })
        data.workItems.find { it.id == selectedWorkItem }?.let { item -> WorkItemDetail(item, data, { selectedWorkItem = null }, { editingItem = item.id; itemProject = item.projectId; itemForCapture = false; showItemEditor = true; selectedWorkItem = null }, { perform { repository.pinWorkItem(item.id, !item.pinned) } }, { perform("Work item updated.") { repository.archiveWorkItem(item.id, !item.archived) } }, { perform("Empty work item deleted.") { repository.deleteEmptyWorkItem(item.id); selectedWorkItem = null } }, {
            selectedWorkItem = null; newCaptureDraft("", item.projectId, item.id, captureSession?.workTypeId ?: prefs["captureType"])
        }, { beginSession(item.projectId, captureSession?.workTypeId ?: prefs["captureType"], item.id) }, { addTime(item.projectId, item.id) }, { selectedNote = it; selectedWorkItem = null }, { id -> addTime(item.projectId, item.id, id) }, { selectedFile = it; selectedWorkItem = null }, { selectedWorkItem = null; journal(JournalFilter(workItem = item.id, project = item.projectId)) }, openSession = ::openSession, scrollState = itemScroll) }
        if (showItemEditor) WorkItemEditor(data.workItems.find { it.id == editingItem }, projects, itemProject, { showItemEditor = false; selectedWorkItem = editingItem }, { project, title, description, status, due, next -> perform("Work item saved.") {
            val item = repository.saveWorkItem(editingItem, project, title, description, status, due, next)
            if (itemForCapture) { editDraft { it.copy(projectId = item.projectId, workItemId = item.id) } } else selectedWorkItem = item.id
            showItemEditor = false
        } })
        if (showTimeHistory) TimeHistory(data, { showTimeHistory = false }, { id -> val t = manualTimes.find { it.id == id }; addTime(t?.projectId, t?.workItemId, id) }, { addTime(timeScope.project?.takeUnless { it == "UNASSIGNED" }, timeScope.item?.takeUnless { it == "UNASSIGNED" }) }, ::openSession, timeScope, { timeScopeJson = worklogJson.encodeToString(it) }, timeScroll)
        sessions.find { it.id == selectedSession }?.let { session ->
            if (session.state == "ENDED") SessionDetail(session, data, { selectedSession = null; showTimeHistory = sessionReturnToHistory; selectedWorkItem = sessionReturnItem }, { sequence, summary, cutoff, excluded -> perform("Session review saved.") { repository.reviewSession(session.id, sequence, summary, cutoff, excluded) } }, { selectedNote = it })
            else if (session.recoveryRequired || session.state == "INTERRUPTED") SessionRecovery(session, data, { selectedSession = null }, { perform("Session resumed from now.") { repository.changeSession(session.id, "resume", session.revision); selectedSession = null } }, { cutoff, excluded -> perform("Interrupted session reviewed.") { repository.finishRecoveredSession(session.id, session.revision, cutoff, excluded) } })
            else ActiveSessionDetail(repository, data, session, { selectedSession = null; showTimeHistory = sessionReturnToHistory; selectedWorkItem = sessionReturnItem }, { perform { repository.changeSession(session.id, if (session.state == "ACTIVE") "pause" else "resume", session.revision) } }, { stopSession(session) }, { selectedSession = null; switchingSession = session.id; switchProject = session.projectId; switchWorkItem = session.workItemId })
        }
        if (showTimeEditor) ManualTimeEditor(manualTimes.find { it.id == editingTime }, data, timeProject, timeItem, { finishTimeEditor() }, { project, item, type, date, minutes, source, note -> perform("Time saved.") {
            repository.saveManualTime(editingTime, project, item, type, date, minutes, source, note); finishTimeEditor()
        } }, editingTime?.let { id -> { perform("Time entry removed. Edit history retained.") { repository.removeManualTime(id); finishTimeEditor() } } })
        sessions.find { it.id == switchingSession && it.state != "ENDED" }?.let { current -> SwitchSessionDialog(current, data, switchProject, switchWorkItem, { switchingSession = null }, { project, item, type -> perform("Switched to a new session.") { repository.switchSession(current.id, current.revision, project, item, type); switchingSession = null; selectedWorkItem = null; stoppedSession = null } }) }
        if (processingDetails) DetailWindow("Local organisation", { processingDetails = false }) {
            Text("Keep using Worklog or switch apps. Notes are already saved. Phone extraction may take a minute or longer; elapsed time is not a completion estimate.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WorklogActionButton(onClick = { perform("Failed notes queued. Results will save automatically.") { repository.organiseAllNotes(retryOnly = true) } },
                    enabled = prefs["model"] != null && runs.groupBy { it.revisionId }.values.any { attempts -> attempts.maxByOrNull { it.createdAt }?.status in listOf("FAILED", "INTERRUPTED", "CANCELLED", "NO_SUGGESTIONS") }) { Text("Retry all tasks") }
                WorklogActionButton(onClick = { perform("Validated organisation saved. Original notes are unchanged.") { repository.saveAllOrganisationSuggestions() } },
                    enabled = runs.any { run -> run.status == "READY" && reviewProgress[run.id]?.let { it.current && it.remaining > 0 } == true }) { Text("Save all automatically") }
                WorklogActionButton(onClick = { processingDetails = false }) { Text("Continue in background") }
            }
            if (runs.any { it.status == "QUEUED" }) WorklogActionButton(onClick = { repository.platform.processingRequested(); processingDetails = false }) { Text("Resume queued processing") }
            runs.groupBy { it.revisionId }.values.mapNotNull { attempts -> attempts.maxByOrNull { it.createdAt } }.filter { it.status in listOf("RUNNING", "QUEUED", "READY", "FAILED", "INTERRUPTED", "CANCELLED", "NO_SUGGESTIONS") || reviewProgress[it.id]?.let { p -> p.current && p.remaining > 0 } == true }.take(20).forEach { run -> QuietCard {
                val progress = reviewProgress[run.id]
                Text(revisions.find { it.id == run.revisionId }?.text?.take(100).orEmpty(), maxLines = 2)
                if (run.status == "RUNNING") ExtractionAge(run.updatedAt)
                else Text(if (progress != null && progress.current) reviewProgressText(progress) else when (run.status) { "READY" -> "Suggestion details unavailable · note saved"; "QUEUED" -> "Waiting to organise"; "NO_SUGGESTIONS" -> "Saved · no reliable suggestions"; "CANCELLED" -> "Processing stopped"; else -> "Could not organise · note saved" }, style = MaterialTheme.typography.labelLarge)
                run.error?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                when {
                    run.status in listOf("RUNNING", "QUEUED") -> WorklogActionButton(onClick = { perform { repository.cancelExtraction(run.id) } }) { Text("Cancel processing") }
                    progress?.current == true -> WorklogActionButton(onClick = { perform("Organisation saved automatically.") {
                        repository.preference("autoSaveRun:" + run.id, "true"); repository.tryAutoSaveExtraction(run.id)
                    } }) { Text("Save automatically") }
                    else -> WorklogActionButton(onClick = { process(run.revisionId) }) { Text("Retry") }
                }
            } }
        }
        selectedNote?.let { id -> val note = notes.find { it.id == id }; val revision = revisions.find { it.id == note?.currentRevisionId }
            if (note != null && revision != null) NoteDialog(note, revision, revisions.filter { it.noteId == id }, activities.filter { a -> revisions.any { it.noteId == id && it.id == a.revisionId } }, runs.filter { it.revisionId == revision.id }, projects, types, contexts.find { it.noteId == id }, { project, type -> perform("Note context updated.") { repository.changeNoteContext(id, project, type) } }, onDismiss = { selectedNote = null }, onEdit = { text -> editorAction { repository.revise(id, text) } }, onDelete = { perform("Note deleted.") { repository.deleteNote(id); selectedNote = null } }, onProcess = { selectedNote = null; process(revision.id) }, onReview = ::review, onActivity = { selectedActivity = it; selectedNote = null }, modelReady = prefs["model"] != null, onSetupModel = { selectedNote = null; tab = "Settings" }, reviewProgress = { reviewProgress[it] }, extra = {
                if (data.noteTagNames(note).isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.noteTagNames(note).forEach { TypePill("#$it", accentCode(data.tagAccent(it))) }
                }
                WorkItemChoice(data.workItems, contexts.find { it.noteId == id }?.workItemId, contexts.find { it.noteId == id }?.projectId, { item -> perform("Work item updated.") { val c = dao.context(id); repository.changeNoteContext(id, c?.projectId, c?.workTypeId, item ?: "") } })
                Text(data.reviewStatus(note), style = MaterialTheme.typography.labelLarge)
                sources.find { it.noteId == id }?.let { source ->
                    source.title?.let { Text(it, style = MaterialTheme.typography.titleSmall) }; source.url?.let { url -> WorklogActionButton(onClick = { perform { repository.platform.openLink(url) } }) { Text(url) } }; source.sourceApp?.let { Text("Shared source: $it", style = MaterialTheme.typography.bodySmall) }
                }
                Regex("https?://[^\\s<>]+").findAll(revision.text).map { it.value }.distinct().take(12).forEach { url -> WorklogActionButton(onClick = { perform { repository.platform.openLink(url) } }) { Text(url, maxLines = 2) } }
                AttachmentPicker(repository.platform) { kind -> perform { repository.platform.chooseNoteFiles(id, kind) } }
                data.noteFiles(note).forEach { f -> AttachmentTile(f, repository.platform, { selectedFile = f.id }) }
            })
        }
        activities.find { it.id == selectedActivity }?.let { a -> ActivityDetail(a, data, { selectedActivity = null }, { editingActivity = a.id; selectedActivity = null }, {
            newCaptureDraft(data.revision(a)?.text.orEmpty()); selectedActivity = null
        }, { change -> perform { repository.updateMeta(a.id, change) } }, { selectedNote = data.revision(a)?.noteId; selectedActivity = null }, { perform("Attachment saved locally.") { repository.addAttachment(a.id, null) } }, { selectedFile = it.id }, { file -> selectedFile = file.id }, { url -> perform { repository.platform.openLink(url) } }, repository.platform.localFilesAvailable) }
        attachments.find { it.id == selectedFile }?.let { file -> AttachmentViewer(file, repository.platform, { selectedFile = null }, { caption -> perform("Caption saved.") { repository.attachmentCaption(file.id, caption) } }, { perform("Local attachment removed.") { repository.removeAttachment(file.id); selectedFile = null } }, ::perform) }
        val existing = activities.find { it.id == editingActivity }; val run = runs.find { it.id == reviewRun }; val result = remember(run?.json) { run?.json?.let { runCatching { worklogJson.decodeFromString<ExtractionResult>(it) }.getOrNull() } }
        val progress = reviewProgress[reviewRun]; val candidate = result?.activities?.firstOrNull { progress?.current == true && it.candidateIndex == progress.nextCandidateIndex }
        val candidatePosition = result?.activities?.indexOfFirst { it.candidateIndex == candidate?.candidateIndex }?.coerceAtLeast(0) ?: 0
        val revisionId = existing?.revisionId ?: run?.revisionId
        val revision = revisions.find { it.id == revisionId }; val context = contexts.find { it.noteId == revision?.noteId }
        if (revisionId != null && (existing != null || candidate != null)) ActivityEditor(existing, candidate, projects, types, if (existing != null) data.meta(existing).workTypeId else context?.workTypeId, context?.projectId, sessions, { id -> existing?.let { a -> perform("Session linked. Activity time is unchanged.") { repository.linkSession(id, a.id) } } }, revision, candidatePosition, result?.activities?.size,
            { editorAction { repository.skipReviewCandidate(requireNotNull(run).id, requireNotNull(candidate).candidateIndex); advanceReview(run.id) } }, {
                when { existing != null -> selectedActivity = existing.id; reviewRun != null -> returnFromReview() }
                editingActivity = null
            }, { project, date, details, duration, qualifier, type -> editorAction {
                repository.saveActivity(existing?.id, revisionId, existing?.extractionId ?: run?.id, project, date, details, duration, qualifier, type)
                if (candidate != null) advanceReview(requireNotNull(run).id)
                else { selectedActivity = existing?.id ?: selectedActivity; editingActivity = null }
            } }, existing?.let { { perform("Activity deleted. Original note preserved.") { repository.deleteActivity(it.id); editingActivity = null } } }, reviewProgressLabel = progress?.let(::reviewProgressText))
        else if (reviewRun != null) DetailWindow("Review suggestions", ::returnFromReview) {
            if (progress?.current == true && progress.complete) { Text(reviewProgressText(progress)); Button(onClick = { val id = reviewRun; if (id != null) perform { advanceReview(id) } }) { Text("Finish review") } }
            else Text("These suggestions are unavailable or refer to a previous revision. Your original note remains saved.")
        }
        if (completedReview != null) AlertDialog(onDismissRequest = { completedReview = null }, title = { Text("Review complete") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(completedReviewSummary, modifier = Modifier.testTag("review-complete-summary"))
            if (completedSavedCount == 0) Text("No suggestions saved. Your original note remains in the journal.")
        } }, confirmButton = { WorklogActionButton(onClick = { completedReview = null }) { Text("Done") } })
        if (newProject || projectEditor != null) ProjectEditor(projectEditor, prefs, { newProject = false; projectEditor = null }) { name, description, color, icon -> perform("Project saved.") {
            val saved = repository.project(projectEditor?.id, name, description)
            repository.preference("projectColor:${saved.id}", color)
            repository.preference("projectIcon:${saved.id}", icon)
            newProject = false; projectEditor = null
        } }
        if (manageTypes) TypeManager(data, { manageTypes = false }, { old, name, color -> perform("Work type saved.") { repository.saveWorkType(old, name, color) } }, { type -> perform { dao.putWorkType(type.copy(archived = !type.archived)) } }, { type -> perform("Work type deleted.") { repository.deleteWorkType(type.id) } }, { type, direction -> perform { repository.moveWorkType(type, direction) } })
        if (manageTags) TagManager(data, prefs, { manageTags = false }, { old, name, color -> perform("Tag saved.") {
            val tag = repository.saveTag(old?.id, name)
            repository.preference("tagColor:${tag.id}", accentHex(color))
        } }, { tag -> perform(null) {
            repository.deleteTag(tag.id)
            dao.deletePreference("tagColor:${tag.id}")
        } })
        deletingTemplate?.let { template -> AlertDialog(onDismissRequest = { deletingTemplate = null }, title = { Text("Delete template?") }, text = { Text("Delete “${template.name}”? Saved notes and drafts are kept.") }, confirmButton = { WorklogActionButton(onClick = { perform { dao.deleteTemplate(template.id); deletingTemplate = null } }) { Text("Delete", color = MaterialTheme.colorScheme.error) } }, dismissButton = { WorklogActionButton(onClick = { deletingTemplate = null }) { Text("Cancel") } }) }
        if (manageTemplates) DetailWindow("Note templates", { manageTemplates = false }) {
            Text("Templates prefill a new draft. They never create work history until you save.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = { newTemplate = true }) { Text("New template") }
            templates.forEach { t -> QuietCard { SectionTitle(t.name, if (t.pinned) "Unpin" else "Pin", { perform { dao.putTemplate(t.copy(pinned = !t.pinned)) } }); Text(t.text, style = MaterialTheme.typography.bodySmall, maxLines = 3); Row { WorklogActionButton(onClick = { useTemplate(t) }, modifier = Modifier.testTag("use-template-${t.id}")) { Text("Use") }; WorklogIconAction("Edit ${t.name}", "Edit") { templateEditor = t }; WorklogIconAction("Delete ${t.name}", "Delete", destructive = true) { deletingTemplate = t } } } }
        }
        if (newTemplate || templateEditor != null) TemplateEditor(templateEditor, data, { newTemplate = false; templateEditor = null }, { t -> perform("Template saved.") { repository.saveTemplate(t); newTemplate = false; templateEditor = null } })
        pendingRestore?.let { backup -> AlertDialog(onDismissRequest = { perform { repository.platform.discardRestore(backup); pendingRestore = null } }, title = { Text("Replace this journal?") }, text = { Text("This backup contains ${backup.journal.notes.size} notes, ${backup.journal.activities.size} activities and ${backup.attachments.size} attachments. Restoring replaces current records on this device. Create a backup of your current journal first if you want to keep it. Model files and device notification settings stay on this device.") }, confirmButton = { WorklogActionButton(onClick = { perform("Backup restored.") { repository.restoreBackup(backup); repository.ensureDraft(); draftOverride = null; activeDraft = QUICK_DRAFT; selectedFile = null; pendingRestore = null; selectedNote = null; selectedActivity = null; selectedProject = null } }) { Text("Replace and restore") } }, dismissButton = { WorklogActionButton(onClick = { perform { repository.platform.discardRestore(backup); pendingRestore = null } }) { Text("Cancel") } }) }
        reflectDate?.let { date -> ReflectionEditor(date, reflectPeriod, reflections.find { it.date == date && it.period == reflectPeriod }, { reflectDate = null }, { row -> perform("Reflection saved.") { repository.saveReflection(row); reflectDate = null } }) }
        pendingStopSession?.let { id ->
            val session = captureSession?.takeIf { it.id == id }
            AlertDialog(
                onDismissRequest = { pendingStopSession = null },
                title = { Text("Save note before stopping?") },
                text = { Text("This note belongs to the current work session. Save it before ending the session.") },
                confirmButton = {
                    WorklogActionButton(onClick = { session?.let { saveCapture(it) } }, enabled = session != null && !busy && draft?.importing != true) {
                        Text(if (busy) "Saving…" else "Save note & stop")
                    }
                },
                dismissButton = { WorklogActionButton(onClick = { pendingStopSession = null }) { Text("Keep session running") } },
            )
        }
        actionError?.let { message -> AlertDialog(onDismissRequest = { actionError = null }, title = { Text("Could not complete this action") }, text = { Text(message) }, confirmButton = { WorklogActionButton(onClick = { actionError = null }) { Text("OK") } }) }
    }
}

@Composable private fun ExtractionAge(updatedAt: Long) {
    var now by remember { mutableLongStateOf(wallTime()) }
    LaunchedEffect(updatedAt) { while (true) { now = wallTime(); delay(1_000) } }
    Text("Organising · ${elapsedLabel((now - updatedAt).coerceAtLeast(0))}", style = MaterialTheme.typography.labelLarge)
}
