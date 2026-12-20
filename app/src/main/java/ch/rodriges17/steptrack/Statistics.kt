package ch.rodriges17.steptrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.*

val units = listOf(R.string.day,R.string.week,R.string.month,R.string.year,R.string.all)
val clockFormat = DateTimeFormatter.ofPattern("HH:mm",swiss)
fun span(days: List<LocalDate>) = if (days.size <= 1) days.firstOrNull()?.format(dateFormat) ?: "–"
    else days.first().format(dateFormat) + " – " + days.last().format(dateFormat)

@Composable fun RangeBar(unit: Int, day: LocalDate, today: LocalDate,
    select: (LocalDate) -> Unit, open: (Int,LocalDate) -> Unit) {
    var picker by remember { mutableStateOf(false) }
    fun move(delta: Long) { select(minOf(today, shift(day, unit, delta))) }
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            (units + R.string.calendar).forEachIndexed { index, id ->
                FilterChip(unit == index, { if (unit != index) open(index,day) }, { Text(stringResource(id)) })
            }
        }
        if (unit in 0..3 || unit == 5) Row(Modifier.fillMaxWidth().swipe(day) { move(it) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ move(-1) }) { Text("‹") }
            TextButton({ picker = true },Modifier.weight(1f)) {
                Text(when(unit) {
                    2,5 -> day.format(DateTimeFormatter.ofPattern("MMMM yyyy",swiss))
                    3 -> day.year.toString()
                    else -> span(period(day,unit))
                })
            }
            TextButton({ move(1) }, enabled = period(day,unit).last() < today) { Text("›") }
        }
    }
    if (picker) DateDialog(day, { picker = false }) { if (it <= today) select(it) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun DateDialog(day: LocalDate, close: () -> Unit, accept: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(onDismissRequest = close, confirmButton = {
        TextButton({
            state.selectedDateMillis?.let { accept(Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate()) }
            close()
        }) { Text(stringResource(android.R.string.ok)) }
    }, dismissButton = { TextButton(close) { Text(stringResource(android.R.string.cancel)) } }) {
        DatePicker(state)
    }
}

@Composable fun Statistics(unit: Int, day: LocalDate, today: LocalDate, data: Map<LocalDate, Long>,
    goals: Map<String,Int>, rows: List<Reading>, open: (Int,LocalDate) -> Unit) {
    val days = if (unit == 4) data.keys.sorted() else period(day,unit)
    val values = if (unit == 4) data else data.filterKeys { it in days.first()..days.last() }
    val report = summary(values,today,goals)
    Panel {
        Text(stringResource(R.string.steps,number(report.sum)), style = MaterialTheme.typography.headlineMedium)
        if (unit == 0) {
            val readings = remember(rows,day) { rows.filter { it.day == day.toString() } }
            val zone = ZoneId.systemDefault()
            val start = day.atStartOfDay(zone).toInstant()
            val normal = List(slots(day,zone)) { start.plusSeconds(it*900L) }
            val ticks = if (readings.all { it.local().offset == zone.rules.getOffset(Instant.ofEpochMilli(it.utc)) }) normal
                else readings.map { Instant.ofEpochMilli(it.utc) }
            val indexed = readings.associateBy { it.utc }
            val labels = ticks.map { instant ->
                val stored = indexed[instant.toEpochMilli()]?.local()
                val time = stored ?: instant.atZone(zone).toOffsetDateTime()
                if (ticks.size > 96) time.format(DateTimeFormatter.ofPattern("HH:mm xxx",swiss)) else time.format(clockFormat)
            }
            Chart(labels, ticks.map { indexed[it.toEpochMilli()]?.steps },goalAt(day.toString(),goals).toLong(),true,
                ticks.indexOfLast { it.toEpochMilli() in indexed })
        } else {
            val series = grouped(data,unit,if (unit == 4) today else day)
            val keys = series.keys.toList()
            val targets = keys.filter { it <= today }.map { goalAt(it.toString(),goals) }.distinct()
            Chart(keys.map { when {
                it > today -> ""
                unit == 4 -> it.year.toString()
                unit == 3 -> it.format(DateTimeFormatter.ofPattern("MMM yyyy",swiss))
                else -> it.format(dateFormat)
            } },series.values.toList(),if (unit < 3) targets.singleOrNull()?.toLong() else null) { i ->
                if (keys[i] <= today) open(if (unit <= 2) 0 else unit-1, keys[i])
            }
        }
    }
    Panel {
        val quota = if (report.completed == 0) "–" else "${100*report.reached/report.completed} %"
        Text(stringResource(R.string.summary, number(report.average), values.size,
            number(values.values.minOrNull()), number(values.values.maxOrNull()), quota, report.reached, report.completed))
        if (unit != 4) {
            val difference = remember(rows,day,today,unit) { compare(rows,day,today,unit) }
            Text(stringResource(R.string.comparison,difference))
        }
    }
    var hourly by rememberSaveable { mutableStateOf(false) }
    Panel {
        Text(stringResource(R.string.patterns),style = MaterialTheme.typography.titleLarge)
        Text(span(days))
        Row {
            FilterChip(!hourly,{ hourly = false },{ Text(stringResource(R.string.weekday)) })
            FilterChip(hourly,{ hourly = true },{ Text(stringResource(R.string.hour)) })
        }
        val completed = values.filterKeys { it < today }
        if (hourly) {
            val hours = remember(rows,day,unit,today) { rows.filter { LocalDate.parse(it.day) in completed }
                .groupBy { it.local().truncatedTo(java.time.temporal.ChronoUnit.HOURS) }
                .map { it.key.hour to it.value.sumOf { r -> r.steps } } }
            Chart(List(24) { "%02d:00".format(swiss,it) },pattern(hours,24))
        } else Chart(DayOfWeek.entries.map { it.getDisplayName(TextStyle.SHORT,swiss) },
            pattern(completed.map { it.key.dayOfWeek.value-1 to it.value },7))
    }
}

fun compare(rows: List<Reading>, day: LocalDate, today: LocalDate, unit: Int): String {
    val (days,previous) = compareDates(day,today,unit)
    val running = today in period(day,unit)
    val time = LocalTime.now()
    fun sum(range: List<LocalDate>): Long? {
        val end = range.last()
        return total(true,rows.filter {
            val d = LocalDate.parse(it.day)
            d in range.first()..end && (!running || d < end || it.local().toLocalTime() < time)
        }.map { it.steps })
    }
    val before = sum(previous) ?: return "–"
    val delta = (sum(days) ?: return "–") - before
    val pct = if (before == 0L) "" else " · %.1f %%".format(swiss,delta*100.0/before)
    return (if (delta > 0) "+" else "") + delta + pct +
        (if (running) " · " + span(days) + " / " + span(previous) + " " + time.format(clockFormat) else "")
}

@Composable fun CalendarGrid(day: LocalDate, today: LocalDate, data: Map<LocalDate, Long>,
    goals: Map<String,Int>, open: (Int,LocalDate) -> Unit) {
    val days = period(day,2)
    val offset = days.first().dayOfWeek.value-1
    Panel {
        Row { DayOfWeek.entries.forEach { Text(it.getDisplayName(TextStyle.SHORT,swiss),Modifier.weight(1f)) } }
        repeat((offset + days.size + 6)/7) { week ->
            Row {
                repeat(7) { col ->
                    val d = days.getOrNull(week*7+col-offset)
                    if (d == null) Spacer(Modifier.weight(1f)) else {
                        val v = data[d]
                        val g = goalAt(d.toString(),goals)
                        val color = MaterialTheme.colorScheme.primary
                        val border = if (d == day) Modifier.border(2.dp,color,MaterialTheme.shapes.small) else Modifier
                        Column(Modifier.weight(1f).then(border)
                            .background(color.copy(alpha = ((v ?: 0).toFloat()/g).coerceIn(0f,1f)*.38f),MaterialTheme.shapes.small)
                            .clickable(d <= today) { open(0,d) }.padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d.dayOfMonth.toString(),fontWeight = if (d == today) androidx.compose.ui.text.font.FontWeight.Bold else null)
                            Text(if (d <= today) calendarMark(v,g) else "")
                        }
                    }
                }
            }
        }
    }
}

