package com.worklog.shared

import kotlinx.serialization.encodeToString

/** Keep only source-supported suggestions. The strict validator remains the final gate. */
fun reviewableExtraction(text: String, revision: RevisionRow, projectIds: Set<String>): ExtractionResult {
    require(text.length <= 100_000) { "Model response is too large." }
    val decoded = worklogJson.decodeFromString<ExtractionResult>(text)
    require(decoded.schemaVersion == 1 && decoded.sourceRevisionId == revision.id)
    require(decoded.activities.size <= 10 && decoded.activities.map { it.candidateIndex }.distinct().size == decoded.activities.size)
    val allowedFields = setOf("title", "category", "workStatus", "workPerformed", "outputs", "outcome", "outcomeKind", "impact", "evidence", "decisions", "blockers", "nextSteps", "projectCandidateIds", "dateMention", "durationMention", "tags")
    val clean = decoded.activities.mapNotNull { original ->
        // Structural errors still fail the entire run. Only unsupported source claims become unknown.
        require(original.candidateIndex in 0..9 && original.projectCandidateIds.size <= 3 && original.projectCandidateIds.distinct().size == original.projectCandidateIds.size && original.projectCandidateIds.all { it in projectIds })
        require(original.title == null || original.title.length in 1..120)
        require(original.category == null || original.category in categories)
        require(original.workStatus in listOf("UNKNOWN", "COMPLETED", "PLANNED", "ONGOING"))
        require(original.outcomeKind in listOf("UNKNOWN", "OBSERVED", "REPORTED", "HYPOTHESIS"))
        require(original.tags.size <= 12 && original.tags.distinct().size == original.tags.size && original.tags.all { it.length in 1..64 })
        require(original.uncertainties.size <= 8 && original.uncertainties.all { it.length in 1..500 })
        require(original.grounding.size <= 40 && original.grounding.all { it.field in allowedFields && it.quote.length in 1..1000 })
        listOf(original.workPerformed, original.outputs, original.outcome, original.impact, original.evidence, original.decisions, original.blockers, original.nextSteps).filterNotNull().forEach { require(it.length in 1..4000) }
        original.dateMention?.let { require(it.quote.length in 1..500) }
        original.durationMention?.let { require(it.quote.length in 1..500 && it.qualifier in listOf("EXACT", "APPROXIMATE", "UNCERTAIN")) }
        val quotes = original.grounding.mapNotNull { g ->
            val at = revision.text.indexOf(g.quote, ignoreCase = true)
            if (at < 0) null else g.copy(quote = revision.text.substring(at, at + g.quote.length))
        }.toMutableList()
        // Literal extracts have deterministic provenance even when a small model forgets a duplicate quotation.
        mapOf("title" to original.title, "workPerformed" to original.workPerformed, "outputs" to original.outputs, "outcome" to original.outcome, "impact" to original.impact, "evidence" to original.evidence, "decisions" to original.decisions, "blockers" to original.blockers, "nextSteps" to original.nextSteps).forEach { (field, value) ->
            if (!value.isNullOrBlank() && value.length <= 1000) {
                val at = revision.text.indexOf(value, ignoreCase = true)
                if (at >= 0 && quotes.size < 40 && quotes.none { it.field == field }) quotes.add(Grounding(field, revision.text.substring(at, at + value.length)))
            }
        }
        val removed = mutableListOf<String>()
        fun field(name: String, value: String?): String? = if (value == null || quotes.any { it.field == name }) value else { removed.add(name); null }
        fun enum(name: String, value: String): String = if (value == "UNKNOWN" || quotes.any { it.field == name }) value else { removed.add(name); "UNKNOWN" }
        val candidate = original.copy(
            title = field("title", original.title), category = field("category", original.category),
            workStatus = enum("workStatus", original.workStatus), workPerformed = field("workPerformed", original.workPerformed),
            outputs = field("outputs", original.outputs), outcome = field("outcome", original.outcome), outcomeKind = enum("outcomeKind", original.outcomeKind),
            impact = field("impact", original.impact), evidence = field("evidence", original.evidence), decisions = field("decisions", original.decisions),
            blockers = field("blockers", original.blockers), nextSteps = field("nextSteps", original.nextSteps),
            projectCandidateIds = if (original.projectCandidateIds.isEmpty() || quotes.any { it.field == "projectCandidateIds" }) original.projectCandidateIds else { removed.add("project"); emptyList() },
            tags = if (original.tags.isEmpty() || quotes.any { it.field == "tags" }) original.tags else { removed.add("tags"); emptyList() },
            dateMention = original.dateMention?.takeIf { revision.text.contains(it.quote) } ?: run { if (original.dateMention != null) removed.add("date"); null },
            durationMention = original.durationMention?.takeIf { revision.text.contains(it.quote) && hasDurationLanguage(it.quote) } ?: run { if (original.durationMention != null) removed.add("duration"); null },
            grounding = quotes,
        )
        if (listOf(candidate.workPerformed, candidate.outputs, candidate.outcome, candidate.decisions, candidate.blockers, candidate.nextSteps).all { it == null }) null
        else candidate.copy(uncertainties = (if (removed.isNotEmpty()) listOf("Left unsupported suggestions empty: ${removed.distinct().joinToString { extractionFieldLabel(it) }}. Check the remaining fields against your original note.") else emptyList()) + original.uncertainties.take(if (removed.isNotEmpty()) 7 else 8))
    }
    return validateExtraction(worklogJson.encodeToString(decoded.copy(activities = clean)), revision, projectIds)
}

fun extractionFieldLabel(field: String): String = when (field) {
    "workPerformed" -> "work performed"; "workStatus" -> "work status"; "outcomeKind" -> "outcome basis"
    "projectCandidateIds" -> "project"; "dateMention" -> "date"; "durationMention" -> "duration"; "nextSteps" -> "next steps"
    else -> field
}
