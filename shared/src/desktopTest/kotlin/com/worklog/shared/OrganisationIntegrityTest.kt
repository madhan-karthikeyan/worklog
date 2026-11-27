package com.worklog.shared

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class OrganisationIntegrityTest {
    private fun organise(note: String, vararg facts: Pair<String, String>, title: String? = null, project: String? = null): Candidate {
        val revision = RevisionRow("source-revision", "note", 1, note, sha256(note), 1)
        val output = buildJsonObject {
            put("title", title?.let(::JsonPrimitive) ?: JsonNull)
            put("type", JsonNull); put("tags", JsonArray(emptyList()))
            put("project", project?.let(::JsonPrimitive) ?: JsonNull)
            put("facts", buildJsonArray { facts.forEach { (kind, quote) -> add(buildJsonObject { put("kind", kind); put("quote", quote) }) } })
        }.toString()
        return validateOrganisation(output, revision, setOf("project-a", "project-b")).activities.single().also { candidate ->
            assertTrue(candidate.grounding.all { note.contains(it.quote) })
            assertNotEquals("COMPLETED", candidate.workStatus)
            assertNull(candidate.impact)
        }
    }

    @Test fun deniedTimeAndCompletionCannotBeRecoveredFromPositiveSubstrings() {
        val note = "I did not spend two hours debugging; it took 20 minutes. I could not complete the dashboard."
        val candidate = organise(note,
            "work" to "complete the dashboard", "time" to "two hours", title = "complete the dashboard")
        assertEquals("I could not complete the dashboard", candidate.workPerformed)
        assertEquals("I could not complete the dashboard", candidate.title)
        assertNull(candidate.durationMention)
        assertTrue(candidate.uncertainties.any { "duration" in it })
    }

    @Test fun broadDeniedOrFutureTimeQuotesCannotHideTheirOwnQualifiers() {
        for (note in listOf(
            "I did not spend two hours debugging.",
            "Two hours were not spent debugging.",
            "Tomorrow I will spend two hours debugging.",
            "I would spend two hours debugging if the issue returned.",
        )) {
            val candidate = organise(note, "work" to "debugging", "time" to note.removeSuffix("."))
            assertNull(note, candidate.durationMention)
        }
    }

    @Test fun broadActualTimeQuoteRemainsUsefulAndRetainsSourceContext() {
        val note = "I spent two hours debugging the parser."
        val candidate = organise(note, "work" to "debugging the parser", "time" to note.removeSuffix("."))
        assertEquals(120L, durationMinutes(candidate.durationMention))
        assertEquals("EXACT", candidate.durationMention!!.qualifier)
        assertEquals(note.removeSuffix("."), candidate.grounding.single { it.field == "durationMention" }.quote)
    }

    @Test fun validActualTimeSurvivesAlongsideARejectedDeniedTimeFact() {
        val candidate = organise("I did not spend two hours debugging; it took 20 minutes.",
            "work" to "debugging", "time" to "two hours", "time" to "20 minutes")
        assertEquals(20L, durationMinutes(candidate.durationMention))
        assertEquals("EXACT", candidate.durationMention!!.qualifier)
        assertEquals("it took 20 minutes", candidate.grounding.single { it.field == "durationMention" }.quote)
    }

    @Test fun repeatedQuantityUsesActualOccurrenceRatherThanEarlierFutureOccurrence() {
        val candidate = organise("Tomorrow I will spend two hours writing docs. Today I spent two hours debugging the parser.",
            "work" to "debugging the parser", "time" to "two hours")
        assertEquals(120L, durationMinutes(candidate.durationMention))
        assertEquals("Today I spent two hours debugging the parser", candidate.grounding.single { it.field == "durationMention" }.quote)
    }

    @Test fun repeatedQuantityUsesActualOccurrenceRatherThanEarlierDeniedOccurrence() {
        val candidate = organise("I did not spend two hours writing docs; I spent two hours debugging the parser.",
            "work" to "debugging the parser", "time" to "two hours")
        assertEquals(120L, durationMinutes(candidate.durationMention))
        assertEquals("I spent two hours debugging the parser", candidate.grounding.single { it.field == "durationMention" }.quote)
    }

    @Test fun omittingPlanningPrefixCannotTurnFutureWorkIntoActualWork() {
        val candidate = organise("Tomorrow I plan to spend two hours developing the dashboard.",
            "work" to "developing the dashboard", "time" to "two hours")
        assertEquals("PLANNED", candidate.workStatus)
        assertEquals("Tomorrow I plan to spend two hours developing the dashboard", candidate.workPerformed)
        assertNull(candidate.durationMention)
    }

    @Test fun omittedUncertaintyIsPreservedInOutcomeAndItsEvidence() {
        val candidate = organise("Tested the change. I suspect the change may reduce errors.",
            "work" to "Tested the change", "outcome" to "reduce errors")
        assertEquals("I suspect the change may reduce errors", candidate.outcome)
        assertEquals("HYPOTHESIS", candidate.outcomeKind)
        assertEquals(candidate.outcome, candidate.grounding.single { it.field == "outcome" }.quote)
    }

    @Test fun omittedNegationStaysInReportedNegativeResult() {
        val candidate = organise("Tested the change. The change did not reduce errors.",
            "work" to "Tested the change", "outcome" to "reduce errors")
        assertEquals("The change did not reduce errors", candidate.outcome)
        assertEquals("REPORTED", candidate.outcomeKind)
    }

    @Test fun futureBenefitIsAHypothesisWhileActualReportedResultsStayUseful() {
        val future = organise("Built the cache. The cache will reduce repeated calls.",
            "work" to "Built the cache", "outcome" to "reduce repeated calls")
        assertEquals("HYPOTHESIS", future.outcomeKind)
        assertEquals("The cache will reduce repeated calls", future.outcome)
        val actual = organise("Built the cache. Repeated calls dropped from 12 to 3 in the test.",
            "work" to "Built the cache", "outcome" to "Repeated calls dropped from 12 to 3 in the test")
        assertEquals("REPORTED", actual.outcomeKind)
        assertEquals("Repeated calls dropped from 12 to 3 in the test", actual.outcome)
        assertNull(actual.durationMention)
    }

    @Test fun exactCompoundAndApproximateDurationsRemainAvailable() {
        val exact = organise("Spent one hour 30 minutes debugging the parser.",
            "work" to "debugging the parser", "time" to "one hour 30 minutes")
        assertEquals(90L, durationMinutes(exact.durationMention))
        assertEquals("EXACT", exact.durationMention!!.qualifier)
        val approximate = organise("Spent approx. two hours researching the parser.",
            "work" to "researching the parser", "time" to "two hours")
        assertEquals("approx. two hours", approximate.durationMention!!.quote)
        assertEquals("APPROXIMATE", approximate.durationMention!!.qualifier)
        assertEquals(120L, durationMinutes(approximate.durationMention))
    }

    @Test fun omittingRangeOrBoundCannotProduceAnExactDuration() {
        for ((note, quote) in listOf(
            "Spent between one and two hours debugging." to "two hours",
            "Spent 1–2 hours debugging." to "2 hours",
            "Spent one hour or two hours debugging." to "two hours",
            "Spent at most two hours debugging." to "two hours",
        )) {
            val candidate = organise(note, "work" to "debugging", "time" to quote)
            assertEquals(note, "UNCERTAIN", candidate.durationMention!!.qualifier)
            assertNull(note, durationMinutes(candidate.durationMention))
        }
    }

    @Test fun multipleActualDurationsAreNotSilentlyChosenOrSummed() {
        val candidate = organise("Spent 20 minutes debugging. Spent 30 minutes testing.",
            "work" to "debugging", "work" to "testing", "time" to "20 minutes", "time" to "30 minutes")
        assertNull(candidate.durationMention)
        assertTrue(candidate.uncertainties.any { "multiple possible durations" in it })
    }

    @Test fun uncertaintyAboutResearchSubjectDoesNotEraseExplicitTimeSpent() {
        val candidate = organise("Spent two hours researching why the change might fail.",
            "work" to "researching why the change might fail", "time" to "two hours")
        assertEquals(120L, durationMinutes(candidate.durationMention))
        assertEquals("EXACT", candidate.durationMention!!.qualifier)
    }

    @Test fun ambiguousProjectRemainsAnUnverifiedCandidateForReview() {
        val candidate = organise("Compared Project A and Project B approaches while debugging.",
            "work" to "debugging", project = "project-a")
        assertEquals(listOf("project-a"), candidate.projectCandidateIds)
        assertTrue(candidate.uncertainties.any { "Confirm the suggested project" in it && "not been independently verified" in it })
        // This contract returns review data only; ActivityData has no project relationship.
        assertEquals("debugging", candidate.toData().workPerformed)
    }

    @Test fun highlyRepeatedQuantityIsLeftForReviewInsteadOfSelectingAnArbitraryOccurrence() {
        val candidate = organise("Investigated the parser. " + "Spent two hours debugging. ".repeat(40),
            "work" to "Investigated the parser", "time" to "two hours")
        assertNull(candidate.durationMention)
        assertTrue(candidate.uncertainties.any { "duration" in it })
    }
    @Test fun recordedModelWorkOnlyResponseRetainsExplicitApproximateTime() {
        val note = "Spent roughly 45 minutes debugging missing CSV headers."
        val revision = RevisionRow("recorded-source", "note", 1, note, sha256(note), 1)
        // Actual synthetic model output from artifacts/ai-boundaries-0.8-synthetic.txt.
        val output = """{
          "title":"missing CSV headers","type":"Debug","tags":[],"project":null,
          "facts":[{"kind":"work","quote":"Spent roughly 45 minutes debugging missing CSV headers"}]
        }"""
        val candidate = validateOrganisation(output, revision, emptySet()).activities.single()
        assertEquals("Debug", candidate.category)
        assertEquals("roughly 45 minutes", candidate.durationMention!!.quote)
        assertEquals("APPROXIMATE", candidate.durationMention!!.qualifier)
        assertEquals(45L, durationMinutes(candidate.durationMention))
        assertEquals(note.removeSuffix("."), candidate.grounding.single { it.field == "durationMention" }.quote)
    }

    @Test fun missingTimeFactCanRetainOnlyClearlyElapsedWorkTime() {
        for ((note, minutes) in listOf(
            "Debugging the parser took 20 minutes." to 20L,
            "Worked for 30 minutes on the parser." to 30L,
            "Logged 15 minutes debugging the parser." to 15L,
        )) {
            val candidate = organise(note, "work" to note.removeSuffix("."))
            assertEquals(note, minutes, durationMinutes(candidate.durationMention))
            assertEquals("EXACT", candidate.durationMention!!.qualifier)
        }
        val bounded = organise("Spent at most 45 minutes debugging.", "work" to "Spent at most 45 minutes debugging")
        assertEquals("UNCERTAIN", bounded.durationMention!!.qualifier)
        assertNull(durationMinutes(bounded.durationMention))
    }

    @Test fun missingTimeFactDoesNotPromotePlansDenialsOrReferenceDurations() {
        for (note in listOf(
            "I did not spend 45 minutes debugging.",
            "Tomorrow I will spend 45 minutes debugging.",
            "I would have spent 45 minutes debugging if it failed.",
            "Configured a 45 minute timeout for the parser.",
            "Read notes about a 45 minute workshop.",
            "Budgeted 45 minutes for debugging.",
        )) {
            val candidate = organise(note, "work" to note.removeSuffix("."))
            assertNull(note, candidate.durationMention)
        }
    }

    @Test fun actualWorkTimeDoesNotDependOnAnIndependentFutureBudget() {
        val candidate = organise("Spent 45 minutes debugging; it may take two hours tomorrow.",
            "work" to "Spent 45 minutes debugging", "next" to "it may take two hours tomorrow")
        assertEquals(45L, durationMinutes(candidate.durationMention))
        assertEquals("EXACT", candidate.durationMention!!.qualifier)
        assertEquals("Spent 45 minutes debugging", candidate.grounding.single { it.field == "durationMention" }.quote)
    }

    @Test fun workOnlyFallbackDoesNotChooseAmongMultipleActualTimes() {
        val sameClause = organise("Spent 20 minutes debugging and 30 minutes testing.",
            "work" to "Spent 20 minutes debugging and 30 minutes testing")
        assertNull(sameClause.durationMention)
        assertTrue(sameClause.uncertainties.any { "multiple possible durations" in it })
        val separateClauses = organise("Spent 20 minutes debugging. Logged 30 minutes testing.",
            "work" to "Spent 20 minutes debugging", "work" to "Logged 30 minutes testing")
        assertNull(separateClauses.durationMention)
        assertTrue(separateClauses.uncertainties.any { "multiple possible durations" in it })
    }

    @Test fun workFallbackDoesNotOverrideAnInvalidExplicitTimeFact() {
        val candidate = organise("Spent 45 minutes debugging.",
            "work" to "Spent 45 minutes debugging", "time" to "two hours")
        assertNull(candidate.durationMention)
        assertTrue(candidate.uncertainties.any { "duration" in it })
    }

}
