package ch.rodriges17.steptrack

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable fun Chart(labels: List<String>, counts: List<Long?>, goal: Long? = null,
    line: Boolean = false, initial: Int = 0, detail: ((Int) -> Unit)? = null) {
    if (counts.isEmpty() || counts.all { it == null }) {
        Text(stringResource(R.string.empty))
        return
    }
    val values = if (line) cumulative(counts) else counts
    var index by rememberSaveable(labels.first(), labels.size, line) { mutableIntStateOf(initial.coerceIn(values.indices)) }
    val selected = index.coerceIn(values.indices)
    val peak = maxOf(1L, goal ?: 0, values.filterNotNull().max())
    val ink = MaterialTheme.colorScheme.primary
    val marker = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.fillMaxWidth().height(172.dp).pointerInput(values.size) {
        awaitEachGesture {
            val down = awaitFirstDown()
            fun choose(x: Float) { index = (x / size.width * values.size).toInt().coerceIn(values.indices) }
            choose(down.position.x)
            down.consume()
            drag(down.id) { choose(it.position.x); it.consume() }
        }
    }) {
        val w = size.width / values.size
        fun y(v: Long) = size.height * (1 - v.toFloat()/peak)
        fun point(i: Int, n: Long) = Offset(w*(i+.5f), y(n))
        goal?.let { drawLine(marker, Offset(0f,y(it)), Offset(size.width,y(it)), 4f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f,8f))) }
        values.forEachIndexed { i, n ->
            if (n == null) {
                if (!line && labels[i].isNotBlank()) drawLine(ink.copy(.5f),Offset(w*(i+.3f),size.height-6), Offset(w*(i+.7f),size.height-6), 2f)
            } else if (line) {
                values.getOrNull(i-1)?.let { drawLine(ink,point(i-1,it),point(i,n),5f) }
                drawCircle(ink, 2.5f, point(i,n))
            } else {
                val height = maxOf(4f, size.height - y(n))
                drawRect(if (i == selected) marker else ink,Offset(w*(i+.12f),size.height-height),Size(w*.76f,height))
            }
        }
        if (line) {
            val x = w*(selected+.5f)
            drawLine(marker, Offset(x,0f), Offset(x,size.height), 3f)
            values[selected]?.let { drawCircle(marker, 9f, point(selected,it)) }
        }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
        Text(labels.first()); Text(labels.last())
    }
    val description = if (line) stringResource(R.string.interval,number(counts[selected]),number(values[selected]))
        else stringResource(R.string.steps,number(counts[selected]))
    Text(labels[selected] + " · " + description,
        Modifier.clickable(enabled = detail != null && labels[selected].isNotEmpty()) { detail?.invoke(selected) })
}
