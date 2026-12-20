package ch.rodriges17.steptrack

import android.content.*
import android.hardware.*
import android.health.connect.HealthConnectManager
import android.os.Build
import android.os.ext.SdkExtensions
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.launch
import java.time.*

@Composable fun Permissions(prefs: Preferences, connected: Boolean, update: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { update() }
    val history = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) scope.launch { ctx.refresh(true) }
    }
    val background = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { grant ->
        scope.launch { ctx.store.edit { it[daily] = grant }; ctx.schedule(grant) }
    }
    Panel {
        Text(stringResource(R.string.health), style = MaterialTheme.typography.titleLarge)
        if (ctx.getSystemService(HealthConnectManager::class.java) == null) Text(stringResource(R.string.unavailable))
        else if (!connected) Button({ request.launch(READ) }) { Text(stringResource(R.string.connect)) }
        else {
            Text(stringResource(R.string.connected))
            if (!ctx.allowed(HISTORY)) OutlinedButton({ history.launch(HISTORY) }) { Text(stringResource(R.string.history)) }
            Row {
                Text(stringResource(R.string.background), Modifier.weight(1f))
                Switch(prefs[daily] == true && ctx.allowed(BACKGROUND), { enabled ->
                    if (enabled && !ctx.allowed(BACKGROUND)) background.launch(BACKGROUND)
                    else scope.launch { ctx.store.edit { it[daily] = enabled }; ctx.schedule(enabled) }
                })
            }
            TextButton({ scope.launch { ctx.refresh(true) } }) { Text(stringResource(R.string.sync)) }
        }
        Text(stringResource(R.string.help))
        TextButton({ runCatching { ctx.startActivity(Intent("android.health.connect.action.HEALTH_HOME_SETTINGS")) }.onFailure { ctx.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) } }) {
            Text(stringResource(R.string.health_settings))
        }
    }
}

@Composable fun GoalEditor(goals: Map<String,Int>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var value by remember(goals) { mutableStateOf(goalAt(LocalDate.now().toString(), goals).toString()) }
    Panel {
        OutlinedTextField(value, { value = it }, label = { Text(stringResource(R.string.goal)) },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Button({
            val n = validGoal(value) ?: return@Button
            scope.launch {
                StepDatabase.open(context).archive().goal(Goal(LocalDate.now().toString(), n, System.currentTimeMillis()))
            }
        }, enabled = validGoal(value) != null) { Text(stringResource(R.string.save)) }
        goals.forEach { (day, n) -> Text(LocalDate.parse(day).format(dateFormat) + " · " + number(n.toLong())) }
    }
}

@Composable fun Diagnostics(rows: List<Reading>, prefs: Preferences) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Panel {
        TextButton({ open = !open }) { Text(stringResource(R.string.diagnosis)) }
        if (open) {
            val jobs by remember { androidx.work.WorkManager.getInstance(ctx).getWorkInfosForUniqueWorkFlow("daily-sync") }.collectAsState(emptyList())
            fun stamp(ms: Long?) = ms?.takeIf { it < Long.MAX_VALUE }?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm",swiss)) } ?: "–"
            val access = listOf(READ,HISTORY,BACKGROUND).map { stringResource(if (ctx.allowed(it)) R.string.yes else R.string.no) }
            Text(stringResource(R.string.access,access[0],access[1],access[2]))
            Text(stringResource(R.string.last,stamp(prefs[success])))
            Text(stringResource(R.string.next_sync,stamp(jobs.firstOrNull { !it.state.isFinished }?.nextScheduleTimeMillis)))
            Text(stringResource(R.string.last_backup,stamp(prefs[longPreferencesKey("backup")])) + " · " + (prefs[stringPreferencesKey("backupError")] ?: "–"))
            val sensor = ctx.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            Text(stringResource(R.string.status, Build.MODEL, SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
                stringResource(if (sensor == null) R.string.no else R.string.yes), prefs[sourceNames] ?: "–",
                rows.firstOrNull()?.day ?: "–", rows.lastOrNull()?.day ?: "–", rows.distinctBy { it.day }.size,
                rows.size, ctx.getDatabasePath("steps.db").length()/1024, prefs[failure] ?: "–"))
        }
    }
    Panel {
        Text(stringResource(R.string.privacy_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.privacy))
        Text(stringResource(R.string.licences))
    }
}
