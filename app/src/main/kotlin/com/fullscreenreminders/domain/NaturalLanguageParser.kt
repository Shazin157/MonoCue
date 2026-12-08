package com.fullscreenreminders.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object NaturalLanguageParser {
    private val relativeRegex = Regex(
        """(?i)\bin\s+(?:(\d+)\s*(?:hours?|hrs?|h)\s*)?(?:(\d+)\s*(?:minutes?|mins?|m)\s*)?(?:(\d+)\s*(?:seconds?|secs?|s))?\b""",
    )
    private val intervalRecRegex = Regex(
        """(?i)\bevery\s+(\d+)?\s*(minutes?|mins?|m|hours?|hrs?|h|days?|d|weeks?|w)\b""",
    )
    private val namedRecRegex = Regex(
        """(?i)\bevery\s+(weekdays?|weekends?|daily|nightly|morning)\b""",
    )
    private val everyDayListRegex = Regex(
        """(?i)\bevery\s+((?:(?:mon(?:day)?|tue(?:s|sday)?|wed(?:nesday)?|thu(?:r|rs|rsday)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?)(?:\s*(?:,|and)\s*|\s+)?)+)\b""",
    )
    private val dailyWordRegex = Regex("""(?i)\bdaily\b""")
    private val amPmRegex = Regex("""(?i)(?:\bat\s+)?\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b""")
    private val h24Regex = Regex("""(?i)(?:\bat\s+)?\b([01]?\d|2[0-3]):([0-5]\d)\b""")
    private val namedTimeRegex = Regex("""(?i)(?:\bat\s+)?\b(noon|midnight)\b""")
    private val isoDateRegex = Regex("""(?i)(?:\bon\s+)?\b(\d{4})-(\d{2})-(\d{2})\b""")
    private val dayKeywordRegex = Regex("""(?i)\b(today|tonight|tomorrow|tmr|tmrw)\b""")
    private val weekdayRegex = Regex(
        """(?i)(?:\b(this|next|on)\s+)?\b(mon(?:day)?|tue(?:s|sday)?|wed(?:nesday)?|thu(?:r|rs|rsday)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?)\b""",
    )

    fun parse(
        rawInput: String,
        nowEpochMs: Long,
        timezone: String = ZoneId.systemDefault().id,
    ): ParsedReminderDraft {
        val zone = RecurrenceEngine.parseZone(timezone)
        val nowDt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowEpochMs), zone)

        var working = rawInput.trim()

        // Check relative offset first ("in 30m", "in 1h 15m")
        relativeRegex.findAll(working).forEach { match ->
            val h = match.groupValues[1].toLongOrNull() ?: 0L
            val m = match.groupValues[2].toLongOrNull() ?: 0L
            val s = match.groupValues[3].toLongOrNull() ?: 0L
            if (h > 0L || m > 0L || s > 0L) {
                val target = nowDt.plusHours(h).plusMinutes(m).plusSeconds(s)
                val cleaned = (working.substring(0, match.range.first) + " " + working.substring(match.range.last + 1))
                return ParsedReminderDraft(
                    rawInput = rawInput,
                    title = cleanupTitle(cleaned, rawInput),
                    dueAtEpochMs = target.toInstant().toEpochMilli(),
                    recurrence = RecurrenceRule.None,
                    urgency = null,
                    strictDismiss = null,
                    detectedTimeLabel = match.value.trim(),
                    detectedRecurrenceLabel = null,
                )
            }
        }

        // Recurrence
        val (afterRec, recurrence, recLabel) = extractRecurrence(working)
        working = afterRec

        // Time
        val (afterTime, explicitTime, timeLabel, impliedEvening) = extractTime(working)
        working = afterTime

        // Date
        val (afterDate, explicitDate, dateLabel) = extractDate(working, nowDt.toLocalDate())
        working = afterDate

        val defaultTime = if (impliedEvening) LocalTime.of(20, 0) else LocalTime.of(9, 0)

        val dueAtEpochMs: Long? = when {
            explicitDate != null && explicitTime != null ->
                ZonedDateTime.of(explicitDate, explicitTime, zone).toInstant().toEpochMilli()
            explicitDate != null ->
                ZonedDateTime.of(explicitDate, defaultTime, zone).toInstant().toEpochMilli()
            explicitTime != null -> {
                val today = nowDt.toLocalDate()
                var candidate = ZonedDateTime.of(today, explicitTime, zone)
                if (candidate.toInstant().toEpochMilli() <= nowEpochMs) {
                    val nextDate = if (recurrence is RecurrenceRule.Weekly && recurrence.weekdays.isNotEmpty()) {
                        nextMatchingWeekday(today.plusDays(1), recurrence.weekdays)
                    } else {
                        today.plusDays(1)
                    }
                    candidate = ZonedDateTime.of(nextDate, explicitTime, zone)
                }
                candidate.toInstant().toEpochMilli()
            }
            recurrence is RecurrenceRule.IntervalMinutes ->
                nowDt.plusMinutes(recurrence.minutes.coerceAtLeast(1).toLong()).toInstant().toEpochMilli()
            recurrence is RecurrenceRule.Daily -> {
                val today = nowDt.toLocalDate()
                var candidate = ZonedDateTime.of(today, defaultTime, zone)
                if (candidate.toInstant().toEpochMilli() <= nowEpochMs) {
                    candidate = ZonedDateTime.of(today.plusDays(1), defaultTime, zone)
                }
                candidate.toInstant().toEpochMilli()
            }
            recurrence is RecurrenceRule.Weekly -> {
                val today = nowDt.toLocalDate()
                val targetDate = if (recurrence.weekdays.isEmpty()) today else nextMatchingWeekday(today, recurrence.weekdays)
                var candidate = ZonedDateTime.of(targetDate, defaultTime, zone)
                if (candidate.toInstant().toEpochMilli() <= nowEpochMs) {
                    val nextDate = if (recurrence.weekdays.isEmpty()) {
                        targetDate.plusWeeks(1)
                    } else {
                        nextMatchingWeekday(targetDate.plusDays(1), recurrence.weekdays)
                    }
                    candidate = ZonedDateTime.of(nextDate, defaultTime, zone)
                }
                candidate.toInstant().toEpochMilli()
            }
            else -> null
        }

        val combinedTimeLabel = when {
            dateLabel != null && timeLabel != null -> "$dateLabel at $timeLabel"
            dateLabel != null -> dateLabel
            timeLabel != null -> timeLabel
            else -> null
        }

        return ParsedReminderDraft(
            rawInput = rawInput,
            title = cleanupTitle(working, rawInput),
            dueAtEpochMs = dueAtEpochMs,
            recurrence = recurrence,
            urgency = null,
            strictDismiss = null,
            detectedTimeLabel = combinedTimeLabel,
            detectedRecurrenceLabel = recLabel,
        )
    }

    private fun extractRecurrence(input: String): Triple<String, RecurrenceRule, String?> {
        intervalRecRegex.find(input)?.let { match ->
            val count = (match.groupValues[1].toIntOrNull() ?: 1).coerceAtLeast(1)
            val unit = match.groupValues[2].lowercase(Locale.US)
            val rule = when {
                unit.startsWith("m") -> RecurrenceRule.IntervalMinutes(count)
                unit.startsWith("h") -> RecurrenceRule.IntervalMinutes(count * 60)
                unit.startsWith("d") -> RecurrenceRule.Daily(count)
                else -> RecurrenceRule.Weekly(count)
            }
            val cleaned = input.removeRange(match.range)
            return Triple(cleaned, rule, match.value.trim())
        }

        namedRecRegex.find(input)?.let { match ->
            val kw = match.groupValues[1].lowercase(Locale.US)
            val rule = when {
                kw.startsWith("weekday") -> RecurrenceRule.Weekly(1, listOf(1, 2, 3, 4, 5))
                kw.startsWith("weekend") -> RecurrenceRule.Weekly(1, listOf(6, 7))
                else -> RecurrenceRule.Daily(1)
            }
            val cleaned = input.removeRange(match.range)
            return Triple(cleaned, rule, match.value.trim())
        }

        everyDayListRegex.find(input)?.let { match ->
            val days = match.groupValues[1]
                .split(Regex("""[^a-zA-Z]+"""))
                .mapNotNull { parseWeekday(it)?.value }
                .distinct()
                .sorted()
            if (days.isNotEmpty()) {
                val cleaned = input.removeRange(match.range)
                return Triple(cleaned, RecurrenceRule.Weekly(1, days), match.value.trim())
            }
        }

        dailyWordRegex.find(input)?.let { match ->
            val cleaned = input.removeRange(match.range)
            return Triple(cleaned, RecurrenceRule.Daily(1), "daily")
        }

        return Triple(input, RecurrenceRule.None, null)
    }

    private data class TimeExtract(
        val remaining: String,
        val time: LocalTime?,
        val label: String?,
        val impliedEvening: Boolean,
    )

    private fun extractTime(input: String): TimeExtract {
        amPmRegex.find(input)?.let { match ->
            var hour = match.groupValues[1].toIntOrNull() ?: -1
            val min = match.groupValues[2].toIntOrNull() ?: 0
            val ampm = match.groupValues[3].lowercase(Locale.US)
            if (hour in 1..12 && min in 0..59) {
                if (ampm == "pm" && hour < 12) hour += 12
                else if (ampm == "am" && hour == 12) hour = 0
                val t = LocalTime.of(hour, min)
                val label = t.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
                return TimeExtract(input.removeRange(match.range), t, label, false)
            }
        }

        h24Regex.find(input)?.let { match ->
            val hour = match.groupValues[1].toIntOrNull() ?: -1
            val min = match.groupValues[2].toIntOrNull() ?: -1
            if (hour in 0..23 && min in 0..59) {
                val t = LocalTime.of(hour, min)
                val label = t.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
                return TimeExtract(input.removeRange(match.range), t, label, false)
            }
        }

        namedTimeRegex.find(input)?.let { match ->
            val word = match.groupValues[1].lowercase(Locale.US)
            val t = if (word == "noon") LocalTime.of(12, 0) else LocalTime.of(0, 0)
            return TimeExtract(input.removeRange(match.range), t, word, false)
        }

        val evening = input.lowercase(Locale.US).contains("tonight")
        return TimeExtract(input, null, null, evening)
    }

    private fun extractDate(input: String, today: LocalDate): Triple<String, LocalDate?, String?> {
        isoDateRegex.find(input)?.let { match ->
            val y = match.groupValues[1].toIntOrNull() ?: 0
            val m = match.groupValues[2].toIntOrNull() ?: 0
            val d = match.groupValues[3].toIntOrNull() ?: 0
            runCatching { LocalDate.of(y, m, d) }.getOrNull()?.let { date ->
                return Triple(input.removeRange(match.range), date, date.toString())
            }
        }

        dayKeywordRegex.find(input)?.let { match ->
            val kw = match.groupValues[1].lowercase(Locale.US)
            val date = if (kw == "today" || kw == "tonight") today else today.plusDays(1)
            val label = if (kw == "today" || kw == "tonight") kw else "tomorrow"
            return Triple(input.removeRange(match.range), date, label)
        }

        weekdayRegex.find(input)?.let { match ->
            val prefix = match.groupValues[1].lowercase(Locale.US).ifBlank { null }
            val targetWd = parseWeekday(match.groupValues[2]) ?: return@let
            var delta = (targetWd.value - today.dayOfWeek.value + 7) % 7
            if (delta == 0 && (prefix == "next" || prefix == null)) {
                delta = 7
            }
            val date = today.plusDays(delta.toLong())
            val label = date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
            return Triple(input.removeRange(match.range), date, label)
        }

        return Triple(input, null, null)
    }

    private fun parseWeekday(token: String): DayOfWeek? = when (token.trim().lowercase(Locale.US)) {
        "mon", "monday" -> DayOfWeek.MONDAY
        "tue", "tues", "tuesday" -> DayOfWeek.TUESDAY
        "wed", "wednesday" -> DayOfWeek.WEDNESDAY
        "thu", "thur", "thurs", "thursday" -> DayOfWeek.THURSDAY
        "fri", "friday" -> DayOfWeek.FRIDAY
        "sat", "saturday" -> DayOfWeek.SATURDAY
        "sun", "sunday" -> DayOfWeek.SUNDAY
        else -> null
    }

    private fun nextMatchingWeekday(start: LocalDate, isoWeekdays: List<Int>): LocalDate {
        for (offset in 0L..6L) {
            val d = start.plusDays(offset)
            if (isoWeekdays.contains(d.dayOfWeek.value)) return d
        }
        return start
    }

    private fun cleanupTitle(cleaned: String, fallback: String): String {
        val collapsed = cleaned
            .trim()
            .replace(Regex("""\s+"""), " ")
            .trim(',', '-', ':', ' ')
        return collapsed.ifBlank { fallback.trim() }
    }
}
