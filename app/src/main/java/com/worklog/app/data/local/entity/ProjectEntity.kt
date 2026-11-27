package com.worklog.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.worklog.app.domain.model.Project
import com.worklog.app.domain.model.ProjectStatus

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String?,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
) {
    fun toModel() = Project(id, name, description, ProjectStatus.valueOf(status), createdAt, updatedAt)
}

