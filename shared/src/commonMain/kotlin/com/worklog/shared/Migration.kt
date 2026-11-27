package com.worklog.shared

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE review_decisions (runId TEXT NOT NULL, candidateIndex INTEGER NOT NULL, revisionId TEXT NOT NULL, sourceHash TEXT NOT NULL, decision TEXT NOT NULL, activityId TEXT, createdAt INTEGER NOT NULL, PRIMARY KEY(runId, candidateIndex), FOREIGN KEY(runId) REFERENCES extraction_runs(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(revisionId) REFERENCES raw_revisions(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(activityId) REFERENCES activities(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        connection.execSQL("CREATE INDEX index_review_decisions_revisionId ON review_decisions(revisionId)")
        connection.execSQL("CREATE INDEX index_review_decisions_activityId ON review_decisions(activityId)")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE note_context ADD COLUMN sessionId TEXT DEFAULT NULL REFERENCES work_sessions(id) ON DELETE SET NULL")
        connection.execSQL("CREATE INDEX index_note_context_sessionId ON note_context(sessionId)")
        connection.execSQL("ALTER TABLE capture_drafts ADD COLUMN tagIds TEXT NOT NULL DEFAULT ''")
        connection.execSQL("CREATE TABLE note_tags (noteId TEXT NOT NULL, tagId TEXT NOT NULL, PRIMARY KEY(noteId, tagId), FOREIGN KEY(noteId) REFERENCES raw_notes(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(tagId) REFERENCES tags(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        connection.execSQL("CREATE INDEX index_note_tags_tagId ON note_tags(tagId)")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE session_reviews (id TEXT NOT NULL PRIMARY KEY, sessionId TEXT NOT NULL, sequence INTEGER NOT NULL, summary TEXT NOT NULL, cutoffAt INTEGER, excluded INTEGER NOT NULL, reason TEXT NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(sessionId) REFERENCES work_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        connection.execSQL("CREATE UNIQUE INDEX index_session_reviews_sessionId_sequence ON session_reviews(sessionId, sequence)")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(connection: SQLiteConnection) {
        listOf(
            "CREATE TABLE work_items (id TEXT NOT NULL PRIMARY KEY, projectId TEXT, title TEXT NOT NULL, description TEXT NOT NULL, status TEXT NOT NULL, dueDate TEXT, nextStep TEXT NOT NULL, pinned INTEGER NOT NULL, archived INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE RESTRICT)",
            "CREATE INDEX index_work_items_projectId ON work_items(projectId)",
            "ALTER TABLE note_context ADD COLUMN workItemId TEXT DEFAULT NULL REFERENCES work_items(id) ON DELETE RESTRICT",
            "CREATE INDEX index_note_context_workItemId ON note_context(workItemId)",
            "ALTER TABLE capture_drafts ADD COLUMN workItemId TEXT DEFAULT NULL REFERENCES work_items(id) ON DELETE RESTRICT",
            "CREATE INDEX index_capture_drafts_workItemId ON capture_drafts(workItemId)",
            "ALTER TABLE work_sessions ADD COLUMN workItemId TEXT DEFAULT NULL REFERENCES work_items(id) ON DELETE RESTRICT",
            "CREATE INDEX index_work_sessions_workItemId ON work_sessions(workItemId)",
            "ALTER TABLE work_sessions ADD COLUMN workTypeId TEXT DEFAULT NULL REFERENCES work_types(id) ON DELETE RESTRICT",
            "CREATE INDEX index_work_sessions_workTypeId ON work_sessions(workTypeId)",
            "CREATE TABLE manual_time (id TEXT NOT NULL PRIMARY KEY, projectId TEXT, workItemId TEXT, workTypeId TEXT, workDate TEXT NOT NULL, durationSeconds INTEGER NOT NULL, source TEXT NOT NULL, note TEXT NOT NULL, deleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(workItemId) REFERENCES work_items(id) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(workTypeId) REFERENCES work_types(id) ON UPDATE NO ACTION ON DELETE RESTRICT)",
            "CREATE INDEX index_manual_time_projectId ON manual_time(projectId)", "CREATE INDEX index_manual_time_workItemId ON manual_time(workItemId)", "CREATE INDEX index_manual_time_workTypeId ON manual_time(workTypeId)", "CREATE INDEX index_manual_time_workDate ON manual_time(workDate)",
            "CREATE TABLE manual_time_edits (id TEXT NOT NULL PRIMARY KEY, timeId TEXT NOT NULL, beforeJson TEXT, afterJson TEXT NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(timeId) REFERENCES manual_time(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX index_manual_time_edits_timeId ON manual_time_edits(timeId)"
        ).forEach(connection::execSQL)
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(connection: SQLiteConnection) {
        listOf(
            "CREATE TABLE IF NOT EXISTS capture_drafts (id TEXT NOT NULL PRIMARY KEY, text TEXT NOT NULL, projectId TEXT, workTypeId TEXT, sourceTitle TEXT, sourceUrl TEXT, sourceApp TEXT, updatedAt INTEGER NOT NULL, importing INTEGER NOT NULL, importError TEXT, closed INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS capture_sources (noteId TEXT NOT NULL PRIMARY KEY, title TEXT, url TEXT, sourceApp TEXT, FOREIGN KEY(noteId) REFERENCES raw_notes(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE TABLE attachments_v4 (id TEXT NOT NULL PRIMARY KEY, activityId TEXT, projectId TEXT, name TEXT NOT NULL, mime TEXT NOT NULL, storageName TEXT NOT NULL, hash TEXT NOT NULL, size INTEGER NOT NULL, createdAt INTEGER NOT NULL, noteId TEXT, draftId TEXT, caption TEXT NOT NULL, sourceUrl TEXT, FOREIGN KEY(activityId) REFERENCES activities(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(noteId) REFERENCES raw_notes(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(draftId) REFERENCES capture_drafts(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "INSERT INTO attachments_v4 (id,activityId,projectId,name,mime,storageName,hash,size,createdAt,noteId,draftId,caption,sourceUrl) SELECT id,activityId,projectId,name,mime,storageName,hash,size,createdAt,NULL,NULL,'',NULL FROM attachments",
            "DROP TABLE attachments", "ALTER TABLE attachments_v4 RENAME TO attachments",
            "CREATE INDEX index_attachments_activityId ON attachments(activityId)", "CREATE INDEX index_attachments_projectId ON attachments(projectId)",
            "CREATE INDEX index_attachments_noteId ON attachments(noteId)", "CREATE INDEX index_attachments_draftId ON attachments(draftId)"
        ).forEach(connection::execSQL)
    }
}

// Legacy tables remain intact. Importing their contents is a separate idempotent transaction.
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        val statements = listOf(
            "CREATE TABLE IF NOT EXISTS raw_notes (id TEXT NOT NULL PRIMARY KEY, currentRevisionId TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS raw_revisions (id TEXT NOT NULL PRIMARY KEY, noteId TEXT NOT NULL, sequence INTEGER NOT NULL, text TEXT NOT NULL, hash TEXT NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(noteId) REFERENCES raw_notes(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS index_raw_revisions_noteId ON raw_revisions(noteId)",
            "CREATE UNIQUE INDEX IF NOT EXISTS index_raw_revisions_noteId_sequence ON raw_revisions(noteId, sequence)",
            "CREATE TABLE IF NOT EXISTS extraction_runs (id TEXT NOT NULL PRIMARY KEY, revisionId TEXT NOT NULL, sourceHash TEXT NOT NULL, model TEXT NOT NULL, status TEXT NOT NULL, json TEXT, error TEXT, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, FOREIGN KEY(revisionId) REFERENCES raw_revisions(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS index_extraction_runs_revisionId ON extraction_runs(revisionId)",
            "CREATE TABLE IF NOT EXISTS activities (id TEXT NOT NULL PRIMARY KEY, revisionId TEXT NOT NULL, extractionId TEXT, projectId TEXT, workDate TEXT NOT NULL, data TEXT NOT NULL, durationSeconds INTEGER, durationQualifier TEXT, stale INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, FOREIGN KEY(revisionId) REFERENCES raw_revisions(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(extractionId) REFERENCES extraction_runs(id) ON UPDATE NO ACTION ON DELETE SET NULL)",
            "CREATE INDEX IF NOT EXISTS index_activities_revisionId ON activities(revisionId)",
            "CREATE INDEX IF NOT EXISTS index_activities_projectId ON activities(projectId)",
            "CREATE INDEX IF NOT EXISTS index_activities_extractionId ON activities(extractionId)",
            "CREATE INDEX IF NOT EXISTS index_activities_workDate ON activities(workDate)",
            "CREATE TABLE IF NOT EXISTS tags (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS index_tags_name ON tags(name)",
            "CREATE TABLE IF NOT EXISTS activity_tags (activityId TEXT NOT NULL, tagId TEXT NOT NULL, PRIMARY KEY(activityId, tagId), FOREIGN KEY(activityId) REFERENCES activities(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(tagId) REFERENCES tags(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS index_activity_tags_tagId ON activity_tags(tagId)",
            "CREATE TABLE IF NOT EXISTS work_sessions (id TEXT NOT NULL PRIMARY KEY, projectId TEXT, state TEXT NOT NULL, startedAt INTEGER NOT NULL, endedAt INTEGER, knownActiveMs INTEGER NOT NULL, bootId TEXT NOT NULL, anchorMs INTEGER, revision INTEGER NOT NULL, recoveryRequired INTEGER NOT NULL, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE RESTRICT)",
            "CREATE INDEX IF NOT EXISTS index_work_sessions_projectId ON work_sessions(projectId)",
            "CREATE TABLE IF NOT EXISTS session_activities (sessionId TEXT NOT NULL, activityId TEXT NOT NULL, allocatedSeconds INTEGER, PRIMARY KEY(sessionId, activityId), FOREIGN KEY(sessionId) REFERENCES work_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(activityId) REFERENCES activities(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS index_session_activities_activityId ON session_activities(activityId)",
            "CREATE TABLE IF NOT EXISTS session_intervals (id TEXT NOT NULL PRIMARY KEY, sessionId TEXT NOT NULL, bootId TEXT NOT NULL, startedWall INTEGER NOT NULL, startedMono INTEGER NOT NULL, endedWall INTEGER, endedMono INTEGER, checkpointMono INTEGER NOT NULL, interrupted INTEGER NOT NULL, FOREIGN KEY(sessionId) REFERENCES work_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS index_session_intervals_sessionId ON session_intervals(sessionId)",
            "CREATE TABLE IF NOT EXISTS preferences (`key` TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)"
        )
        statements.forEach(connection::execSQL)
    }
}


// Additive only: existing notes, activities, projects and timestamps are untouched.
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        listOf(
            "CREATE TABLE IF NOT EXISTS work_types (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, color INTEGER NOT NULL, position INTEGER NOT NULL, archived INTEGER NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS index_work_types_name ON work_types(name)",
            "CREATE TABLE IF NOT EXISTS note_context (noteId TEXT NOT NULL PRIMARY KEY, projectId TEXT, workTypeId TEXT, FOREIGN KEY(noteId) REFERENCES raw_notes(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(workTypeId) REFERENCES work_types(id) ON UPDATE NO ACTION ON DELETE RESTRICT)",
            "CREATE INDEX IF NOT EXISTS index_note_context_projectId ON note_context(projectId)",
            "CREATE INDEX IF NOT EXISTS index_note_context_workTypeId ON note_context(workTypeId)",
            "CREATE TABLE IF NOT EXISTS activity_meta (activityId TEXT NOT NULL PRIMARY KEY, workTypeId TEXT, pinned INTEGER NOT NULL, archived INTEGER NOT NULL, blockerResolved INTEGER NOT NULL, nextResolved INTEGER NOT NULL, FOREIGN KEY(activityId) REFERENCES activities(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(workTypeId) REFERENCES work_types(id) ON UPDATE NO ACTION ON DELETE RESTRICT)",
            "CREATE INDEX IF NOT EXISTS index_activity_meta_workTypeId ON activity_meta(workTypeId)",
            "CREATE TABLE IF NOT EXISTS templates (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, text TEXT NOT NULL, projectId TEXT, workTypeId TEXT, pinned INTEGER NOT NULL, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(workTypeId) REFERENCES work_types(id) ON UPDATE NO ACTION ON DELETE RESTRICT)",
            "CREATE INDEX IF NOT EXISTS index_templates_projectId ON templates(projectId)",
            "CREATE INDEX IF NOT EXISTS index_templates_workTypeId ON templates(workTypeId)",
            "CREATE TABLE IF NOT EXISTS saved_views (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, filter TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS reflections (date TEXT NOT NULL, period TEXT NOT NULL, accomplishment TEXT NOT NULL, learned TEXT NOT NULL, blocker TEXT NOT NULL, followUp TEXT NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(date,period))",
            "CREATE TABLE IF NOT EXISTS attachments (id TEXT NOT NULL PRIMARY KEY, activityId TEXT, projectId TEXT, name TEXT NOT NULL, mime TEXT NOT NULL, storageName TEXT NOT NULL, hash TEXT NOT NULL, size INTEGER NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(activityId) REFERENCES activities(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS index_attachments_activityId ON attachments(activityId)",
            "CREATE INDEX IF NOT EXISTS index_attachments_projectId ON attachments(projectId)"
        ).forEach(connection::execSQL)
    }
}
