package ch.rodriges17.steptrack

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.*
import java.time.format.*
import kotlin.math.abs

fun Modifier.swipe(key: Any, move: (Long) -> Unit) = pointerInput(key) {
    var x = 0f
    detectHorizontalDragGestures(onDragStart = { x = 0f }, onDragEnd = {
        if (abs(x) > 48.dp.toPx()) move(if (x < 0) 1 else -1)
    }) { _, dx -> x += dx }
}

@Composable fun Ring(n: Long?, target: Int, small: Boolean, content: @Composable () -> Unit) {
    val p = (n ?: 0L).toFloat()/target
    Box(Modifier.size(if (small) 32.dp else 210.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator({ p.coerceIn(0f,1f) }, Modifier.fillMaxSize(),
            color = if (p >= 1) androidx.compose.ui.graphics.Color(0xff11b674) else MaterialTheme.colorScheme.primary,
            strokeWidth = if (small) 3.dp else 14.dp, trackColor = MaterialTheme.colorScheme.primary.copy(.12f),
            strokeCap = StrokeCap.Round)
        content()
    }
}

@Composable fun Today(day: LocalDate, today: LocalDate, data: Map<LocalDate, Long>,
    goals: Map<String,Int>, rows: List<Reading>, select: (LocalDate) -> Unit, open: (Int) -> Unit) {
    val n = data[day]
    val target = goalAt(day.toString(), goals)
    val start = day.with(DayOfWeek.MONDAY)
    Column(Modifier.swipe(day) { select(minOf(today, day.plusWeeks(it))) }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            repeat(7) { i ->
                val d = start.plusDays(i.toLong())
                val v = data[d]
                val g = goalAt(d.toString(), goals)
                Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                    .background(if (d == day) MaterialTheme.colorScheme.primary.copy(.15f) else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(d <= today) { select(d) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, swiss).take(2),
                        fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal)
                    Ring(v, g, true) { Text(if (v != null && v >= g) "✓" else d.dayOfMonth.toString(), fontSize = 12.sp) }
                }
            }
        }
    }
    Panel {
        Column(Modifier.fillMaxWidth().clickable { open(0) }, horizontalAlignment = Alignment.CenterHorizontally) {
            Ring(n, target, false) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(number(n), fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    Text("/ " + number(target.toLong()))
                    if (n != null) Text(percent(n,target).toString() + " %", color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(when {
                n == null -> stringResource(R.string.empty)
                n == target.toLong() -> stringResource(R.string.reached)
                n > target -> stringResource(R.string.above, number(n-target))
                else -> stringResource(R.string.below, number(target-n))
            })
        }
    }
    Panel {
        val hours = remember(rows,day) { rows.filter { it.day == day.toString() }.groupBy { it.local().hour } }
        val sums = (0..23).map { hours[it]?.sumOf { r -> r.steps } }
        val max = sums.filterNotNull().maxOrNull()?.coerceAtLeast(1) ?: 1
        Row(Modifier.fillMaxWidth().height(80.dp).clickable { open(0) }, verticalAlignment = Alignment.Bottom) {
            sums.forEach { count ->
                Box(Modifier.weight(1f).padding(horizontal = 1.dp).fillMaxHeight(if (count == null) 0f else maxOf(.03f,count.toFloat()/max))
                    .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small))
            }
        }
        Text("00                  06                  12                  18", fontSize = 11.sp)
    }
}
fun Reading.local() = Instant.ofEpochMilli(utc).atOffset(ZoneOffset.ofTotalSeconds(offset))
