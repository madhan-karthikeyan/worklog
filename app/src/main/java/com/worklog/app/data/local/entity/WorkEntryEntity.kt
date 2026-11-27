package com.worklog.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.worklog.app.domain.model.JournalEntry
import com.worklog.app.domain.model.WorkEntry

@Entity(
    tableName = "work_entries",
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"],
        onDelete = ForeignKey.RESTRICT,
    )],
    indices = [Index("projectId"), Index(value = ["workDate", "createdAt"])],
)
data class WorkEntryEntity(
    @PrimaryKey val id: String,
    val projectId: String?,
    val workDate: String,
    val createdAt: Long,
    val updatedAt: Long,
    val rawNote: String,
    val title: String?,
    val category: String?,
    val durationMinutes: Int?,
    val workCompleted: String?,
    val outcome: String?,
    val blockers: String?,
    val nextSteps: String?,
    val evidence: String?,
) {
    fun toModel() = WorkEntry(
        id, projectId, workDate, createdAt, updatedAt, rawNote, title, category,
        durationMinutes, workCompleted, outcome, blockers, nextSteps, evidence,
    )
}

data class EntryWithProject(@Embedded val entry: WorkEntryEntity, val projectName: String?) {
    fun toModel() = JournalEntry(entry.toModel(), projectName)
}

