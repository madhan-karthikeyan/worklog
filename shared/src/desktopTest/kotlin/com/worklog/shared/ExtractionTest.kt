package com.worklog.shared
import org.junit.Test
import org.junit.Assert.*
import kotlinx.serialization.encodeToString

class ExtractionTest {
    private val revision = RevisionRow("ce2858dd-66c4-4b2a-ae79-28d6d4742e68",newId(),1,"Couldn't complete the dashboard because the source dataset was unavailable.","hash",1)
    private fun candidate() = Candidate(0,emptyList(),null,null,"UNKNOWN",null,null,null,"UNKNOWN",null,null,null,"source dataset was unavailable",null,null,null,emptyList(),emptyList(),listOf(Grounding("blockers","source dataset was unavailable")))
    @Test fun groundedSuggestionRemainsUnapprovedData() {
        val result=ExtractionResult(1,revision.id,listOf(candidate()));assertEquals(result,validateExtraction(worklogJson.encodeToString(result),revision,emptySet()))
    }
    @Test fun fabricatedQuotesUnknownProjectsAndExtraKeysAreRejected() {
        for (c in listOf(candidate().copy(grounding=listOf(Grounding("blockers","saved 40%"))),candidate().copy(projectCandidateIds=listOf(newId())),candidate().copy(outcome="Completed dashboard"))) {
            assertThrows(IllegalArgumentException::class.java) { validateExtraction(worklogJson.encodeToString(ExtractionResult(1,revision.id,listOf(c))),revision,emptySet()) }
        }
        assertThrows(IllegalArgumentException::class.java) { validateExtraction("{\"schemaVersion\":1,\"sourceRevisionId\":\"${revision.id}\",\"activities\":[],\"approved\":true}",revision,emptySet()) }
    }
    @Test fun mismatchedRevisionAndDuplicateCandidatesAreRejected() {
        listOf(ExtractionResult(1,newId(),emptyList()),ExtractionResult(1,revision.id,listOf(candidate(),candidate()))).forEach { result -> assertThrows(IllegalArgumentException::class.java) { validateExtraction(worklogJson.encodeToString(result),revision,emptySet()) } }
    }
}
