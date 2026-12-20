package ch.rodriges17.steptrack

import android.content.Context
import android.content.pm.PackageManager
import android.health.connect.*
import android.health.connect.datatypes.StepsRecord
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import java.time.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

const val READ = "android.permission.health.READ_STEPS"
const val HISTORY = "android.permission.health.READ_HEALTH_DATA_HISTORY"
const val BACKGROUND = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"
fun Context.allowed(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Text(stringResource(R.string.privacy)) }
    }
}

typealias Bucket = AggregateRecordsGroupedByDurationResponse<Long>
val metric = StepsRecord.STEPS_COUNT_TOTAL

suspend fun Context.buckets(start: Instant, end: Instant): List<Bucket> {
    check(allowed(READ))
    val client = checkNotNull(getSystemService(HealthConnectManager::class.java))
    val range = TimeInstantRangeFilter.Builder().setStartTime(start).setEndTime(end).build()
    val request = AggregateRecordsRequest.Builder<Long>(range).addAggregationType(metric).build()
    return suspendCancellableCoroutine { continuation ->
        client.aggregateGroupByDuration(request, Duration.ofMinutes(15), mainExecutor,
            object : OutcomeReceiver<List<Bucket>, HealthConnectException> {
                override fun onResult(result: List<Bucket>) = continuation.resume(result)
                override fun onError(error: HealthConnectException) = continuation.resumeWithException(error)
            })
    }
}

// Read only the earliest timestamp. Step counts always come from the aggregate API.
suspend fun Context.earliestStep(end: Instant): Instant? {
    check(allowed(READ) && allowed(HISTORY))
    val client = checkNotNull(getSystemService(HealthConnectManager::class.java))
    val request = ReadRecordsRequestUsingFilters.Builder(StepsRecord::class.java)
        .setTimeRangeFilter(TimeInstantRangeFilter.Builder().setStartTime(Instant.EPOCH).setEndTime(end).build())
        .setPageSize(1).setAscending(true).build()
    return suspendCancellableCoroutine { c ->
        client.readRecords(request,mainExecutor,object : OutcomeReceiver<ReadRecordsResponse<StepsRecord>,HealthConnectException> {
            override fun onResult(result: ReadRecordsResponse<StepsRecord>) = c.resume(result.records.firstOrNull()?.startTime)
            override fun onError(error: HealthConnectException) = c.resumeWithException(error)
        })
    }
}
