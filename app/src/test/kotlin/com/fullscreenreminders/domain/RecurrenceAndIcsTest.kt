package com.fullscreenreminders.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

class RecurrenceAndIcsTest {
    @Test
    fun weeklyWeekdaysSkipsWeekend() {
        val friday = ZonedDateTime.of(2026, 12, 4, 9, 30, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val next = RecurrenceEngine.nextOccurrenceEpochMs(
            anchorEpochMs = friday,
            afterEpochMs = friday,
            timezone = "UTC",
            rule = RecurrenceRule.Weekly(1, listOf(1, 2, 3, 4, 5)),
        )
        val nextDate = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(next!!), ZoneOffset.UTC).toLocalDate()
        assertEquals(LocalDate.of(2026, 12, 7), nextDate)
    }

    @Test
    fun monthlyClampsEndOfMonth() {
        val jan31 = ZonedDateTime.of(2026, 1, 31, 10, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val next = RecurrenceEngine.nextOccurrenceEpochMs(
            anchorEpochMs = jan31,
            afterEpochMs = jan31,
            timezone = "UTC",
            rule = RecurrenceRule.Monthly(1, 31),
        )
        val nextDate = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(next!!), ZoneOffset.UTC).toLocalDate()
        assertEquals(LocalDate.of(2026, 2, 28), nextDate)
    }

    @Test
    fun oneTimeReminderCompletesOnDismiss() {
        val now = 1_796_540_000_000L
        val r = Reminder(
            id = "1",
            title = "Pay bill",
            dueAtEpochMs = now,
            timezone = "UTC",
            recurrence = RecurrenceRule.None,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        val dismissed = RecurrenceEngine.applyDismiss(r, now + 1000L)
        assertEquals(ReminderStatus.COMPLETED, dismissed.status)
        assertNull(dismissed.effectiveTriggerEpochMs())
    }

    @Test
    fun parsesFoldedIcsWithRRule() {
        val ics = "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nBEGIN:VEVENT\r\nUID:evt-123\r\nSUMMARY:Weekly Planning\r\n  Meeting\r\nDESCRIPTION:Line 1\\nLine 2\r\nDTSTART;TZID=UTC:20261207T093000\r\nRRULE:FREQ=WEEKLY;BYDAY=MO\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n"
        val events = IcsParser.parseEvents(ics, "UTC")
        assertEquals(1, events.size)
        assertEquals("evt-123", events[0].uid)
        assertEquals("Weekly Planning Meeting", events[0].summary)
        assertEquals("Line 1\nLine 2", events[0].description)
        assertEquals(RecurrenceRule.RRule("FREQ=WEEKLY;BYDAY=MO"), events[0].recurrence)
    }
}
