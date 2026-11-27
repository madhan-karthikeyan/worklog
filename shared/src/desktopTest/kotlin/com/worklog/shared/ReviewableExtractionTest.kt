package com.worklog.shared

import kotlinx.serialization.encodeToString
import org.junit.Test
import org.junit.Assert.*

class ReviewableExtractionTest {
    private val revision = RevisionRow("r", "n", 1, "Could not finish the exercise because the dataset was unavailable.", "hash", 1)
    private fun candidate() = Candidate(0, emptyList(), "SQL practice", null, "UNKNOWN", revision.text, null, "Improved speed by 50%", "UNKNOWN", null, null, null, null, "Finish tomorrow", null, DurationMention("2 hours", "EXACT"), emptyList(), emptyList(), listOf(Grounding("workPerformed", revision.text)))
    @Test fun unquotedTitleOutcomeTimeAndNextStepsStayUnknownWithVisibleReviewWarning() {
        val json = worklogJson.encodeToString(ExtractionResult(1, "r", listOf(candidate())))
        assertThrows(IllegalArgumentException::class.java) { validateExtraction(json, revision, emptySet()) }
        val cleaned = reviewableExtraction(json, revision, emptySet()).activities.single()
        assertEquals(revision.text, cleaned.workPerformed); assertNull(cleaned.title); assertNull(cleaned.outcome); assertNull(cleaned.nextSteps); assertNull(cleaned.durationMention); assertTrue(cleaned.uncertainties.isNotEmpty())
        validateExtraction(worklogJson.encodeToString(ExtractionResult(1, "r", listOf(cleaned))), revision, emptySet())
    }
    @Test fun unsupportedProjectIdsAndMalformedSchemaStillFailRatherThanBeingRepaired() {
        val invalid = candidate().copy(projectCandidateIds = listOf("unknown-project"))
        assertThrows(IllegalArgumentException::class.java) { reviewableExtraction(worklogJson.encodeToString(ExtractionResult(1,"r",listOf(invalid))),revision,emptySet()) }
        assertThrows(IllegalArgumentException::class.java) { reviewableExtraction(worklogJson.encodeToString(ExtractionResult(2,"r",listOf(candidate()))),revision,emptySet()) }
    }
    @Test fun candidateWithNoSupportedActivityFactsIsNotOfferedAsAnAchievement() {
        val c = candidate().copy(workPerformed = null, grounding = emptyList())
        assertTrue(reviewableExtraction(worklogJson.encodeToString(ExtractionResult(1,"r",listOf(c))),revision,emptySet()).activities.isEmpty())
    }
    @Test fun literalNextStepIsRetainedWithoutASecondCopyOfItsSourceQuote() {
        val source = revision.copy(text = "Dataset unavailable. Next: ask the team for the dataset.")
        val c = candidate().copy(title = "Dataset", workPerformed = null, outcome = null, nextSteps = "ask the team for the dataset", durationMention = null, grounding = emptyList())
        val kept = reviewableExtraction(worklogJson.encodeToString(ExtractionResult(1, source.id, listOf(c))), source, emptySet()).activities.single()
        assertEquals(c.nextSteps, kept.nextSteps)
        assertTrue(kept.grounding.any { it.field == "nextSteps" && it.quote == c.nextSteps })
    }
    @Test fun anActivitySentenceCannotBeUsedAsAnUnknownDuration() {
        val source = revision.copy(text = "Practised SQL joins for job interviews.")
        val c = candidate().copy(workPerformed = source.text, outcome = null, nextSteps = null, durationMention = DurationMention(source.text, "UNCERTAIN"), grounding = listOf(Grounding("workPerformed", source.text)))
        val json = worklogJson.encodeToString(ExtractionResult(1, source.id, listOf(c)))
        assertThrows(IllegalArgumentException::class.java) { validateExtraction(json, source, emptySet()) }
        val kept = reviewableExtraction(json, source, emptySet()).activities.single()
        assertNull(kept.durationMention)
        assertTrue(kept.uncertainties.any { it.contains("duration") })
        assertTrue(hasDurationLanguage("around two hours")); assertTrue(hasDurationLanguage("45m"))
        assertFalse(hasDurationLanguage("Practised SQL joins"))
    }
}
