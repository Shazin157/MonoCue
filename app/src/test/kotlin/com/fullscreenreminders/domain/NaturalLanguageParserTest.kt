package com.fullscreenreminders.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class NaturalLanguageParserTest {
    @Test
    fun parsesRelativeMinutesWithoutTags() {
        val now = 1_796_540_000_000L
        val draft = NaturalLanguageParser.parse("Drink water in 30m", now, "UTC")
        assertEquals("Drink water", draft.title)
        assertEquals(now + 30 * 60_000L, draft.dueAtEpochMs)
        assertNull(draft.urgency)
        assertNull(draft.strictDismiss)
    }

    @Test
    fun parsesEveryWeekdayAtTime() {
        val now = ZonedDateTime.of(2026, 12, 6, 8, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val draft = NaturalLanguageParser.parse("Team standup every weekday at 9:30am", now, "UTC")
        assertEquals("Team standup", draft.title)
        assertEquals(RecurrenceRule.Weekly(1, listOf(1, 2, 3, 4, 5)), draft.recurrence)
        assertNotNull(draft.dueAtEpochMs)
    }

    @Test
    fun parsesTomorrowAfternoon() {
        val now = ZonedDateTime.of(2026, 12, 6, 10, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val draft = NaturalLanguageParser.parse("Call Alex tomorrow 4:15pm", now, "UTC")
        assertEquals("Call Alex", draft.title)
        val expected = ZonedDateTime.of(2026, 12, 7, 16, 15, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(expected, draft.dueAtEpochMs)
    }

    @Test
    fun parsesEveryIntervalMinutes() {
        val now = ZonedDateTime.of(2026, 12, 6, 10, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val draft = NaturalLanguageParser.parse("Stretch break every 45m", now, "UTC")
        assertEquals("Stretch break", draft.title)
        assertEquals(RecurrenceRule.IntervalMinutes(45), draft.recurrence)
        assertTrue((draft.dueAtEpochMs ?: 0L) > now)
    }
}
