package com.worklog.shared

import androidx.room.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Entity(tableName = "work_items", foreignKeys = [ForeignKey(entity = ProjectRow::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("projectId")])
@Serializable data class WorkItemRow(@PrimaryKey val id: String, val projectId: String?, val title: String, val description: String, val status: String, val dueDate: String?, val nextStep: String, val pinned: Boolean, val archived: Boolean, val createdAt: Long, val updatedAt: Long)

@Entity(tableName = "manual_time", foreignKeys = [ForeignKey(entity = ProjectRow::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkItemRow::class, parentColumns = ["id"], childColumns = ["workItemId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkTypeRow::class, parentColumns = ["id"], childColumns = ["workTypeId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("projectId"), Index("workItemId"), Index("workTypeId"), Index("workDate")])
@Serializable data class ManualTimeRow(@PrimaryKey val id: String, val projectId: String?, val workItemId: String?, val workTypeId: String?, val workDate: String, val durationSeconds: Long, val source: String, val note: String, val deleted: Boolean, val createdAt: Long, val updatedAt: Long)

@Entity(tableName = "manual_time_edits", foreignKeys = [ForeignKey(entity = ManualTimeRow::class, parentColumns = ["id"], childColumns = ["timeId"], onDelete = ForeignKey.CASCADE)], indices = [Index("timeId")])
@Serializable data class ManualTimeEditRow(@PrimaryKey val id: String, val timeId: String, val beforeJson: String?, val afterJson: String, val createdAt: Long)

val workItemStatuses = listOf("NOT_STARTED", "IN_PROGRESS", "BLOCKED", "DONE")
fun workItemStatusLabel(status: String) = when(status) { "NOT_STARTED" -> "Not started"; "IN_PROGRESS" -> "In progress"; "BLOCKED" -> "Blocked"; "DONE" -> "Done"; else -> status }

suspend fun Repository.saveWorkItem(id: String?, projectId: String?, title: String, description: String = "", status: String = "NOT_STARTED", dueDate: String? = null, nextStep: String = ""): WorkItemRow = transaction {
    require(title.trim().length in 1..160) { "Give the work item a title of 1–160 characters." }
    require(description.length <= 12_000 && nextStep.length <= 2_000) { "Keep descriptions within 12,000 and next steps within 2,000 characters." }
    require(status in workItemStatuses); require(dueDate == null || validDate(dueDate)) { "Use a valid due date: YYYY-MM-DD." }
    val old = id?.let { requireNotNull(dao.workItem(it)) { "This work item was removed." } }
    projectId?.let { require(dao.project(it)?.let { p -> p.status == "ACTIVE" || old?.projectId == p.id } == true) { "Choose an active project." } }
    if (old != null && old.projectId != projectId) require(!workItemHasHistory(old.id) && dao.draftList().none { it.workItemId == old.id }) { "This work item has linked history or a draft. Keep its project and create a separate item for another project." }
    val now = maxOf(wallTime(), (old?.updatedAt ?: 0) + 1)
    WorkItemRow(old?.id ?: newId(), projectId, title.trim(), description.trim(), status, dueDate, nextStep.trim(), old?.pinned ?: false, old?.archived ?: false, old?.createdAt ?: now, now).also { dao.putWorkItem(it) }
}
internal suspend fun Repository.workItemHasHistory(id: String) = dao.contextList().any { it.workItemId == id } || dao.sessionList().any { it.workItemId == id } || dao.manualTimeList().any { it.workItemId == id }
suspend fun Repository.archiveWorkItem(id: String, archived: Boolean) = transaction {
    val old = requireNotNull(dao.workItem(id)); require(!archived || dao.currentSession()?.workItemId != id) { "Stop or switch the current session before archiving this work item." }
    dao.putWorkItem(old.copy(archived = archived, updatedAt = maxOf(wallTime(), old.updatedAt + 1)))
}
suspend fun Repository.pinWorkItem(id: String, pinned: Boolean) = transaction {
    val old = requireNotNull(dao.workItem(id)); dao.putWorkItem(old.copy(pinned = pinned, updatedAt = maxOf(wallTime(), old.updatedAt + 1)))
}
suspend fun Repository.deleteEmptyWorkItem(id: String) = transaction {
    requireNotNull(dao.workItem(id)); require(!workItemHasHistory(id) && dao.draftList().none { it.workItemId == id }) { "This work item has history or a draft. Archive it to preserve them." }
    dao.deleteWorkItem(id)
}
internal suspend fun Repository.validateWorkItem(id: String?, projectId: String?, previousId: String? = null) {
    if (id == null) return
    val item = requireNotNull(dao.workItem(id)) { "Choose an existing work item." }
    require(item.projectId == projectId) { "The work item belongs to a different project. Choose its project or clear the work item." }
    require(!item.archived || item.id == previousId) { "Restore this work item before adding work." }
}
suspend fun Repository.saveManualTime(id: String?, projectId: String?, workItemId: String?, typeId: String?, date: String, minutes: String, source: String, note: String): ManualTimeRow = transaction {
    val old = id?.let { requireNotNull(dao.manualTime(it)) { "This time entry was removed." } }
    require(old?.deleted != true) { "This time entry was removed." }
    require(validDate(date) && date <= today()) { "Choose a valid date up to today." }
    val value = minutes.toLongOrNull()
    val dayMinutes = (dayBounds(date).second - dayBounds(date).first) / 60_000
    require(value != null && value in 1..dayMinutes) { "Enter positive whole minutes within this day ($dayMinutes minutes maximum)." }
    require(source in listOf("MANUAL_EXACT", "USER_ESTIMATE")) { "Choose exact or estimated time." }
    require(note.length <= 4_000) { "Keep time notes within 4,000 characters." }
    projectId?.let { require(dao.project(it)?.let { p -> p.status == "ACTIVE" || old?.projectId == p.id } == true) { "Choose an active project." } }
    validateWorkItem(workItemId, projectId, old?.workItemId)
    typeId?.let { require(dao.workTypeList().any { t -> t.id == it && (!t.archived || old?.workTypeId == it) }) { "Choose an active work type." } }
    val now = maxOf(wallTime(), (old?.updatedAt ?: 0) + 1)
    val row = ManualTimeRow(old?.id ?: newId(), projectId, workItemId, typeId, date, value * 60, source, note.trim(), false, old?.createdAt ?: now, now)
    dao.putManualTime(row); dao.putTimeEdit(ManualTimeEditRow(newId(), row.id, old?.let { worklogJson.encodeToString(it) }, worklogJson.encodeToString(row), now)); row
}
suspend fun Repository.removeManualTime(id: String) = transaction {
    val old = requireNotNull(dao.manualTime(id)); if (!old.deleted) {
        val now = maxOf(wallTime(), old.updatedAt + 1); val row = old.copy(deleted = true, updatedAt = now)
        dao.putManualTime(row); dao.putTimeEdit(ManualTimeEditRow(newId(), id, worklogJson.encodeToString(old), worklogJson.encodeToString(row), now))
    }
}
