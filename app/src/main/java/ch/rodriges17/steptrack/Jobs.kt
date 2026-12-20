package ch.rodriges17.steptrack

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.work.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

val daily = booleanPreferencesKey("daily")
private const val JOB = "daily-sync"
fun Context.schedule(enabled: Boolean) {
    val wm = WorkManager.getInstance(this)
    if (canSchedule(enabled, allowed(READ), allowed(BACKGROUND))) {
        wm.enqueueUniquePeriodicWork(JOB, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.DAYS).build())
    } else wm.cancelUniqueWork(JOB)
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = with(applicationContext) {
        if (!canSchedule(store.data.first()[daily] == true, allowed(READ), allowed(BACKGROUND))) {
            schedule(false)
            Result.success()
        } else if (refresh()) Result.success() else Result.retry()
    }
}
