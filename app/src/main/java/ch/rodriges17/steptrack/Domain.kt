package ch.rodriges17.steptrack

import java.time.*

fun total(allowed: Boolean, readings: List<Long?>): Long? =
    readings.filterNotNull().takeIf { allowed && it.isNotEmpty() }?.sum()
