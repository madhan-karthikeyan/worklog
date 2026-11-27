package com.worklog.shared

/** Filters use the same UNASSIGNED/UNLABELLED sentinels as the journal and time history. */
data class TimeInsightScope(
    val from: String,
    val to: String,
    val project: String? = null,
    val workItem: String? = null,
    val workType: String? = null,
)

/** Exact source identifiers, not note/activity IDs: opening these must never add activity time. */
data class TimeInsightDrillDown(
    val scope: TimeInsightScope,
    val sessionIds: List<String>,
    val manualTimeIds: List<String>,
)

data class TimeInsightDay(val date: String, val totals: WorkTimeTotals, val drillDown: TimeInsightDrillDown)

/** A null ID means unassigned. A non-null missing ID stays distinct from that bucket. */
data class TimeInsightBucket(
    val id: String?,
    val label: String,
    val archived: Boolean,
    val missing: Boolean,
    val totals: WorkTimeTotals,
    val drillDown: TimeInsightDrillDown,
)

data class TimeInsights(
    val scope: TimeInsightScope,
    val totals: WorkTimeTotals,
    val drillDown: TimeInsightDrillDown,
    val days: List<TimeInsightDay>,
    val projects: List<TimeInsightBucket>,
    val workItems: List<TimeInsightBucket>,
    val workTypes: List<TimeInsightBucket>,
)

private class TimeInsightAccumulator {
    var timerMs = 0L
    var exactSeconds = 0L
    var estimatedSeconds = 0L
    val sessions = mutableSetOf<String>()
    val manual = mutableSetOf<String>()

    fun add(timer: Long, exact: Long, estimate: Long, sessionId: String?, manualId: String?) {
        timerMs += timer
        exactSeconds += exact
        estimatedSeconds += estimate
        sessionId?.let(sessions::add)
        manualId?.let(manual::add)
    }
    fun totals() = WorkTimeTotals(timerMs, exactSeconds, estimatedSeconds)
    fun drillDown(scope: TimeInsightScope) = TimeInsightDrillDown(scope, sessions.sorted(), manual.sorted())
}

/**
 * Source-correct time only: activity durations, session knownActiveMs and links are not added.
 * Days are sparse: an absent day means no recorded time, never evidence of no work.
 * Measured spans are split at local calendar boundaries, so DST days need not be 24 hours.
 * Work is proportional to input rows plus measured date crossings, not rows × range days.
 */
fun JournalData.timeInsights(
    scope: TimeInsightScope,
    nowMono: Long = monotonicTime(),
    currentBoot: String = bootIdentity(),
): TimeInsights {
    require(validDate(scope.from) && validDate(scope.to) && scope.from <= scope.to) { "Choose a valid date range." }
    val lower = dayBounds(scope.from).first
    val total = TimeInsightAccumulator()
    val days = mutableMapOf<String, TimeInsightAccumulator>()
    val byProject = mutableMapOf<String?, TimeInsightAccumulator>()
    val byItem = mutableMapOf<String?, TimeInsightAccumulator>()
    val byType = mutableMapOf<String?, TimeInsightAccumulator>()
    fun matches(project: String?, item: String?, type: String?) =
        projectMatches(scope.project, project) && projectMatches(scope.workItem, item) &&
            projectMatches(if (scope.workType == "UNLABELLED") "UNASSIGNED" else scope.workType, type)
    fun add(date: String, project: String?, item: String?, type: String?, timer: Long = 0, exact: Long = 0,
            estimate: Long = 0, sessionId: String? = null, manualId: String? = null) {
        for (accumulator in listOf(total, days.getOrPut(date, ::TimeInsightAccumulator),
            byProject.getOrPut(project, ::TimeInsightAccumulator), byItem.getOrPut(item, ::TimeInsightAccumulator),
            byType.getOrPut(type, ::TimeInsightAccumulator))) {
            accumulator.add(timer, exact, estimate, sessionId, manualId)
        }
    }

    val intervalsBySession = intervals.groupBy { it.sessionId }
    val reviews = sessionReviews.groupBy { it.sessionId }.mapValues { (_, rows) -> rows.maxBy { it.sequence } }
    for (session in sessions) {
        if (!matches(session.projectId, session.workItemId, session.workTypeId)) continue
        for (interval in reviewedIntervals(session, intervalsBySession[session.id].orEmpty(), reviews[session.id])) {
            // Reuse the authoritative clock/boot/range calculation rather than session summary values.
            val duration = sessionTimeInRange(listOf(interval), scope.from, scope.to, currentBoot, nowMono)
            if (duration <= 0) continue
            var cursor = maxOf(interval.startedWall, lower)
            val end = cursor + duration
            while (cursor < end) {
                val date = localDate(cursor)
                val next = minOf(end, dayBounds(date).second)
                check(next > cursor) { "Invalid local date boundary." }
                add(date, session.projectId, session.workItemId, session.workTypeId, timer = next - cursor, sessionId = session.id)
                cursor = next
            }
        }
    }
    for (manual in manualTimes) {
        if (manual.deleted || manual.workDate !in scope.from..scope.to || manual.durationSeconds <= 0 ||
            !matches(manual.projectId, manual.workItemId, manual.workTypeId)) continue
        when (manual.source) {
            "MANUAL_EXACT" -> add(manual.workDate, manual.projectId, manual.workItemId, manual.workTypeId, exact = manual.durationSeconds, manualId = manual.id)
            "USER_ESTIMATE" -> add(manual.workDate, manual.projectId, manual.workItemId, manual.workTypeId, estimate = manual.durationSeconds, manualId = manual.id)
        }
    }

    val projectRows = projects.associateBy { it.id }
    val itemRows = workItems.associateBy { it.id }
    val typeRows = types.associateBy { it.id }
    return TimeInsights(scope, total.totals(), total.drillDown(scope),
        days.entries.sortedBy { it.key }.map { (date, sum) -> TimeInsightDay(date, sum.totals(), sum.drillDown(scope.copy(from = date, to = date))) },
        byProject.keys.sortedWith(compareBy { it ?: "" }).map { id ->
            val row = projectRows[id]; val sum = byProject.getValue(id)
            TimeInsightBucket(id, row?.name ?: if (id == null) "Unassigned" else "Missing project", row?.status == "ARCHIVED", id != null && row == null,
                sum.totals(), sum.drillDown(scope.copy(project = id ?: "UNASSIGNED")))
        },
        byItem.keys.sortedWith(compareBy { it ?: "" }).map { id ->
            val row = itemRows[id]; val sum = byItem.getValue(id)
            TimeInsightBucket(id, row?.title ?: if (id == null) "No work item" else "Missing work item", row?.archived == true, id != null && row == null,
                sum.totals(), sum.drillDown(scope.copy(workItem = id ?: "UNASSIGNED")))
        },
        byType.keys.sortedWith(compareBy { it ?: "" }).map { id ->
            val row = typeRows[id]; val sum = byType.getValue(id)
            TimeInsightBucket(id, row?.name ?: if (id == null) "Unlabelled" else "Missing work type", row?.archived == true, id != null && row == null,
                sum.totals(), sum.drillDown(scope.copy(workType = id ?: "UNLABELLED")))
        })
}
