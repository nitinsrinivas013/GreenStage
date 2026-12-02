package com.greenstage.data.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class EventTimingStatus(val label: String) {
    UPCOMING("Upcoming"),
    ONGOING("Ongoing"),
    COMPLETED("Completed")
}

data class ScheduleValidationResult(
    val isValid: Boolean,
    val dateError: String? = null,
    val timeError: String? = null,
    val startMillis: Long? = null,
    val endMillis: Long? = null
)

object EventScheduleHelper {

    private val ISO_DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE
    private val TIME_24_FMT = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val DISPLAY_DATE_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    private val PREVIEW_DATE_FMT = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault())
    private val DISPLAY_TIME_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

    fun toEventDateString(date: LocalDate): String = date.format(ISO_DATE_FMT)

    fun toTime24String(time: LocalTime): String = time.format(TIME_24_FMT)

    fun formatPreviewDate(date: LocalDate): String = date.format(PREVIEW_DATE_FMT)

    fun formatPreviewTimeRange(startTime: LocalTime, endTime: LocalTime): String =
        "${startTime.format(DISPLAY_TIME_FMT)} – ${endTime.format(DISPLAY_TIME_FMT)}"

    fun validateSchedule(
        date: LocalDate?,
        startTime: LocalTime?,
        endTime: LocalTime?,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault()),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ScheduleValidationResult {
        if (date == null) {
            return ScheduleValidationResult(isValid = false, dateError = "Select an event date.")
        }
        if (date.isBefore(today)) {
            return ScheduleValidationResult(
                isValid = false,
                dateError = "Event date cannot be in the past."
            )
        }
        if (startTime == null || endTime == null) {
            return ScheduleValidationResult(
                isValid = false,
                timeError = "Select both start and end times."
            )
        }
        if (endTime == startTime) {
            return ScheduleValidationResult(
                isValid = false,
                timeError = "End time must be later than start time."
            )
        }
        if (!endTime.isAfter(startTime)) {
            return ScheduleValidationResult(
                isValid = false,
                timeError = "Start time must be earlier than end time."
            )
        }
        val startMillis = ZonedDateTime.of(date, startTime, zoneId).toInstant().toEpochMilli()
        val endMillis = ZonedDateTime.of(date, endTime, zoneId).toInstant().toEpochMilli()
        return ScheduleValidationResult(
            isValid = true,
            startMillis = startMillis,
            endMillis = endMillis
        )
    }

    fun hasValidSchedule(event: Event): Boolean =
        event.startAt > 0L && event.endAt > event.startAt

    fun extractLocalDate(
        event: Event,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LocalDate? {
        event.eventDate?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { return LocalDate.parse(raw.trim(), ISO_DATE_FMT) }
        }
        if (event.startAt <= 0L) return null
        return Instant.ofEpochMilli(event.startAt).atZone(zoneId).toLocalDate()
    }

    fun extractStartTime(
        event: Event,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LocalTime? {
        event.startTime?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { return LocalTime.parse(raw.trim(), TIME_24_FMT) }
        }
        if (event.startAt <= 0L) return null
        return Instant.ofEpochMilli(event.startAt).atZone(zoneId).toLocalTime()
    }

    fun extractEndTime(
        event: Event,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LocalTime? {
        event.endTime?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { return LocalTime.parse(raw.trim(), TIME_24_FMT) }
        }
        if (event.endAt <= 0L) return null
        return Instant.ofEpochMilli(event.endAt).atZone(zoneId).toLocalTime()
    }

    fun formatScheduleLine(
        event: Event,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        if (!hasValidSchedule(event)) return "Schedule not available"
        val date = extractLocalDate(event, zoneId) ?: return "Schedule not available"
        val start = extractStartTime(event, zoneId) ?: return "Schedule not available"
        val end = extractEndTime(event, zoneId) ?: return "Schedule not available"
        return "${date.format(DISPLAY_DATE_FMT)} • ${formatPreviewTimeRange(start, end)}"
    }

    fun resolveTimingStatus(
        event: Event,
        nowMillis: Long = System.currentTimeMillis()
    ): EventTimingStatus? {
        if (!hasValidSchedule(event)) return null
        return when {
            nowMillis < event.startAt -> EventTimingStatus.UPCOMING
            nowMillis <= event.endAt -> EventTimingStatus.ONGOING
            else -> EventTimingStatus.COMPLETED
        }
    }

    fun publishedEventsByDate(
        events: List<Event>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, List<Event>> {
        return events
            .filter { it.isPublished && !it.isCancelled }
            .mapNotNull { ev ->
                val date = extractLocalDate(ev, zoneId) ?: return@mapNotNull null
                date to ev
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, list) -> list.sortedBy { it.startAt } }
    }

    fun eventsForDate(
        events: List<Event>,
        date: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<Event> = publishedEventsByDate(events, zoneId)[date].orEmpty()
}
