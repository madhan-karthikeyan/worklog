package com.worklog.shared

import androidx.room.*
import kotlinx.serialization.Serializable

@Entity(tableName = "work_types", indices = [Index(value = ["name"], unique = true)])
@Serializable data class WorkTypeRow(@PrimaryKey val id: String, val name: String, val color: Long, val position: Int, val archived: Boolean)
@Entity(tableName = "note_context", foreignKeys = [ForeignKey(entity = RawNoteRow::class, parentColumns = ["id"], childColumns = ["noteId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = ProjectRow::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkTypeRow::class, parentColumns = ["id"], childColumns = ["workTypeId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkItemRow::class, parentColumns = ["id"], childColumns = ["workItemId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = SessionRow::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.SET_NULL)], indices = [Index("projectId"), Index("workTypeId"), Index("workItemId"), Index("sessionId")])
@Serializable data class NoteContextRow(@PrimaryKey val noteId: String, val projectId: String?, val workTypeId: String?, @ColumnInfo(defaultValue = "NULL") val workItemId: String? = null, @ColumnInfo(defaultValue = "NULL") val sessionId: String? = null)
@Entity(tableName = "activity_meta", foreignKeys = [ForeignKey(entity = ActivityRow::class, parentColumns = ["id"], childColumns = ["activityId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = WorkTypeRow::class, parentColumns = ["id"], childColumns = ["workTypeId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("workTypeId")])
@Serializable data class ActivityMetaRow(@PrimaryKey val activityId: String, val workTypeId: String? = null, val pinned: Boolean = false, val archived: Boolean = false, val blockerResolved: Boolean = false, val nextResolved: Boolean = false)
@Entity(tableName = "templates", foreignKeys = [ForeignKey(entity = ProjectRow::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkTypeRow::class, parentColumns = ["id"], childColumns = ["workTypeId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("projectId"), Index("workTypeId")])
@Serializable data class TemplateRow(@PrimaryKey val id: String, val name: String, val text: String, val projectId: String?, val workTypeId: String?, val pinned: Boolean)
@Entity(tableName = "saved_views")
@Serializable data class SavedViewRow(@PrimaryKey val id: String, val name: String, val filter: String)
@Entity(tableName = "reflections", primaryKeys = ["date", "period"])
@Serializable data class ReflectionRow(val date: String, val period: String, val accomplishment: String, val learned: String, val blocker: String, val followUp: String, val updatedAt: Long)
@Entity(tableName = "capture_drafts", foreignKeys = [ForeignKey(entity = WorkItemRow::class, parentColumns = ["id"], childColumns = ["workItemId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("workItemId")])
@Serializable data class CaptureDraftRow(@PrimaryKey val id: String, val text: String = "", val projectId: String? = null, val workTypeId: String? = null, val sourceTitle: String? = null, val sourceUrl: String? = null, val sourceApp: String? = null, val updatedAt: Long = 0, val importing: Boolean = false, val importError: String? = null, val closed: Boolean = false, @ColumnInfo(defaultValue = "NULL") val workItemId: String? = null, val tagIds: String = "")
@Entity(tableName = "capture_sources", foreignKeys = [ForeignKey(entity = RawNoteRow::class, parentColumns = ["id"], childColumns = ["noteId"], onDelete = ForeignKey.CASCADE)])
@Serializable data class CaptureSourceRow(@PrimaryKey val noteId: String, val title: String?, val url: String?, val sourceApp: String?)
@Entity(tableName = "attachments", foreignKeys = [ForeignKey(entity = ActivityRow::class, parentColumns = ["id"], childColumns = ["activityId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = ProjectRow::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = RawNoteRow::class, parentColumns = ["id"], childColumns = ["noteId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = CaptureDraftRow::class, parentColumns = ["id"], childColumns = ["draftId"], onDelete = ForeignKey.CASCADE)], indices = [Index("activityId"), Index("projectId"), Index("noteId"), Index("draftId")])
@Serializable data class AttachmentRow(@PrimaryKey val id: String, val activityId: String?, val projectId: String?, val name: String, val mime: String, val storageName: String, val hash: String, val size: Long, val createdAt: Long, val noteId: String? = null, val draftId: String? = null, val caption: String = "", val sourceUrl: String? = null)

val workTypeColors = listOf(
    0xff77b8aaL, 0xffd5a873L, 0xff99aee0L, 0xffb6a0ccL, 0xff8cb7c5L, 0xffa4b87bL,
    0xffd47c90L, 0xff8b78c5L, 0xff548a60L, 0xffbf8d34L, 0xff55799fL, 0xffbd6d3dL,
)
val workTypeColorNames = listOf("Teal", "Amber", "Blue", "Plum", "Sky", "Olive", "Rose", "Purple", "Green", "Gold", "Steel", "Copper")
val defaultWorkTypes = listOf("Develop", "Debug", "Research", "Learn", "Testing", "Code Review", "Documentation", "Planning", "Meeting / Discussion", "Analysis", "Data Cleaning", "Data Visualization", "Maintenance", "Support", "Administration", "Other")
val starterTags = listOf("bug", "follow-up", "meeting", "research", "testing", "sql", "python", "data-quality", "dashboard", "etl", "visualization")

val starterTemplates = listOf(
    Triple("Research session", "Investigated: \nFound: \nNext: ", "Research"),
    Triple("Debugging session", "Issue: \nTried: \nResult: ", "Debug"),
    Triple("Development update", "Worked on: \nCompleted: \nNext: ", "Develop"),
    Triple("Code review", "Reviewed: \nFeedback: \nFollow-up: ", "Code Review"),
    Triple("Meeting notes", "Discussed: \nDecisions: \nNext: ", "Meeting / Discussion"),
    Triple("Learning session", "Learned: \nPractised: \nNext: ", "Learn"),
    Triple("Daily wrap-up", "Completed: \nLearned: \nBlocked by: \nTomorrow: ", "Other"),
    Triple("Data cleaning", "Dataset: \nQuality issue: \nCleaning steps: \nValidation: ", "Data Cleaning"),
    Triple("SQL investigation", "Question: \nQuery / tables: \nFinding: \nFollow-up: ", "Analysis"),
    Triple("Analysis memo", "Question: \nMethod: \nObserved result: \nLimitations: \nNext: ", "Analysis"),
    Triple("Dashboard update", "Data/source: \nChange: \nValidation: \nOpen issue: ", "Data Visualization"),
)
fun legacyType(name: String) = when (name) { "Development" -> "Develop"; "Learning" -> "Learn"; "Meeting" -> "Meeting / Discussion"; else -> name }
