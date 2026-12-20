package ch.rodriges17.steptrack

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.*
import androidx.room.withTransaction
import androidx.work.WorkManager
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import java.time.*

suspend fun Context.erase(mode: Int, from: String, to: String) = archiveLock.withLock {
    require(validRange(from,to))
    val db = StepDatabase.open(this)
    val dao = db.archive()
    if (mode >= 2) {
        if (mode == 3) {
            java.io.File(noBackupFilesDir,"before-import.stb").delete()
            java.io.File(noBackupFilesDir,"before-import.tmp").delete()
        }
        WorkManager.getInstance(this).cancelAllWork()
        store.edit { it.clear() }
    }
    db.withTransaction {
        when(mode) {
            0,1 -> {
                val start = if (mode == 0) from else "0001-01-01"
                val end = if (mode == 0) to else LocalDate.now().toString()
                dao.erase(start,end)
                dao.block(Exclusion(start,end))
            }
            3 -> {
                dao.erase("0001-01-01","9999-12-31")
                dao.clearGoals()
                dao.clearBlocks()
            }
        }
    }
}

@Composable fun Confirm(title: Int, dismiss: () -> Unit, action: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(title)) },
        text = { Text(stringResource(R.string.confirm)) },
        confirmButton = { TextButton({ dismiss(); action() }) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { TextButton(dismiss) { Text(stringResource(android.R.string.cancel)) } })
}

@Composable fun Management(rows: List<Reading>, reset: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val actions = listOf(R.string.range,R.string.wipe_steps,R.string.wipe_prefs,R.string.wipe)
    var mode by remember { mutableIntStateOf(-1) }
    var picker by remember { mutableIntStateOf(-1) }
    var from by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var to by remember { mutableStateOf(LocalDate.now()) }
    var result by remember { mutableIntStateOf(0) }
    if (picker >= 0) {
        val first = picker == 0
        DateDialog(if (first) from else to,{ picker = -1 }) { if (first) from = it else to = it }
    }
    if (mode >= 0) {
        val selected = mode
        Confirm(actions[selected], { mode = -1 }) {
            scope.launch {
                result = try {
                    context.erase(selected,from.toString(),to.toString())
                    if (selected == 3) reset()
                    R.string.done
                } catch (e: Exception) { R.string.error }
            }
        }
    }
    Panel {
        Text(stringResource(R.string.data),style = MaterialTheme.typography.titleLarge)
        Row {
            TextButton({ picker = 0 }) { Text(from.format(dateFormat)) }
            TextButton({ picker = 1 }) { Text(to.format(dateFormat)) }
        }
        val valid = from <= to && to <= LocalDate.now()
        if (!valid) Text(stringResource(R.string.error))
        var level by remember { mutableIntStateOf(2) }
        val csv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri ->
            if (uri != null) scope.launch {
                result = try {
                    withContext(Dispatchers.IO) {
                        val points = rows.filter { it.day in from.toString()..to.toString() }.map { it.local() to it.steps }
                        val groups = exportGroups(points,level)
                        val keys = linkedSetOf<String>()
                        var day = from
                        val zone = ZoneId.systemDefault()
                        while (day <= to) {
                            val midnight = day.atStartOfDay(zone)
                            val count = if (level < 2) slots(day,zone) else 1
                            repeat(count) { keys.add(exportKey(midnight.plusMinutes(it*15L).toOffsetDateTime(),level)) }
                            day = day.plusDays(1)
                        }
                        keys.addAll(groups.keys)
                        checkNotNull(context.contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use { out ->
                            out.appendLine("Von;Bis;Auflösung;Intervall;Schritte")
                            val label = context.getString((listOf(R.string.quarter,R.string.hour)+units)[level])
                            keys.sorted().forEach { out.appendLine("$from;$to;$label;$it;${groups[it] ?: ""}") }
                        }
                    }
                    R.string.done
                } catch (e: Exception) { R.string.error }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            (listOf(R.string.quarter,R.string.hour)+units.take(4)).forEachIndexed { i,id ->
                FilterChip(i == level,{ level = i },{ Text(stringResource(id)) })
            }
        }
        Text(stringResource(R.string.warning))
        OutlinedButton({ csv.launch("StepTrack-$from-$to.csv") },enabled = valid) { Text(stringResource(R.string.csv)) }
        actions.forEachIndexed { i, id ->
            TextButton({ mode = i },enabled = valid) { Text(stringResource(id)) }
        }
        if (result != 0) Text(stringResource(result))
    }
}