@Composable fun Records(data: Map<LocalDate, Long>, goals: Map<String,Int>, rows: List<Reading>,
    today: LocalDate, expanded: Boolean, open: (Int,LocalDate) -> Unit) {
    var visible by rememberSaveable { mutableStateOf(expanded) }
    Panel {
        TextButton({ visible = !visible }) { Text(stringResource(R.string.records)) }
        if (visible) {
            val (current, best) = runs(data,goals,today)
            listOf(R.string.series to current, R.string.best to best).forEach { (id,run) ->
                TextButton({ run?.let { open(1,it.end) } }, enabled = run != null) {
                    Text(stringResource(id) + " · " + (run?.let { "${it.length} · " + span(listOf(it.start,it.end)) } ?: "–"))
                }
            }
            val now = Instant.now()
            val hour = rows.groupBy { it.local().truncatedTo(java.time.temporal.ChronoUnit.HOURS) }
                .filterKeys { it.plusHours(1).toInstant() <= now }.mapValues { it.value.sumOf { r -> r.steps } }.maxByOrNull { it.value }
            hour?.let { h ->
                TextButton({ open(0,h.key.toLocalDate()) }) {
                    Text(stringResource(R.string.hour) + " · " + h.key.format(DateTimeFormatter.ofPattern("dd.MM.yy HH:mm xxx", swiss)) + " · " + number(h.value))
                }
            }
            (0..3).forEach { u ->
                record(data,today,u)?.let { (d,n) ->
                    TextButton({ open(u,d) }) { Text(stringResource(units[u]) + " · " + span(period(d,u)) + " · " + number(n)) }
                }
            }
        }
    }
}
