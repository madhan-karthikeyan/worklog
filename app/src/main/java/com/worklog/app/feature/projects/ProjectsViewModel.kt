package com.worklog.app.feature.projects

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.worklog.app.data.repository.WorklogRepository
import com.worklog.app.domain.model.Project
import com.worklog.app.domain.model.ProjectStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class ProjectEditor(
    val id: String? = null, val name: String = "", val description: String = "",
    val saving: Boolean = false, val nameError: String? = null, val error: String? = null,
)

class ProjectsViewModel(private val saved: SavedStateHandle, private val repository: WorklogRepository) : ViewModel() {
    var editor by mutableStateOf(if (saved.get<Boolean>("open") == true) ProjectEditor(
        id = saved["id"], name = saved["name"] ?: "", description = saved["description"] ?: "",
    ) else null)
        private set
    var busyId by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun open(project: Project? = null) {
        editor = ProjectEditor(project?.id, project?.name.orEmpty(), project?.description.orEmpty())
        persist()
    }
    fun update(name: String, description: String) {
        val current = editor ?: return
        if (current.saving) return
        editor = current.copy(name = name, description = description, nameError = null, error = null)
        persist()
    }
    private fun persist() {
        saved["open"] = editor != null
        saved["id"] = editor?.id
        saved["name"] = editor?.name
        saved["description"] = editor?.description
    }
    fun close() { if (editor?.saving != true) { editor = null; persist() } }
    fun save() {
        val current = editor ?: return
        if (current.saving) return
        if (current.name.isBlank()) { editor = current.copy(nameError = "Enter a project name."); return }
        editor = current.copy(saving = true)
        viewModelScope.launch {
            try {
                repository.saveProject(current.name, current.description, current.id)
                editor = null
                persist()
                message = "Project saved"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                editor = current.copy(error = "Could not save this project. Your draft is still here.")
            }
        }
    }
    fun toggleArchive(project: Project) {
        if (busyId != null) return
        busyId = project.id
        viewModelScope.launch {
            try {
                val archive = project.status == ProjectStatus.ACTIVE
                repository.setProjectArchived(project.id, archive)
                message = if (archive) "Project archived. Its entries are preserved." else "Project reactivated"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                message = "Could not update this project. Try again."
            } finally { busyId = null }
        }
    }
    fun consumeMessage() { message = null }
}

