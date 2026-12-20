package ch.rodriges17.steptrack

import android.Manifest
import android.app.*
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.*
import androidx.work.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.*

private const val POST = Manifest.permission.POST_NOTIFICATIONS
private const val CHANNEL = "steptrack"
private const val EVENING = "evening"
private val labels = listOf(R.string.notifications,R.string.reached,R.string.record,R.string.reminder,
    R.string.backup_failure,R.string.sync_failure)
private fun notice(id: Int) = booleanPreferencesKey("notify_$id")
private val timeKey = stringPreferencesKey("time")
val errors = intPreferencesKey("errors")

suspend fun Context.planReminder() {
    val prefs = store.data.first()
    val work = WorkManager.getInstance(this)
    if (prefs[notice(0)] != true || prefs[notice(3)] != true || !allowed(POST)) {
        work.cancelUniqueWork(EVENING)
        return
    }
    val now = ZonedDateTime.now()
    var next = now.with(LocalTime.parse(prefs[timeKey] ?: "19:00"))
    if (next <= now) next = next.plusDays(1)
    work.enqueueUniquePeriodicWork(EVENING,ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
        PeriodicWorkRequestBuilder<EveningWorker>(Duration.ofDays(1)).setInitialDelay(Duration.between(now,next)).build())
}

@Composable fun Notices(prefs: Preferences) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    fun toggle(index: Int, on: Boolean) {
        scope.launch {
            ctx.store.edit { it[notice(index)] = on }
            if (index == 0 || index == 3) ctx.planReminder()
        }
    }
    val grant = rememberLauncherForActivityResult(RequestPermission()) { toggle(0,it) }
    Panel {
        labels.forEachIndexed { i,id ->
            val master = prefs[notice(0)] == true && ctx.allowed(POST)
            Row {
                Text(stringResource(id),Modifier.weight(1f))
                Switch(if (i == 0) master else prefs[notice(i)] == true,{ on ->
                    if (i == 0 && on && !ctx.allowed(POST)) grant.launch(POST) else toggle(i,on)
                },enabled = i == 0 || master)
            }
        }
        var time by remember { mutableStateOf(prefs[timeKey] ?: "19:00") }
        val valid = time.length == 5 && runCatching { LocalTime.parse(time) }.isSuccess
        OutlinedTextField(time,{ time = it },label = { Text(stringResource(R.string.time)) },isError = !valid)
        TextButton({ scope.launch { ctx.store.edit { it[timeKey] = time }; ctx.planReminder() } },
            enabled = valid && time != prefs[timeKey]) { Text(stringResource(R.string.save)) }
    }
}

suspend fun Context.sendNotice(id: Int) {
    val date = LocalDate.now().toString()
    val sent = stringPreferencesKey("sent$id")
    val p = store.data.first()
    if (!announce(p[notice(0)] == true,p[notice(id)] == true,allowed(POST),p[sent] == date)) return
    val manager = getSystemService(NotificationManager::class.java) ?: return
    if (checkSelfPermission(POST) != PackageManager.PERMISSION_GRANTED || !manager.areNotificationsEnabled()) return
    manager.createNotificationChannel(NotificationChannel(CHANNEL,getString(R.string.app_name),NotificationManager.IMPORTANCE_DEFAULT))
    val notification = Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.step_mono)
        .setContentTitle(getString(R.string.app_name)).setContentText(getString(labels[id]))
        .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).build()
    manager.notify(id,notification)
    store.edit { it[sent] = date }
}

suspend fun Context.checkGoals(evening: Boolean = false) {
    val p = store.data.first()
    if (p[notice(0)] != true || !allowed(POST)) return
    val dao = StepDatabase.open(this).archive()
    val goals = dao.goals().first().associate { it.day to it.amount }
    if (goals.isEmpty()) return
    val today = LocalDate.now().toString()
    val counts = dao.readings().first().groupBy { it.day }.mapValues { it.value.sumOf { r -> r.steps } }
    val n = counts[today] ?: return
    if (n >= goalAt(today,goals)) sendNotice(1) else if (evening) sendNotice(3)
    val best = counts.filterKeys { it < today }.values.maxOrNull()
    if (best != null && n > best) sendNotice(2)
}
class EveningWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx,params) {
    override suspend fun doWork(): Result = with(applicationContext) {
        val p = store.data.first()
        if (p[notice(0)] == true && p[notice(3)] == true && allowed(POST) &&
            LocalTime.now() >= LocalTime.parse(p[timeKey] ?: "19:00")) {
            if (p[daily] == true && allowed(BACKGROUND) && allowed(READ)) refresh()
            checkGoals(true)
        }
        Result.success()
    }
}
