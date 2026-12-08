package com.fullscreenreminders.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class ParsedIcsEvent(
    val uid: String,
    val summary: String,
    val description: String,
    val startEpochMs: Long,
    val timezone: String,
    val recurrence: RecurrenceRule,
    val cancelled: Boolean,
)

object IcsParser {
    private val utcFormat = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
    private val localDateTimeFormat = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val localDateFormat = DateTimeFormatter.ofPattern("yyyyMMdd")

    fun parseEvents(icsText: String, defaultTimezone: String = ZoneId.systemDefault().id): List<ParsedIcsEvent> {
        val lines = unfoldLines(icsText)
        val events = mutableListOf<ParsedIcsEvent>()

        var inEvent = false
        var uid = ""
        var summary = ""
        var description = ""
        var dtStart: Pair<Long, String>? = null
        var recurrence: RecurrenceRule = RecurrenceRule.None
        var cancelled = false

        for (raw in lines) {
            val line = raw.trim()
            if (line.equals("BEGIN:VEVENT", ignoreCase = true)) {
                inEvent = true
                uid = ""
                summary = ""
                description = ""
                dtStart = null
                recurrence = RecurrenceRule.None
                cancelled = false
                continue
            }
            if (line.equals("END:VEVENT", ignoreCase = true)) {
                if (inEvent && dtStart != null) {
                    val (startMs, tzName) = dtStart
                    val finalUid = uid.ifBlank { "anon-$startMs-${summary.hashCode()}" }
                    val finalSummary = summary.trim().ifBlank { "(Untitled Event)" }
                    events.add(
                        ParsedIcsEvent(
                            uid = finalUid,
                            summary = unescapeText(finalSummary),
                            description = unescapeText(description),
                            startEpochMs = startMs,
                            timezone = tzName,
                            recurrence = recurrence,
                            cancelled = cancelled,
                        ),
                    )
                }
                inEvent = false
                continue
            }
            if (!inEvent) continue

            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val rawProp = line.substring(0, colonIdx)
            val value = line.substring(colonIdx + 1)

            val propParts = rawProp.split(';')
            val propName = propParts.first().uppercase()
            val params = propParts.drop(1)

            when (propName) {
                "UID" -> uid = value.trim()
                "SUMMARY" -> summary = value.trim()
                "DESCRIPTION" -> description = value.trim()
                "STATUS" -> if (value.trim().equals("CANCELLED", ignoreCase = true)) cancelled = true
                "RRULE" -> {
                    val r = value.trim()
                    if (r.isNotEmpty()) recurrence = RecurrenceRule.RRule(r)
                }
                "DTSTART" -> {
                    val tzid = params.firstOrNull { it.uppercase().startsWith("TZID=") }
                        ?.substringAfter('=')
                        ?.trim('"')
                    dtStart = parseDtStart(value.trim(), tzid, defaultTimezone)
                }
            }
        }

        return events
    }

    private fun unfoldLines(raw: String): List<String> {
        val result = mutableListOf<String>()
        for (rawLine in raw.lines()) {
            val line = rawLine.trimEnd('\r')
            if (line.startsWith(' ') || line.startsWith('\t')) {
                if (result.isNotEmpty()) {
                    result[result.lastIndex] = result.last() + line.drop(1)
                    continue
                }
            }
            result.add(line)
        }
        return result
    }

    private fun parseDtStart(
        value: String,
        tzid: String?,
        defaultTimezone: String,
    ): Pair<Long, String>? = runCatching {
        if (value.endsWith("Z")) {
            val ldt = LocalDateTime.parse(value, utcFormat)
            return@runCatching ldt.toInstant(ZoneOffset.UTC).toEpochMilli() to "UTC"
        }
        val effectiveTz = tzid ?: defaultTimezone
        val zone = RecurrenceEngine.parseZone(effectiveTz)
        if (value.contains('T')) {
            val ldt = LocalDateTime.parse(value, localDateTimeFormat)
            ZonedDateTime.of(ldt, zone).toInstant().toEpochMilli() to effectiveTz
        } else {
            val ld = LocalDate.parse(value, localDateFormat)
            ZonedDateTime.of(ld, LocalTime.of(9, 0), zone).toInstant().toEpochMilli() to effectiveTz
        }
    }.getOrNull()

    private fun unescapeText(input: String): String =
        input
            .replace("\\n", "\n")
            .replace("\\N", "\n")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\\\", "\\")
}
