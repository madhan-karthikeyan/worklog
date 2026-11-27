package com.worklog.app.data.repository

import androidx.room.withTransaction
import com.worklog.app.data.local.database.WorklogDatabase
import com.worklog.app.data.local.entity.ProjectEntity
import com.worklog.app.data.local.entity.WorkEntryEntity
import com.worklog.app.domain.model.EntryDraft
import com.worklog.app.domain.model.EntryFilter
import com.worklog.app.domain.model.EntryValidation
import com.worklog.app.domain.model.ProjectStatus
import com.worklog.app.domain.model.literalSearchPattern
import com.worklog.app.domain.model.optionalText
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.map

class RoomWorklogRepository(
    private val database: WorklogDatabase,
    private val clock: Clock = Clock.systemUTC(),
) : WorklogRepository {
    override fun observeProjects() = database.projects().observeAll().map { rows -> rows.map { it.toModel() } }

    override fun observeEntries(filter: EntryFilter) = database.entries().observeFiltered(
        pattern = literalSearchPattern(filter.keyword), projectId = filter.projectId,
        unassignedOnly = filter.unassignedOnly, fromDate = filter.fromDate, toDate = filter.toDate,
    ).map { rows -> rows.map { it.toModel() } }

    override fun observeEntry(id: String) = database.entries().observe(id).map { it?.toModel() }

    override suspend fun getEntry(id: String) = database.entries().get(id)?.toModel()

    override suspend fun saveEntry(draft: EntryDraft, id: String?): String = database.withTransaction {
        val existing = id?.let { requireNotNull(database.entries().get(it)) { "This entry no longer exists." } }
        // rawNote is an immutable source record. Structured edits never replace its original wording.
        val confirmed = if (existing == null) draft else draft.copy(rawNote = existing.rawNote)
        EntryValidation.requireValid(confirmed)
        confirmed.projectId?.let { projectId ->
            val project = requireNotNull(database.projects().get(projectId)) { "Choose an existing project." }
            require(project.status == ProjectStatus.ACTIVE.name || existing?.projectId == projectId) {
                "Choose an active project or leave this entry unassigned."
            }
        }
        val now = clock.millis()
        val entryId = existing?.id ?: UUID.randomUUID().toString()
        val entry = WorkEntryEntity(
            id = entryId, projectId = confirmed.projectId, workDate = confirmed.workDate,
            createdAt = existing?.createdAt ?: now,
            updatedAt = existing?.let { maxOf(now, it.updatedAt + 1) } ?: now,
            rawNote = confirmed.rawNote, title = confirmed.title.optionalText(),
            category = confirmed.category.optionalText(), durationMinutes = confirmed.duration.toIntOrNull(),
            workCompleted = confirmed.workCompleted.optionalText(), outcome = confirmed.outcome.optionalText(),
            blockers = confirmed.blockers.optionalText(), nextSteps = confirmed.nextSteps.optionalText(),
            evidence = confirmed.evidence.optionalText(),
        )
        if (existing == null) database.entries().insert(entry)
        else check(database.entries().update(entry) == 1) { "Could not update this entry." }
        entryId
    }

    override suspend fun deleteEntry(id: String) {
        check(database.entries().delete(id) == 1) { "This entry no longer exists." }
    }

    override suspend fun saveProject(name: String, description: String, id: String?): String = database.withTransaction {
        require(name.isNotBlank()) { "Enter a project name." }
        val existing = id?.let { requireNotNull(database.projects().get(it)) { "This project no longer exists." } }
        val now = clock.millis()
        val project = ProjectEntity(
            id = existing?.id ?: UUID.randomUUID().toString(), name = name.trim(),
            description = description.optionalText(), status = existing?.status ?: ProjectStatus.ACTIVE.name,
            createdAt = existing?.createdAt ?: now,
            updatedAt = existing?.let { maxOf(now, it.updatedAt + 1) } ?: now,
        )
        if (existing == null) database.projects().insert(project)
        else check(database.projects().update(project) == 1) { "Could not update this project." }
        project.id
    }

    override suspend fun setProjectArchived(id: String, archived: Boolean) = database.withTransaction {
        val project = requireNotNull(database.projects().get(id)) { "This project no longer exists." }
        check(database.projects().update(project.copy(
            status = if (archived) ProjectStatus.ARCHIVED.name else ProjectStatus.ACTIVE.name,
            updatedAt = maxOf(clock.millis(), project.updatedAt + 1),
        )) == 1) { "Could not update this project." }
    }
}

