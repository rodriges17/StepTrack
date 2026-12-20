package ch.rodriges17.steptrack

import java.time.*

fun total(allowed: Boolean, readings: List<Long?>): Long? =
    readings.filterNotNull().takeIf { allowed && it.isNotEmpty() }?.sum()

fun slots(day: LocalDate, zone: ZoneId) =
    (Duration.between(day.atStartOfDay(zone), day.plusDays(1).atStartOfDay(zone)).toMinutes()/15).toInt()
