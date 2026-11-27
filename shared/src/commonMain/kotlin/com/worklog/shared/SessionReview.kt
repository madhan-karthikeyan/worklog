package com.worklog.shared

import androidx.room.*
import kotlinx.serialization.Serializable

// Append-only review state: original measured intervals are never rewritten by a correction.
@Entity(tableName = "session_reviews", foreignKeys = [ForeignKey(entity = SessionRow::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)], indices = [Index(value = ["sessionId", "sequence"], unique = true)])
@Serializable data class SessionReviewRow(@PrimaryKey val id: String, val sessionId: String, val sequence: Int, val summary: String, val cutoffAt: Long?, val excluded: Boolean, val reason: String, val createdAt: Long)

fun List<SessionReviewRow>.latestReview(sessionId: String) = filter { it.sessionId == sessionId }.maxByOrNull { it.sequence }

internal fun validateSessionReview(review: SessionReviewRow, session: SessionRow) {
    require(review.sessionId == session.id && review.sequence > 0 && session.state == "ENDED") { "Stop this session before reviewing it." }
    require(review.summary.length <= 4_000) { "Keep the session summary within 4,000 characters." }
    require(review.cutoffAt == null || session.endedAt?.let { review.cutoffAt in session.startedAt..it } == true) { "Choose an end time within the recorded session." }
    require(review.reason in listOf("SUMMARY", "END_CORRECTION", "EXCLUDE", "RESTORE")) { "Invalid session review." }
}

// Cap each measured span at a user-chosen wall-time boundary. Gaps are never filled in.
fun reviewedIntervals(session: SessionRow, intervals: List<SessionIntervalRow>, review: SessionReviewRow?): List<SessionIntervalRow> {
    if (review?.excluded == true) return emptyList()
    return intervals.filter { it.sessionId == session.id }.map { i ->
        val safe = if (i.endedMono == null && session.state != "ACTIVE") i.copy(interrupted = true) else i
        val cutoff = review?.cutoffAt ?: return@map safe
        val measured = ((safe.endedMono ?: safe.checkpointMono) - safe.startedMono).coerceAtLeast(0)
        val kept = minOf(measured, (cutoff - safe.startedWall).coerceAtLeast(0))
        safe.copy(endedMono = safe.startedMono + kept, endedWall = safe.startedWall + kept, checkpointMono = safe.startedMono + kept)
    }
}

suspend fun Repository.reviewSession(id: String, expectedSequence: Int, summary: String, cutoffAt: Long?, excluded: Boolean): SessionReviewRow? = transaction {
    saveSessionReviewInside(id, expectedSequence, summary, cutoffAt, excluded)
}
internal suspend fun Repository.saveSessionReviewInside(id: String, expectedSequence: Int, summary: String, cutoffAt: Long?, excluded: Boolean): SessionReviewRow? {
    val session = requireNotNull(dao.session(id)) { "This session no longer exists." }
    require(session.state == "ENDED") { "Stop this session before reviewing it." }
    val old = dao.sessionReviewList().latestReview(id)
    require((old?.sequence ?: 0) == expectedSequence) { "This session review changed. Close and reopen it before saving." }
    require(cutoffAt == null || cutoffAt <= wallTime()) { "The end time cannot be in the future." }
    if (cutoffAt != null) {
        // A wall-clock jump makes a clock-time trim ambiguous; never guess how to allocate it.
        require(dao.intervals().filter { it.sessionId == id }.all { i ->
            i.startedWall >= session.startedAt && i.startedWall + ((i.endedMono ?: i.checkpointMono) - i.startedMono).coerceAtLeast(0) <= (session.endedAt ?: 0) + 1_000
        }) { "The clock changed during this session. Keep the recorded time, or exclude this timer and add a manual duration instead." }
    }
    val reason = when { excluded != (old?.excluded ?: false) -> if (excluded) "EXCLUDE" else "RESTORE"; cutoffAt != old?.cutoffAt -> if (cutoffAt == null) "RESTORE" else "END_CORRECTION"; else -> "SUMMARY" }
    val row = SessionReviewRow(newId(), id, (old?.sequence ?: 0) + 1, summary.trim(), cutoffAt, excluded, reason, maxOf(wallTime(), (old?.createdAt ?: 0) + 1))
    validateSessionReview(row, session)
    if (row.summary == old?.summary.orEmpty() && cutoffAt == old?.cutoffAt && excluded == (old?.excluded ?: false)) return old
    dao.putSessionReview(row)
    return row
}

suspend fun Repository.finishRecoveredSession(id: String, expectedRevision: Long, cutoffAt: Long? = null, excluded: Boolean = false) = transaction {
    val session = requireNotNull(dao.currentSession()) { "This session already ended." }
    require(session.id == id && session.revision == expectedRevision) { "This session changed. Refresh before recovering it." }
    require(session.recoveryRequired || session.state == "INTERRUPTED") { "This session no longer needs recovery." }
    changeSessionInside(id, "end", expectedRevision)
    saveSessionReviewInside(id, 0, "", cutoffAt, excluded)
}.also { platform.sessionChanged() }
