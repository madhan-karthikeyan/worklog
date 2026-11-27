package com.worklog.app.data.repository

import com.worklog.app.domain.model.EntryDraft
import com.worklog.app.domain.model.EntryFilter
import com.worklog.app.domain.model.JournalEntry
import com.worklog.app.domain.model.Project
import com.worklog.app.domain.model.WorkEntry
import kotlinx.coroutines.flow.Flow

interface WorklogRepository {
    fun observeProjects(): Flow<List<Project>>
    fun observeEntries(filter: EntryFilter = EntryFilter()): Flow<List<JournalEntry>>
    fun observeEntry(id: String): Flow<JournalEntry?>
    suspend fun getEntry(id: String): WorkEntry?
    suspend fun saveEntry(draft: EntryDraft, id: String? = null): String
    suspend fun deleteEntry(id: String)
    suspend fun saveProject(name: String, description: String, id: String? = null): String
    suspend fun setProjectArchived(id: String, archived: Boolean)
}

