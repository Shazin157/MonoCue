package com.fullscreenreminders.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object RecurrenceEngine {
    fun parseZone(tzName: String): ZoneId =
        runCatching { ZoneId.of(tzName) }.getOrElse { ZoneId.systemDefault() }

    fun nextOccurrenceEpochMs(
        anchorEpochMs: Long,
        afterEpochMs: Long,
        timezone: String,
        rule: RecurrenceRule,
    ): Long? {
        return when (rule) {
            RecurrenceRule.None -> null
            is RecurrenceRule.IntervalMinutes -> {
                val mins = rule.minutes.coerceAtLeast(1).toLong()
                val stepMs = mins * 60_000L
                if (anchorEpochMs > afterEpochMs) {
                    anchorEpochMs
                } else {
                    val diff = afterEpochMs - anchorEpochMs
                    val steps = (diff / stepMs) + 1L
                    anchorEpochMs + steps * stepMs
                }
            }
            is RecurrenceRule.Daily -> {
                val step = rule.interval.coerceAtLeast(1).toLong()
                val zone = parseZone(timezone)
                val anchorDt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(anchorEpochMs), zone)
                val afterDt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(afterEpochMs), zone)
                val time = anchorDt.toLocalTime()
                var candidateDate = anchorDt.toLocalDate()
                if (candidateDate.isBefore(afterDt.toLocalDate())) {
                    val daysDiff = ChronoUnit.DAYS.between(candidateDate, afterDt.toLocalDate())
                    val skips = daysDiff / step
                    candidateDate = candidateDate.plusDays(skips * step)
                }
                repeat(2000) {
                    val ms = ZonedDateTime.of(candidateDate, time, zone).toInstant().toEpochMilli()
                    if (ms > afterEpochMs) return ms
                    candidateDate = candidateDate.plusDays(step)
                }
                null
            }
            is RecurrenceRule.Weekly -> {
                val stepWeeks = rule.interval.coerceAtLeast(1).toLong()
                val zone = parseZone(timezone)
                val anchorDt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(anchorEpochMs), zone)
                val afterDt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(afterEpochMs), zone)
                val time = anchorDt.toLocalTime()

                val targetDays = (if (rule.weekdays.isEmpty()) {
                    listOf(anchorDt.dayOfWeek.value)
                } else {
                    rule.weekdays.filter { it in 1..7 }
                }).distinct().sorted()
                if (targetDays.isEmpty()) return null

                val anchorMonday = mondayOfWeek(anchorDt.toLocalDate())
                val afterMonday = mondayOfWeek(afterDt.toLocalDate())
                var weekOffset = 0L
                if (afterMonday.isAfter(anchorMonday)) {
                    val weeksBetween = ChronoUnit.WEEKS.between(anchorMonday, afterMonday)
                    weekOffset = (weeksBetween / stepWeeks) * stepWeeks
                }

                repeat(260) {
                    val weekMonday = anchorMonday.plusWeeks(weekOffset)
                    for (isoDay in targetDays) {
                        val dayDate = weekMonday.plusDays((isoDay - 1).toLong())
                        val ms = ZonedDateTime.of(dayDate, time, zone).toInstant().toEpochMilli()
                        if (ms >= anchorEpochMs && ms > afterEpochMs) {
                            return ms
                        }
                    }
                    weekOffset += stepWeeks
                }
                null
            }
            is RecurrenceRule.Monthly -> {
                val step = rule.interval.coerceAtLeast(1).toLong()
                val zone = parseZone(timezone)
                val anchorDt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(anchorEpochMs), zone)
                val time = anchorDt.toLocalTime()
                val desiredDay = (rule.dayOfMonth ?: anchorDt.dayOfMonth).coerceIn(1, 31)
                val baseMonth = YearMonth.from(anchorDt.toLocalDate())

                for (index in 0L..1200L) {
                    val ym = baseMonth.plusMonths(index * step)
                    val clampedDay = desiredDay.coerceAtMost(ym.lengthOfMonth())
                    val candDate = ym.atDay(clampedDay)
                    val ms = ZonedDateTime.of(candDate, time, zone).toInstant().toEpochMilli()
                    if (ms >= anchorEpochMs && ms > afterEpochMs) {
                        return ms
                    }
                }
                null
            }
            is RecurrenceRule.RRule -> {
                nextFromRRule(anchorEpochMs, afterEpochMs, timezone, rule.rule)
            }
        }
    }

    private fun nextFromRRule(
        anchorEpochMs: Long,
        afterEpochMs: Long,
        timezone: String,
        rawRule: String,
    ): Long? {
        val cleaned = rawRule.trim().removePrefix("RRULE:")
        var freq: String? = null
        var interval = 1
        val byDay = mutableListOf<Int>()
        var byMonthDay: Int? = null
        var untilMs: Long? = null

        for (part in cleaned.split(';')) {
            val eqIdx = part.indexOf('=')
            if (eqIdx <= 0) continue
            val key = part.substring(0, eqIdx).trim().uppercase()
            val value = part.substring(eqIdx + 1).trim()
            when (key) {
                "FREQ" -> freq = value.uppercase()
                "INTERVAL" -> interval = value.toIntOrNull()?.coerceAtLeast(1) ?: 1
                "BYDAY" -> {
                    for (tok in value.split(',')) {
                        val t = tok.trim().uppercase()
                        val code = if (t.length >= 2) t.takeLast(2) else t
                        rruleCodeToIso(code)?.let { byDay.add(it) }
                    }
                }
                "BYMONTHDAY" -> {
                    val parsed = value.toIntOrNull()
                    if (parsed != null && parsed in 1..31) {
                        byMonthDay = parsed
                    }
                }
                "UNTIL" -> untilMs = parseIcsUntil(value, timezone)
            }
        }

        val mapped = when (freq) {
            "MINUTELY" -> RecurrenceRule.IntervalMinutes(interval)
            "HOURLY" -> RecurrenceRule.IntervalMinutes(interval * 60)
            "DAILY" -> RecurrenceRule.Daily(interval)
            "WEEKLY" -> RecurrenceRule.Weekly(interval, byDay)
            "MONTHLY" -> RecurrenceRule.Monthly(interval, byMonthDay)
            "YEARLY" -> RecurrenceRule.Monthly(interval * 12, byMonthDay)
            else -> return null
        }

        val next = nextOccurrenceEpochMs(anchorEpochMs, afterEpochMs, timezone, mapped) ?: return null
        if (untilMs != null && next > untilMs) return null
        return next
    }

    private fun rruleCodeToIso(code: String): Int? = when (code) {
        "MO" -> 1
        "TU" -> 2
        "WE" -> 3
        "TH" -> 4
        "FR" -> 5
        "SA" -> 6
        "SU" -> 7
        else -> null
    }

    private fun parseIcsUntil(value: String, timezone: String): Long? {
        val zone = parseZone(timezone)
        return runCatching {
            when {
                value.endsWith("Z") -> {
                    val fmt = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
                    LocalDateTime.parse(value, fmt).toInstant(ZoneOffset.UTC).toEpochMilli()
                }
                value.contains('T') -> {
                    val fmt = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
                    ZonedDateTime.of(LocalDateTime.parse(value, fmt), zone).toInstant().toEpochMilli()
                }
                else -> {
                    val fmt = DateTimeFormatter.ofPattern("yyyyMMdd")
                    ZonedDateTime.of(LocalDate.parse(value, fmt), LocalTime.of(23, 59, 59), zone)
                        .toInstant()
                        .toEpochMilli()
                }
            }
        }.getOrNull()
    }

    private fun mondayOfWeek(date: LocalDate): LocalDate {
        val diff = (date.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong()
        return date.minusDays(diff)
    }

    fun applySnooze(reminder: Reminder, snoozeMinutes: Int, nowEpochMs: Long): Reminder {
        val mins = snoozeMinutes.coerceAtLeast(1).toLong()
        return reminder.copy(
            snoozedUntilEpochMs = nowEpochMs + mins * 60_000L,
            status = ReminderStatus.SNOOZED,
            updatedAtEpochMs = nowEpochMs,
        )
    }

    fun applyDismiss(reminder: Reminder, nowEpochMs: Long): Reminder {
        val searchAfter = maxOf(nowEpochMs, reminder.dueAtEpochMs)
        val nextDue = nextOccurrenceEpochMs(
            anchorEpochMs = reminder.dueAtEpochMs,
            afterEpochMs = searchAfter,
            timezone = reminder.timezone,
            rule = reminder.recurrence,
        )
        return if (nextDue != null) {
            reminder.copy(
                dueAtEpochMs = nextDue,
                snoozedUntilEpochMs = null,
                status = ReminderStatus.ACTIVE,
                updatedAtEpochMs = nowEpochMs,
            )
        } else {
            reminder.copy(
                snoozedUntilEpochMs = null,
                status = ReminderStatus.COMPLETED,
                updatedAtEpochMs = nowEpochMs,
            )
        }
    }
}
