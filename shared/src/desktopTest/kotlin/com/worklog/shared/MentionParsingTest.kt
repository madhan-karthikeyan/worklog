package com.worklog.shared
import org.junit.Test
import org.junit.Assert.*
class MentionParsingTest {
    @Test fun explicitAmountsConvertWithoutModelArithmetic() {
        assertEquals(120L,durationMinutes(DurationMention("around two hours","APPROXIMATE")))
        assertEquals(90L,durationMinutes(DurationMention("1.5 hours","EXACT")))
        assertEquals(75L,durationMinutes(DurationMention("one hour and 15 minutes","EXACT")))
        assertEquals(25L,durationMinutes(DurationMention("25 mins","EXACT")))
    }
    @Test fun ambiguousQuantitiesRemainUnknown() {
        for (quote in listOf("1-2 hours","less than two hours","two hours or three hours","two hours yesterday and one hour today","some time","0 minutes","0.1 minutes")) assertNull(quote,durationMinutes(DurationMention(quote,"EXACT")))
        assertNull(durationMinutes(DurationMention("two hours","UNCERTAIN")));assertNull(durationMinutes(null))
    }
    @Test fun datesResolveOnlyFromExplicitSupportedMentions() {
        assertEquals("2026-11-25",mentionedDate(Mention("yesterday"),"2026-11-26"));assertEquals("2026-11-02",mentionedDate(Mention("2026-11-02"),"2026-11-26"));assertNull(mentionedDate(Mention("Monday"),"2026-11-26"));assertNull(mentionedDate(null,"2026-11-26"))
    }
}
