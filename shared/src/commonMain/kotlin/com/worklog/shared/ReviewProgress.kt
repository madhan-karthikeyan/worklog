package com.worklog.shared

import androidx.room.*
import kotlinx.serialization.Serializable

@Entity(tableName = "review_decisions", primaryKeys = ["runId", "candidateIndex"], foreignKeys = [
    ForeignKey(entity = ExtractionRow::class, parentColumns = ["id"], childColumns = ["runId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(entity = RevisionRow::class, parentColumns = ["id"], childColumns = ["revisionId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(entity = ActivityRow::class, parentColumns = ["id"], childColumns = ["activityId"], onDelete = ForeignKey.SET_NULL),
], indices = [Index("revisionId"), Index("activityId")])
@Serializable data class ReviewDecisionRow(
    val runId: String, val candidateIndex: Int, val revisionId: String, val sourceHash: String,
    val decision: String, val activityId: String?, val createdAt: Long,
)

data class ReviewCandidateProgress(val candidateIndex: Int, val decision: String?, val activityId: String?, val legacy: Boolean)
data class ExtractionReviewProgress(val runId: String, val revisionId: String, val current: Boolean, val candidates: List<ReviewCandidateProgress>) {
    val saved: Int get() = candidates.count { it.decision == "SAVED" }
    val skipped: Int get() = candidates.count { it.decision == "SKIPPED" }
    val remaining: Int get() = candidates.count { it.decision == null }
    val removedSaved: Int get() = candidates.count { it.decision == "SAVED" && it.activityId == null }
    val nextCandidateIndex: Int? get() = candidates.firstOrNull { it.decision == null }?.candidateIndex
    val complete: Boolean get() = remaining == 0
}

internal fun reviewCandidates(run: ExtractionRow): List<Candidate> {
    val result = decodeExtraction(requireNotNull(run.json) { "This run has no suggestions to review." })
    require(result.schemaVersion == 1 && result.sourceRevisionId == run.revisionId) { "This proposal refers to a different note." }
    require(result.activities.size <= 10 && result.activities.map { it.candidateIndex }.distinct().size == result.activities.size && result.activities.all { it.candidateIndex in 0..9 }) { "This proposal has invalid candidate indices." }
    return result.activities
}

internal fun validateReviewDecision(row: ReviewDecisionRow, run: ExtractionRow, revision: RevisionRow, activities: List<ActivityRow>) {
    require(row.revisionId == revision.id && run.revisionId == revision.id && row.runId == run.id && row.sourceHash == run.sourceHash && row.sourceHash == revision.hash && revision.hash == sha256(revision.text)) { "The review decision does not match its source note." }
    require(reviewCandidates(run).any { it.candidateIndex == row.candidateIndex }) { "The reviewed suggestion is missing." }
    require(row.decision in listOf("SAVED", "SKIPPED") && (row.decision != "SKIPPED" || row.activityId == null)) { "Invalid review decision." }
    row.activityId?.let { id -> require(activities.any { it.id == id && it.revisionId == revision.id && it.extractionId == run.id && it.details().sourceCandidateIndex == row.candidateIndex }) { "The saved suggestion has an invalid activity link." } }
}

fun JournalData.extractionReviewProgress(runId: String): ExtractionReviewProgress {
    val run = requireNotNull(runs.find { it.id == runId }) { "This organisation run was removed." }
    val revision = requireNotNull(revisions.find { it.id == run.revisionId }) { "The original note revision was removed." }
    val candidates = reviewCandidates(run)
    val decisions = reviewDecisions.filter { it.runId == run.id }
    require(decisions.map { it.candidateIndex }.distinct().size == decisions.size) { "Duplicate review decisions." }
    decisions.forEach { validateReviewDecision(it, run, revision, activities) }
    val byIndex = decisions.associateBy { it.candidateIndex }
    val legacy = activities.filter { it.extractionId == run.id && it.revisionId == revision.id }.sortedBy { it.id }.groupBy { it.details().sourceCandidateIndex }
    val current = notes.any { it.id == revision.noteId && it.currentRevisionId == revision.id } &&
        run.sourceHash == revision.hash && revision.hash == sha256(revision.text) && run.status in listOf("READY", "APPROVED", "REVIEWED")
    return ExtractionReviewProgress(run.id, revision.id, current, candidates.map { candidate ->
        val decision = byIndex[candidate.candidateIndex]
        val activity = legacy[candidate.candidateIndex]?.firstOrNull()
        when {
            decision != null -> ReviewCandidateProgress(candidate.candidateIndex, decision.decision, decision.activityId, false)
            activity != null -> ReviewCandidateProgress(candidate.candidateIndex, "SAVED", activity.id, true)
            else -> ReviewCandidateProgress(candidate.candidateIndex, null, null, false)
        }
    })
}

internal suspend fun Repository.reviewProgressInside(runId: String): ExtractionReviewProgress {
    val run = requireNotNull(dao.run(runId)) { "This organisation run was removed." }
    val revision = requireNotNull(dao.revision(run.revisionId)) { "The original note revision was removed." }
    return JournalData(runs = listOf(run), revisions = listOf(revision), notes = listOfNotNull(dao.note(revision.noteId)),
        activities = dao.activityList(), reviewDecisions = dao.reviewDecisionList()).extractionReviewProgress(runId)
}
suspend fun Repository.extractionReviewProgress(runId: String): ExtractionReviewProgress = transaction { reviewProgressInside(runId) }

suspend fun Repository.skipReviewCandidate(runId: String, candidateIndex: Int): ExtractionReviewProgress = transaction {
    val progress = reviewProgressInside(runId)
    require(progress.current) { "The original note or suggestions changed. Review the newest note first." }
    val candidate = requireNotNull(progress.candidates.find { it.candidateIndex == candidateIndex }) { "This suggestion is not in the saved proposal." }
    require(candidate.decision != "SAVED") { "This suggestion was already saved. Open its activity to edit it." }
    if (candidate.decision == null) {
        val run = requireNotNull(dao.run(runId))
        dao.putReviewDecision(ReviewDecisionRow(run.id, candidateIndex, run.revisionId, run.sourceHash, "SKIPPED", null, wallTime()))
    }
    reviewProgressInside(runId)
}

suspend fun Repository.finishExtractionReview(runId: String): ExtractionReviewProgress = transaction {
    val progress = reviewProgressInside(runId)
    require(progress.current) { "The original note or suggestions changed. Review the newest note first." }
    require(progress.complete) { "Some suggestions still need review. Save or skip them, or return later." }
    val run = requireNotNull(dao.run(runId))
    if (run.status != "REVIEWED") dao.putRun(run.copy(status = "REVIEWED", updatedAt = maxOf(wallTime(), run.updatedAt + 1)))
    progress
}

// Preserve a demonstrable pre-upgrade approval before its last linked activity is removed.
// An invalid legacy proposal is not evidence for inventing a decision and must not block deletion.
internal suspend fun Repository.preserveLegacyReviewDecision(activity: ActivityRow?) {
    val runId = activity?.extractionId ?: return
    val index = activity.details().sourceCandidateIndex ?: return
    if (dao.reviewDecisionList().any { it.runId == runId && it.candidateIndex == index }) return
    val run = dao.run(runId) ?: return
    val revision = dao.revision(activity.revisionId) ?: return
    if (run.revisionId != revision.id || run.sourceHash != revision.hash || revision.hash != sha256(revision.text)) return
    val candidates = try { reviewCandidates(run) } catch (_: IllegalArgumentException) { return }
    if (candidates.none { it.candidateIndex == index }) return
    dao.putReviewDecision(ReviewDecisionRow(run.id, index, revision.id, revision.hash, "SAVED", activity.id, wallTime()))
}
