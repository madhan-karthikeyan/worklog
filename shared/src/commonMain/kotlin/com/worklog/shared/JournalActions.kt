package com.worklog.shared

suspend fun Repository.saveWorkType(old: WorkTypeRow?, name: String, color: Long) = transaction {
    require(name.isNotBlank() && name.trim().length <= 48) { "Use a work type name of 1–48 characters." }
    val all = dao.workTypeList()
    require(all.none { it.id != old?.id && it.name.equals(name.trim(), true) }) { "A work type with this name already exists." }
    dao.putWorkType(WorkTypeRow(old?.id ?: newId(), name.trim(), color, old?.position ?: (all.maxOfOrNull { it.position } ?: -1) + 1, old?.archived ?: false))
}

/** Merge profile-local taxonomy rows into shared IDs without breaking journal references. */
suspend fun Repository.mergeSharedTag(row: TagRow) = transaction {
    val collision = dao.tags().firstOrNull { it.id != row.id && it.name.equals(row.name, true) }
    if (collision != null) {
        val notes = dao.noteTagList().filter { it.tagId == collision.id }
        val activities = dao.activityTags().filter { it.tagId == collision.id }
        dao.deleteTag(collision.id)
        dao.putTag(row)
        notes.forEach { dao.putNoteTag(it.copy(tagId = row.id)) }
        activities.forEach { dao.putActivityTag(it.copy(tagId = row.id)) }
    } else dao.putTag(row)
}

suspend fun Repository.mergeSharedWorkType(row: WorkTypeRow) = transaction {
    val collision = dao.workTypeList().firstOrNull { it.id != row.id && it.name.equals(row.name, true) }
    if (collision != null) {
        dao.putWorkType(collision.copy(name = "${collision.name} · sync ${collision.id.take(6)}", archived = true))
        dao.putWorkType(row)
        dao.reassignContextWorkType(collision.id, row.id)
        dao.reassignMetaWorkType(collision.id, row.id)
        dao.reassignTemplateWorkType(collision.id, row.id)
        dao.reassignSessionWorkType(collision.id, row.id)
        dao.reassignManualTimeWorkType(collision.id, row.id)
        dao.reassignDraftWorkType(collision.id, row.id)
        if (dao.preference("captureType") == collision.id) dao.putPreference(PreferenceRow("captureType", row.id))
        dao.deleteWorkType(collision.id)
    } else dao.putWorkType(row)
}
suspend fun Repository.moveWorkType(type: WorkTypeRow, direction: Int) = transaction {
    val all = dao.workTypeList(); val at = all.indexOfFirst { it.id == type.id }; val other = all.getOrNull(at + direction) ?: return@transaction
    dao.putWorkType(type.copy(position = other.position)); dao.putWorkType(other.copy(position = type.position))
}
suspend fun Repository.updateMeta(id: String, change: (ActivityMetaRow) -> ActivityMetaRow) = transaction {
    requireNotNull(dao.activity(id)); val current = dao.meta(id) ?: ActivityMetaRow(id); val next = change(current)
    require(next.activityId == id); dao.putMeta(next)
}
suspend fun Repository.deleteEmptyProject(project: ProjectRow) = transaction {
    require(dao.activityList().none { it.projectId == project.id } && dao.contextList().none { it.projectId == project.id } && dao.sessionList().none { it.projectId == project.id } && dao.templateList().none { it.projectId == project.id } && dao.attachmentList().none { it.projectId == project.id } && dao.workItemList().none { it.projectId == project.id } && dao.manualTimeList().none { it.projectId == project.id } && dao.draftList().none { it.projectId == project.id }) { "This project has history or linked items. Archive it to preserve them." }
    dao.deleteProject(project.id)
    dao.deletePreference("projectColor:${project.id}")
    dao.deletePreference("projectIcon:${project.id}")
    dao.deletePreference("pinProject:${project.id}")
}
suspend fun Repository.saveTemplate(row: TemplateRow) {
    require(row.name.isNotBlank() && row.name.length <= 80 && row.text.isNotBlank() && row.text.length <= 12_000) { "Give this template a name and note text (up to 12,000 characters)." }; dao.putTemplate(row)
}
suspend fun Repository.saveReflection(row: ReflectionRow) {
    require(validDate(row.date) && row.period in listOf("DAY", "WEEK")); require(listOf(row.accomplishment, row.learned, row.blocker, row.followUp).all { it.length <= 12_000 }); dao.putReflection(row.copy(updatedAt = wallTime()))
}

suspend fun Repository.changeNoteContext(noteId: String, projectId: String?, typeId: String?, workItemId: String? = null) = transaction {
    requireNotNull(dao.note(noteId))
    val old = dao.context(noteId)
    projectId?.let { require(dao.project(it)?.let { p -> p.status == "ACTIVE" || old?.projectId == p.id } == true) { "Choose an active project." } }
    typeId?.let { require(dao.workTypeList().any { t -> t.id == it && (!t.archived || old?.workTypeId == it) }) { "Choose an active work type." } }
    val item = if (workItemId == "") null else workItemId ?: old?.workItemId?.takeIf { dao.workItem(it)?.projectId == projectId }
    validateWorkItem(item, projectId, old?.workItemId)
    dao.putContext(NoteContextRow(noteId, projectId, typeId, item, old?.sessionId))
}
