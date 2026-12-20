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

fun goalAt(date: String, goals: Map<String, Int>): Int =
    (goals.keys.filter { it <= date }.maxOrNull() ?: goals.keys.minOrNull())?.let { goals[it] } ?: 10000
fun validGoal(input: String) = input.toIntOrNull()?.takeIf { it > 0 }
fun number(value: Long?) = value?.toString()?.reversed()?.chunked(3)?.joinToString("’")?.reversed() ?: "–"
fun percent(steps: Long, goal: Int) = steps * 100 / goal

fun mean(values: Collection<Long>) = if (values.isEmpty()) null else Math.round(values.average())
data class Run(val end: LocalDate, val length: Int) {
    val start get() = end.minusDays(length - 1L)
}
fun runs(data: Map<LocalDate, Long>, goals: Map<String,Int>, today: LocalDate): Pair<Run?,Run?> {
    var last: Run? = null
    var best: Run? = null
    for ((day, count) in data.toSortedMap()) {
        if (day > today || count < goalAt(day.toString(), goals)) continue
        last = Run(day, if (last?.end == day.minusDays(1)) last.length + 1 else 1)
        if (last.length > (best?.length ?: 0)) best = last
    }
    return last?.takeIf { it.end >= today.minusDays(1) } to best
}

fun cumulative(values: List<Long?>): List<Long?> {
    var sum = 0L
    return values.map { it?.let { n -> sum += n; sum } }
}

fun period(date: LocalDate, unit: Int): List<LocalDate> {
    val start = when(unit) {
        1 -> date.with(DayOfWeek.MONDAY)
        2, 5 -> date.withDayOfMonth(1)
        3 -> date.withDayOfYear(1)
        else -> date
    }
    return List(when(unit) {
        1 -> 7
        2, 5 -> start.lengthOfMonth()
        3 -> start.lengthOfYear()
        else -> 1
    }) { start.plusDays(it.toLong()) }
}

fun grouped(data: Map<LocalDate,Long>, unit: Int, date: LocalDate): Map<LocalDate,Long?> {
    if (unit < 3) return period(date, unit).associateWith { data[it] }
    val byYear = unit == 4
    val sums = data.entries.groupBy { if (byYear) it.key.withDayOfYear(1) else it.key.withDayOfMonth(1) }
    val keys = if (byYear) ((data.keys.minOrNull()?.year ?: date.year)..date.year).map { LocalDate.of(it,1,1) }
        else (1..12).map { LocalDate.of(date.year,it,1) }
    return keys.associateWith { d -> sums[d]?.sumOf { it.value } }
}

data class Summary(val sum: Long?, val average: Long?, val reached: Int, val completed: Int)
fun summary(data: Map<LocalDate,Long>, today: LocalDate, goals: Map<String,Int>): Summary {
    val past = data.filterKeys { it < today }
    return Summary(total(true, data.values.toList()), mean(past.values),
        past.count { it.value >= goalAt(it.key.toString(),goals) }, past.size)
}
fun shift(d: LocalDate, unit: Int, delta: Long) = when (unit) {
    0 -> d.plusDays(delta)
    1 -> d.plusWeeks(delta)
    2,5 -> d.plusMonths(delta)
    3 -> d.plusYears(delta)
    else -> d
}
fun calendarMark(n: Long?, target: Int) = when {
    n == null -> "–"
    n == 0L -> "0"
    n >= target -> "✓"
    else -> "·"
}
fun record(data: Map<LocalDate,Long>, today: LocalDate, unit: Int): Pair<LocalDate,Long>? {
    val cutoff = period(today,unit).first()
    return data.filterKeys { it < cutoff }.entries.groupBy { period(it.key, unit).first() }
        .mapValues { it.value.sumOf { entry -> entry.value } }.maxByOrNull { it.value }?.toPair()
}
fun pattern(points: List<Pair<Int,Long>>, size: Int): List<Long?> {
    val groups = points.groupBy({ it.first }, { it.second })
    return List(size) { groups[it]?.let(::mean) }
}
fun validRange(start: String, end: String) = runCatching {
    LocalDate.parse(start) <= LocalDate.parse(end)
}.getOrDefault(false)
fun exportKey(t: OffsetDateTime, level: Int): String = when(level) {
    0 -> t.toString()
    1 -> t.truncatedTo(java.time.temporal.ChronoUnit.HOURS).toString()
    2 -> t.toLocalDate().toString()
    3 -> t.toLocalDate().with(DayOfWeek.MONDAY).toString()
    4 -> YearMonth.from(t).toString()
    else -> t.year.toString()
}
fun exportGroups(data: List<Pair<OffsetDateTime,Long>>, level: Int) =
    data.groupBy { exportKey(it.first,level) }.mapValues { it.value.sumOf { point -> point.second } }
fun importNewer(local: Long?, imported: Long) = local == null || imported > local
fun expired(ids: List<String>, success: Boolean) = if (success) ids.dropLast(5) else emptyList()
fun announce(master: Boolean, enabled: Boolean, granted: Boolean, sent: Boolean) = master && enabled && granted && !sent

fun compareDates(day: LocalDate, today: LocalDate, unit: Int): Pair<List<LocalDate>,List<LocalDate>> {
    val current = period(day,unit)
    val previous = period(shift(day,unit,-1),unit)
    if (today !in current) return current to previous
    val common = minOf(current.indexOf(today)+1,previous.size)
    return current.take(common) to previous.take(common)
}
