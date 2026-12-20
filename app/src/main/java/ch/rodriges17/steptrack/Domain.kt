package ch.rodriges17.steptrack

import java.time.*

fun total(allowed: Boolean, readings: List<Long?>): Long? =
    readings.filterNotNull().takeIf { allowed && it.isNotEmpty() }?.sum()

fun slots(day: LocalDate, zone: ZoneId) =
    (Duration.between(day.atStartOfDay(zone), day.plusDays(1).atStartOfDay(zone)).toMinutes()/15).toInt()

fun resumeDay(last: String, today: String) =
    LocalDate.parse(minOf(last, today)).minusDays(7).toString()
fun corrected(previous: Long?, incoming: Long?) = incoming ?: previous
fun canSchedule(enabled: Boolean, steps: Boolean, background: Boolean) = enabled && steps && background
