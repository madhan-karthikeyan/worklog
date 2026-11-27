package com.worklog.shared

import org.junit.Assert.*
import org.junit.Test

class CompactOrganisationTest {
    private fun revision(text: String) = RevisionRow("revision-owned-by-app", "note", 1, text, sha256(text), wallTime())
    @Test fun labelsTagsAndFactsBecomeSourceLinkedSuggestionsWithAppOwnedIdentity() {
        val source = revision("Practised SQL joins for job interviews.")
        val output = """{"title":"SQL joins","type":"Learn","tags":["SQL"],"project":null,"facts":[{"kind":"work","quote":"Practised SQL joins for job interviews"}]}"""
        val result = validateOrganisation(output, source, emptySet())
        assertEquals(source.id, result.sourceRevisionId)
        val c = result.activities.single(); assertEquals("Learn", c.category); assertEquals(listOf("SQL"), c.tags)
        assertNull(c.durationMention); assertNull(c.outcome); assertNull(c.impact); assertEquals("UNKNOWN", c.workStatus)
        assertTrue(c.grounding.all { source.text.contains(it.quote) })
    }
    @Test fun hallucinatedDetailsAndNonTimeQuotesStayEmptyAndVisibleForReview() {
        val source = revision("Fixed the CSV parser crash.")
        val output = """{"title":"CSV parser","type":"Debug","tags":["CSV","Kubernetes"],"project":null,"facts":[{"kind":"work","quote":"Fixed the CSV parser crash"},{"kind":"outcome","quote":"Improved speed by 50%"},{"kind":"time","quote":"Fixed the CSV parser crash"}]}"""
        val c = validateOrganisation(output, source, emptySet()).activities.single()
        assertEquals("Debug", c.category); assertEquals(listOf("CSV"), c.tags)
        assertNull(c.outcome); assertNull(c.durationMention); assertTrue(c.uncertainties.isNotEmpty())
    }
    @Test fun durationSourceIsDerivedFromLiteralTimeLanguageAndPlannedTimeIsExcluded() {
        val source = revision("Spent around two hours researching generation trends.")
        val output = """{"title":null,"type":"Research","tags":[],"project":null,"facts":[{"kind":"work","quote":"researching generation trends"},{"kind":"time","quote":"around two hours"}]}"""
        val c = validateOrganisation(output, source, emptySet()).activities.single()
        assertEquals("APPROXIMATE", c.durationMention!!.qualifier); assertEquals(120L, durationMinutes(c.durationMention))
        val planned = revision("Tomorrow I plan to spend two hours learning Pandas.")
        val wrongKind = """{"title":null,"type":"Learn","tags":[],"project":null,"facts":[{"kind":"work","quote":"Tomorrow I plan to spend two hours learning Pandas"},{"kind":"time","quote":"two hours"}]}"""
        val future = validateOrganisation(wrongKind, planned, emptySet()).activities.single()
        assertEquals("PLANNED", future.workStatus); assertNull(future.durationMention)
    }
    @Test fun customTypesAreAllowedOnlyWhenSuppliedAndProjectsMustBeKnown() {
        val source = revision("Reviewed the build")
        val output = """{"title":null,"type":"Build review","tags":[],"project":"p","facts":[{"kind":"work","quote":"Reviewed the build"}]}"""
        assertThrows(IllegalArgumentException::class.java) { validateOrganisation(output, source, emptySet(), listOf("Build review")) }
        assertThrows(IllegalArgumentException::class.java) { validateOrganisation(output, source, setOf("p")) }
        assertEquals("Build review", validateOrganisation(output, source, setOf("p"), listOf("Build review")).activities.single().category)
    }
    @Test fun unsupportedOnlyResponseContainsNoActivityOrAchievement() {
        val source = revision("Original saved text")
        val output = """{"title":null,"type":null,"tags":[],"project":null,"facts":[{"kind":"work","quote":"Shipped the project"}]}"""
        assertTrue(validateOrganisation(output, source, emptySet()).activities.isEmpty())
    }
    @Test fun plannedTimeDoesNotBecomeActualTimeWhenANoteAlsoContainsCompletedWork() {
        val source = revision("Fixed the parser. Tomorrow I will spend two hours updating docs.")
        val output = """{"title":"parser","type":"Debug","tags":[],"project":null,"facts":[{"kind":"work","quote":"Fixed the parser"},{"kind":"planned","quote":"Tomorrow I will spend two hours updating docs"},{"kind":"time","quote":"two hours"}]}"""
        val c = validateOrganisation(output, source, emptySet()).activities.single()
        assertEquals("Fixed the parser", c.workPerformed)
        assertTrue(c.nextSteps!!.startsWith("Tomorrow")); assertNull(c.durationMention)
    }

    @Test fun droppingAroundFromTheModelQuoteCannotTurnApproximateTimeIntoExactTime() {
        val source = revision("Spent around two hours researching electricity generation trends in India.")
        val output = """{"title":null,"type":"Research","tags":[],"project":null,"facts":[{"kind":"work","quote":"researching electricity generation trends in India"},{"kind":"time","quote":"two hours"}]}"""
        val c = validateOrganisation(output, source, emptySet()).activities.single()
        assertEquals("around two hours", c.durationMention!!.quote)
        assertEquals("APPROXIMATE", c.durationMention!!.qualifier)
    }

}
