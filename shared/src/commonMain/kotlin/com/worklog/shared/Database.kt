package com.worklog.shared

import androidx.room.*
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
@Serializable
data class ProjectRow(@PrimaryKey val id: String, val name: String, val description: String?, val status: String, val createdAt: Long, val updatedAt: Long)

@Entity(tableName = "work_entries", foreignKeys = [ForeignKey(entity = ProjectRow::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("projectId"), Index(value = ["workDate", "createdAt"])])
@Serializable
data class LegacyEntryRow(@PrimaryKey val id: String, val projectId: String?, val workDate: String, val createdAt: Long, val updatedAt: Long, val rawNote: String, val title: String?, val category: String?, val durationMinutes: Int?, val workCompleted: String?, val outcome: String?, val blockers: String?, val nextSteps: String?, val evidence: String?)

@Entity(tableName = "raw_notes")
@Serializable
data class RawNoteRow(@PrimaryKey val id: String, val currentRevisionId: String, val createdAt: Long, val updatedAt: Long)
@Entity(tableName = "raw_revisions", foreignKeys = [ForeignKey(entity = RawNoteRow::class, parentColumns = ["id"], childColumns = ["noteId"], onDelete = ForeignKey.CASCADE)], indices = [Index("noteId"), Index(value = ["noteId", "sequence"], unique = true)])
@Serializable
data class RevisionRow(@PrimaryKey val id: String, val noteId: String, val sequence: Int, val text: String, val hash: String, val createdAt: Long)
@Entity(tableName = "extraction_runs", foreignKeys = [ForeignKey(entity = RevisionRow::class, parentColumns = ["id"], childColumns = ["revisionId"], onDelete = ForeignKey.CASCADE)], indices = [Index("revisionId")])
@Serializable
data class ExtractionRow(@PrimaryKey val id: String, val revisionId: String, val sourceHash: String, val model: String, val status: String, val json: String?, val error: String?, val createdAt: Long, val updatedAt: Long)
@Entity(tableName = "activities", foreignKeys = [ForeignKey(entity = RevisionRow::class, parentColumns = ["id"], childColumns = ["revisionId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = ProjectRow::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = ExtractionRow::class, parentColumns = ["id"], childColumns = ["extractionId"], onDelete = ForeignKey.SET_NULL)], indices = [Index("revisionId"), Index("projectId"), Index("extractionId"), Index("workDate")])
@Serializable
data class ActivityRow(@PrimaryKey val id: String, val revisionId: String, val extractionId: String?, val projectId: String?, val workDate: String, val data: String, val durationSeconds: Long?, val durationQualifier: String?, val stale: Boolean, val createdAt: Long, val updatedAt: Long)
@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
@Serializable
data class TagRow(@PrimaryKey val id: String, val name: String)
@Entity(tableName = "note_tags", primaryKeys = ["noteId", "tagId"], foreignKeys = [ForeignKey(entity = RawNoteRow::class, parentColumns = ["id"], childColumns = ["noteId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = TagRow::class, parentColumns = ["id"], childColumns = ["tagId"], onDelete = ForeignKey.CASCADE)], indices = [Index("tagId")])
@Serializable
data class NoteTagRow(val noteId: String, val tagId: String)
@Entity(tableName = "activity_tags", primaryKeys = ["activityId", "tagId"], foreignKeys = [ForeignKey(entity = ActivityRow::class, parentColumns = ["id"], childColumns = ["activityId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = TagRow::class, parentColumns = ["id"], childColumns = ["tagId"], onDelete = ForeignKey.CASCADE)], indices = [Index("tagId")])
@Serializable
data class ActivityTagRow(val activityId: String, val tagId: String)
@Entity(tableName = "work_sessions", foreignKeys = [ForeignKey(entity = ProjectRow::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkItemRow::class, parentColumns = ["id"], childColumns = ["workItemId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkTypeRow::class, parentColumns = ["id"], childColumns = ["workTypeId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("projectId"), Index("workItemId"), Index("workTypeId")])
@Serializable
data class SessionRow(@PrimaryKey val id: String, val projectId: String?, val state: String, val startedAt: Long, val endedAt: Long?, val knownActiveMs: Long, val bootId: String, val anchorMs: Long?, val revision: Long, val recoveryRequired: Boolean, @ColumnInfo(defaultValue = "NULL") val workItemId: String? = null, @ColumnInfo(defaultValue = "NULL") val workTypeId: String? = null)
@Entity(tableName = "session_intervals", foreignKeys = [ForeignKey(entity = SessionRow::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)], indices = [Index("sessionId")])
@Serializable
data class SessionIntervalRow(@PrimaryKey val id: String, val sessionId: String, val bootId: String, val startedWall: Long, val startedMono: Long, val endedWall: Long?, val endedMono: Long?, val checkpointMono: Long, val interrupted: Boolean)
@Entity(tableName = "session_activities", primaryKeys = ["sessionId", "activityId"], foreignKeys = [ForeignKey(entity = SessionRow::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = ActivityRow::class, parentColumns = ["id"], childColumns = ["activityId"], onDelete = ForeignKey.CASCADE)], indices = [Index("activityId")])
@Serializable
data class SessionActivityRow(val sessionId: String, val activityId: String, val allocatedSeconds: Long?)
@Entity(tableName = "preferences")
@Serializable
data class PreferenceRow(@PrimaryKey val key: String, val value: String)

@Dao
interface WorklogDao {
    @Query("SELECT * FROM review_decisions ORDER BY createdAt, runId, candidateIndex") fun reviewDecisions(): Flow<List<ReviewDecisionRow>>
    @Query("SELECT * FROM review_decisions ORDER BY createdAt, runId, candidateIndex") suspend fun reviewDecisionList(): List<ReviewDecisionRow>
    @Insert suspend fun putReviewDecision(row: ReviewDecisionRow)
    @Query("DELETE FROM review_decisions") suspend fun clearReviewDecisions()
    @Query("SELECT * FROM session_reviews ORDER BY sequence DESC") fun sessionReviews(): Flow<List<SessionReviewRow>>
    @Query("SELECT * FROM session_reviews ORDER BY sequence DESC") suspend fun sessionReviewList(): List<SessionReviewRow>
    @Insert suspend fun putSessionReview(row: SessionReviewRow)
    @Query("DELETE FROM session_reviews") suspend fun clearSessionReviews()
    @Query("SELECT * FROM work_items ORDER BY pinned DESC, updatedAt DESC") fun workItems(): Flow<List<WorkItemRow>>
    @Query("SELECT * FROM work_items ORDER BY pinned DESC, updatedAt DESC") suspend fun workItemList(): List<WorkItemRow>
    @Query("SELECT * FROM work_items WHERE id=:id") suspend fun workItem(id: String): WorkItemRow?
    @Upsert suspend fun putWorkItem(row: WorkItemRow)
    @Query("DELETE FROM work_items WHERE id=:id") suspend fun deleteWorkItem(id: String)
    @Query("DELETE FROM work_items") suspend fun clearWorkItems()
    @Query("SELECT * FROM manual_time ORDER BY workDate DESC, createdAt DESC") fun manualTimes(): Flow<List<ManualTimeRow>>
    @Query("SELECT * FROM manual_time ORDER BY workDate DESC, createdAt DESC") suspend fun manualTimeList(): List<ManualTimeRow>
    @Query("SELECT * FROM manual_time WHERE id=:id") suspend fun manualTime(id: String): ManualTimeRow?
    @Upsert suspend fun putManualTime(row: ManualTimeRow)
    @Query("DELETE FROM manual_time") suspend fun clearManualTimes()
    @Insert suspend fun putTimeEdit(row: ManualTimeEditRow)
    @Query("SELECT * FROM manual_time_edits ORDER BY createdAt DESC") fun timeEdits(): Flow<List<ManualTimeEditRow>>
    @Query("SELECT * FROM manual_time_edits ORDER BY createdAt DESC") suspend fun timeEditList(): List<ManualTimeEditRow>
    @Query("DELETE FROM manual_time_edits") suspend fun clearTimeEdits()
    @Query("SELECT * FROM projects ORDER BY status, name COLLATE NOCASE") fun projects(): Flow<List<ProjectRow>>
    @Query("SELECT * FROM projects") suspend fun projectList(): List<ProjectRow>
    @Query("SELECT * FROM projects WHERE id=:id") suspend fun project(id: String): ProjectRow?
    @Upsert suspend fun putProject(row: ProjectRow)
    @Query("SELECT * FROM raw_notes ORDER BY createdAt DESC") fun notes(): Flow<List<RawNoteRow>>
    @Query("SELECT * FROM raw_notes ORDER BY createdAt DESC") suspend fun noteList(): List<RawNoteRow>
    @Query("SELECT * FROM raw_revisions ORDER BY createdAt DESC") suspend fun revisionList(): List<RevisionRow>
    @Query("SELECT * FROM extraction_runs ORDER BY createdAt DESC") suspend fun runList(): List<ExtractionRow>
    @Query("SELECT * FROM work_sessions ORDER BY startedAt DESC") suspend fun sessionList(): List<SessionRow>
    @Query("SELECT * FROM raw_notes WHERE id=:id") suspend fun note(id: String): RawNoteRow?
    @Query("SELECT * FROM raw_revisions WHERE id=:id") suspend fun revision(id: String): RevisionRow?
    @Query("SELECT * FROM raw_revisions ORDER BY createdAt DESC") fun revisions(): Flow<List<RevisionRow>>
    @Insert suspend fun insertNote(row: RawNoteRow)
    @Upsert suspend fun putNote(row: RawNoteRow)
    @Insert suspend fun insertRevision(row: RevisionRow)
    @Query("DELETE FROM raw_notes WHERE id=:id") suspend fun deleteNote(id: String)
    @Query("UPDATE activities SET stale=1 WHERE revisionId=:revisionId") suspend fun stale(revisionId: String)
    @Query("SELECT * FROM activities ORDER BY workDate DESC, createdAt DESC, id") fun activities(): Flow<List<ActivityRow>>
    @Query("SELECT * FROM activities ORDER BY workDate DESC, createdAt DESC, id") suspend fun activityList(): List<ActivityRow>
    @Query("SELECT * FROM activities WHERE id=:id") suspend fun activity(id: String): ActivityRow?
    @Upsert suspend fun putActivity(row: ActivityRow)
    @Query("DELETE FROM activities WHERE id=:id") suspend fun deleteActivity(id: String)
    @Query("SELECT * FROM extraction_runs ORDER BY createdAt DESC") fun runs(): Flow<List<ExtractionRow>>
    @Upsert suspend fun putRun(row: ExtractionRow)
    @Query("SELECT * FROM extraction_runs WHERE id=:id") suspend fun run(id: String): ExtractionRow?
    @Query("UPDATE extraction_runs SET status='INTERRUPTED', error='Processing was interrupted. Retry when ready.' WHERE status='RUNNING'") suspend fun interruptRuns()
    @Query("SELECT * FROM tags") suspend fun tags(): List<TagRow>
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE") fun tagFlow(): Flow<List<TagRow>>
    @Upsert suspend fun putTag(row: TagRow)
    @Query("DELETE FROM tags WHERE id=:id") suspend fun deleteTag(id: String)
    @Query("UPDATE OR IGNORE note_tags SET tagId=:toId WHERE tagId=:fromId") suspend fun reassignNoteTag(fromId: String, toId: String)
    @Query("SELECT * FROM note_tags") fun noteTags(): Flow<List<NoteTagRow>>
    @Query("SELECT * FROM note_tags") suspend fun noteTagList(): List<NoteTagRow>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putNoteTag(row: NoteTagRow)
    @Query("DELETE FROM note_tags WHERE noteId=:id") suspend fun clearNoteTags(id: String)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putActivityTag(row: ActivityTagRow)
    @Query("DELETE FROM activity_tags WHERE activityId=:id") suspend fun clearTags(id: String)
    @Query("UPDATE OR IGNORE activity_tags SET tagId=:toId WHERE tagId=:fromId") suspend fun reassignActivityTag(fromId: String, toId: String)
    @Query("SELECT * FROM work_sessions ORDER BY startedAt DESC") fun sessions(): Flow<List<SessionRow>>
    @Query("SELECT * FROM work_sessions WHERE state IN ('ACTIVE','PAUSED','INTERRUPTED') LIMIT 1") suspend fun currentSession(): SessionRow?
    @Query("SELECT * FROM work_sessions WHERE id=:id") suspend fun session(id: String): SessionRow?
    @Query("DELETE FROM work_sessions WHERE id=:id") suspend fun deleteSession(id: String)
    @Upsert suspend fun putSession(row: SessionRow)
    @Query("SELECT * FROM session_intervals WHERE sessionId=:id AND endedMono IS NULL AND interrupted=0 LIMIT 1") suspend fun openInterval(id: String): SessionIntervalRow?
    @Query("SELECT * FROM session_intervals WHERE sessionId=:id AND endedMono IS NULL") suspend fun openIntervals(id: String): List<SessionIntervalRow>
    @Query("SELECT * FROM session_intervals") fun intervalFlow(): Flow<List<SessionIntervalRow>>
    @Query("SELECT * FROM session_intervals") suspend fun intervals(): List<SessionIntervalRow>
    @Upsert suspend fun putInterval(row: SessionIntervalRow)
    @Query("DELETE FROM work_entries WHERE id=:id") suspend fun deleteLegacy(id: String)
    @Upsert suspend fun linkSession(row: SessionActivityRow)
    @Query("SELECT * FROM session_activities") suspend fun sessionLinks(): List<SessionActivityRow>
    @Query("SELECT * FROM activity_tags") suspend fun activityTags(): List<ActivityTagRow>
    @Query("SELECT * FROM preferences") fun preferences(): Flow<List<PreferenceRow>>
    @Query("SELECT * FROM preferences") suspend fun preferenceList(): List<PreferenceRow>
    @Query("SELECT value FROM preferences WHERE `key`=:key") suspend fun preference(key: String): String?
    @Query("DELETE FROM preferences WHERE `key`=:key") suspend fun deletePreference(key: String)
    @Upsert suspend fun putPreference(row: PreferenceRow)
    @Query("DELETE FROM attachments") suspend fun clearAttachments()
    @Query("DELETE FROM note_tags") suspend fun clearNoteTags()
    @Query("DELETE FROM activity_tags") suspend fun clearActivityTags()
    @Query("DELETE FROM session_activities") suspend fun clearSessionLinks()
    @Query("DELETE FROM session_intervals") suspend fun clearIntervals()
    @Query("DELETE FROM work_sessions") suspend fun clearSessions()
    @Query("DELETE FROM activity_meta") suspend fun clearMeta()
    @Query("DELETE FROM activities") suspend fun clearActivities()
    @Query("DELETE FROM extraction_runs") suspend fun clearRuns()
    @Query("DELETE FROM note_context") suspend fun clearContexts()
    @Query("DELETE FROM raw_revisions") suspend fun clearRevisions()
    @Query("DELETE FROM raw_notes") suspend fun clearNotes()
    @Query("DELETE FROM templates") suspend fun clearTemplates()
    @Query("DELETE FROM work_entries") suspend fun clearLegacy()
    @Query("DELETE FROM projects") suspend fun clearProjects()
    @Query("DELETE FROM work_types") suspend fun clearTypes()
    @Query("DELETE FROM tags") suspend fun clearTagsTable()
    @Query("DELETE FROM saved_views") suspend fun clearViews()
    @Query("DELETE FROM reflections") suspend fun clearReflections()
    @Query("DELETE FROM preferences") suspend fun clearPreferences()
    @Upsert suspend fun putLegacy(row: LegacyEntryRow)
    @Query("SELECT * FROM work_types ORDER BY position, name") fun workTypes(): Flow<List<WorkTypeRow>>
    @Query("SELECT * FROM work_types ORDER BY position, name") suspend fun workTypeList(): List<WorkTypeRow>
    @Query("DELETE FROM work_types") suspend fun clearWorkTypes()
    @Query("UPDATE note_context SET workTypeId=:toId WHERE workTypeId=:fromId") suspend fun reassignContextWorkType(fromId: String, toId: String)
    @Query("UPDATE activity_meta SET workTypeId=:toId WHERE workTypeId=:fromId") suspend fun reassignMetaWorkType(fromId: String, toId: String)
    @Query("UPDATE templates SET workTypeId=:toId WHERE workTypeId=:fromId") suspend fun reassignTemplateWorkType(fromId: String, toId: String)
    @Query("UPDATE work_sessions SET workTypeId=:toId WHERE workTypeId=:fromId") suspend fun reassignSessionWorkType(fromId: String, toId: String)
    @Query("UPDATE manual_time SET workTypeId=:toId WHERE workTypeId=:fromId") suspend fun reassignManualTimeWorkType(fromId: String, toId: String)
    @Query("UPDATE capture_drafts SET workTypeId=:toId WHERE workTypeId=:fromId") suspend fun reassignDraftWorkType(fromId: String, toId: String)
    @Upsert suspend fun putWorkType(row: WorkTypeRow)
    @Query("DELETE FROM work_types WHERE id=:id") suspend fun deleteWorkType(id: String)
    @Query("SELECT * FROM note_context") fun contexts(): Flow<List<NoteContextRow>>
    @Query("SELECT * FROM note_context") suspend fun contextList(): List<NoteContextRow>
    @Query("SELECT * FROM note_context WHERE noteId=:id") suspend fun context(id: String): NoteContextRow?
    @Upsert suspend fun putContext(row: NoteContextRow)
    @Query("SELECT * FROM activity_meta") fun activityMeta(): Flow<List<ActivityMetaRow>>
    @Query("SELECT * FROM activity_meta") suspend fun metaList(): List<ActivityMetaRow>
    @Query("SELECT * FROM activity_meta WHERE activityId=:id") suspend fun meta(id: String): ActivityMetaRow?
    @Upsert suspend fun putMeta(row: ActivityMetaRow)
    @Query("SELECT * FROM templates ORDER BY pinned DESC, name") fun templates(): Flow<List<TemplateRow>>
    @Query("SELECT * FROM templates") suspend fun templateList(): List<TemplateRow>
    @Upsert suspend fun putTemplate(row: TemplateRow)
    @Query("DELETE FROM templates WHERE id=:id") suspend fun deleteTemplate(id: String)
    @Query("UPDATE templates SET projectId=NULL WHERE projectId IS NOT NULL") suspend fun detachTemplateProjects()
    @Query("SELECT * FROM saved_views ORDER BY name") fun savedViews(): Flow<List<SavedViewRow>>
    @Query("SELECT * FROM saved_views") suspend fun viewList(): List<SavedViewRow>
    @Upsert suspend fun putView(row: SavedViewRow)
    @Query("DELETE FROM saved_views WHERE id=:id") suspend fun deleteView(id: String)
    @Query("SELECT * FROM reflections ORDER BY date DESC") fun reflections(): Flow<List<ReflectionRow>>
    @Query("SELECT * FROM reflections") suspend fun reflectionList(): List<ReflectionRow>
    @Upsert suspend fun putReflection(row: ReflectionRow)
    @Query("SELECT * FROM attachments ORDER BY createdAt DESC") fun attachments(): Flow<List<AttachmentRow>>
    @Query("SELECT * FROM attachments") suspend fun attachmentList(): List<AttachmentRow>
    @Upsert suspend fun putAttachment(row: AttachmentRow)
    @Query("DELETE FROM attachments WHERE id=:id") suspend fun deleteAttachment(id: String)
    @Query("SELECT * FROM capture_drafts ORDER BY updatedAt DESC") fun drafts(): Flow<List<CaptureDraftRow>>
    @Query("SELECT * FROM capture_drafts") suspend fun draftList(): List<CaptureDraftRow>
    @Query("SELECT * FROM capture_drafts WHERE id=:id") suspend fun draft(id: String): CaptureDraftRow?
    @Upsert suspend fun putDraft(row: CaptureDraftRow)
    @Query("DELETE FROM capture_drafts") suspend fun clearDrafts()
    @Query("SELECT * FROM capture_sources") fun sources(): Flow<List<CaptureSourceRow>>
    @Query("SELECT * FROM capture_sources") suspend fun sourceList(): List<CaptureSourceRow>
    @Upsert suspend fun putSource(row: CaptureSourceRow)
    @Query("DELETE FROM capture_sources") suspend fun clearSources()
    @Query("DELETE FROM projects WHERE id=:id") suspend fun deleteProject(id: String)
    @Query("SELECT * FROM work_entries") suspend fun legacy(): List<LegacyEntryRow>
}

@Database(entities = [ProjectRow::class, LegacyEntryRow::class, RawNoteRow::class, RevisionRow::class, ExtractionRow::class, ActivityRow::class, TagRow::class, NoteTagRow::class, ActivityTagRow::class, SessionRow::class, SessionActivityRow::class, SessionIntervalRow::class, PreferenceRow::class, WorkTypeRow::class, NoteContextRow::class, ActivityMetaRow::class, TemplateRow::class, SavedViewRow::class, ReflectionRow::class, AttachmentRow::class, CaptureDraftRow::class, CaptureSourceRow::class, WorkItemRow::class, ManualTimeRow::class, ManualTimeEditRow::class, SessionReviewRow::class, ReviewDecisionRow::class], version = 8, exportSchema = true)
@ConstructedBy(WorklogDatabaseConstructor::class)
abstract class WorklogDatabase : RoomDatabase() { abstract fun dao(): WorklogDao }
@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object WorklogDatabaseConstructor : RoomDatabaseConstructor<WorklogDatabase> { override fun initialize(): WorklogDatabase }
