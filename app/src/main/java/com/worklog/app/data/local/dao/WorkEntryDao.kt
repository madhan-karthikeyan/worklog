package com.worklog.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.worklog.app.data.local.entity.EntryWithProject
import com.worklog.app.data.local.entity.WorkEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkEntryDao {
    @Query("""
        SELECT e.*, p.name AS projectName FROM work_entries e
        LEFT JOIN projects p ON p.id = e.projectId
        WHERE (:projectId IS NULL OR e.projectId = :projectId)
          AND (:unassignedOnly = 0 OR e.projectId IS NULL)
          AND (:fromDate IS NULL OR e.workDate >= :fromDate)
          AND (:toDate IS NULL OR e.workDate <= :toDate)
          AND (e.rawNote LIKE :pattern ESCAPE '\'
            OR e.title LIKE :pattern ESCAPE '\'
            OR e.workCompleted LIKE :pattern ESCAPE '\'
            OR e.outcome LIKE :pattern ESCAPE '\'
            OR e.blockers LIKE :pattern ESCAPE '\'
            OR e.nextSteps LIKE :pattern ESCAPE '\')
        ORDER BY e.workDate DESC, e.createdAt DESC, e.id ASC
    """)
    fun observeFiltered(
        pattern: String, projectId: String?, unassignedOnly: Boolean, fromDate: String?, toDate: String?,
    ): Flow<List<EntryWithProject>>

    @Query("""
        SELECT e.*, p.name AS projectName FROM work_entries e
        LEFT JOIN projects p ON p.id = e.projectId WHERE e.id = :id
    """)
    fun observe(id: String): Flow<EntryWithProject?>

    @Query("SELECT * FROM work_entries WHERE id = :id")
    suspend fun get(id: String): WorkEntryEntity?

    @Insert
    suspend fun insert(entry: WorkEntryEntity)

    @Update
    suspend fun update(entry: WorkEntryEntity): Int

    @Query("DELETE FROM work_entries WHERE id = :id")
    suspend fun delete(id: String): Int
}

