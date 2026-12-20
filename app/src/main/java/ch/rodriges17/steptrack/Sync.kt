package ch.rodriges17.steptrack

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.room.withTransaction
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import java.time.*

val success = longPreferencesKey("success")
val failure = stringPreferencesKey("failure")
val firstAccess = stringPreferencesKey("firstAccess")
val sourceNames = stringPreferencesKey("sources")
val progress = MutableStateFlow("")
val archiveLock = Mutex()

suspend fun Context.refresh(full: Boolean = false): Boolean {
    if (!allowed(READ) || !archiveLock.tryLock()) return false
    try {
        val prefs = store.data.first()
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val today = now.atZone(zone).toLocalDate()
        val first = prefs[firstAccess] ?: today.toString().also { date ->
            store.edit { it[firstAccess] = date }
        }
        val earliest = if (allowed(HISTORY)) LocalDate.of(1970,1,1) else LocalDate.parse(first).minusDays(30)
        val last = prefs[success]?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        var day = if (full || last == null) earliest else maxOf(earliest,
            LocalDate.parse(resumeDay(last.toString(), today.toString())))
        if (allowed(HISTORY) && (full || last == null)) {
            day = minOf(earliestStep(now)?.atZone(zone)?.toLocalDate() ?: today, today.minusDays(7))
        }
        val db = StepDatabase.open(this)
        val dao = db.archive()
        val blocks = dao.exclusions()
        val sources = mutableSetOf<String>()
        while (day <= today) {
            val next = minOf(day.plusDays(7), today.plusDays(1))
            if (last == null || full) progress.value = day.format(dateFormat)
            val from = day.atStartOfDay(zone).toInstant()
            val until = minOf(now, next.atStartOfDay(zone).toInstant())
            if (from >= until) break
            val result = buckets(from, until)
            ensureActiveRead()
            db.withTransaction {
                val old = dao.range(from.toEpochMilli(), until.toEpochMilli()).associateBy { it.utc }
                val changes = result.mapNotNull { b ->
                    val start = b.startTime.toEpochMilli()
                    val prev = old[start]
                    val count = corrected(prev?.steps, b.get(metric)) ?: return@mapNotNull null
                    if (prev?.steps == count) return@mapNotNull null
                    val supplied = b.getZoneOffset(metric)
                    val offset = prev?.offset ?: (supplied ?: zone.rules.getOffset(b.startTime)).totalSeconds
                    val local = prev?.day ?: b.startTime.atOffset(ZoneOffset.ofTotalSeconds(offset)).toLocalDate().toString()
                    if (blocks.any { local in it.first..it.last }) return@mapNotNull null
                    if (android.os.ext.SdkExtensions.getExtensionVersion(android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) >= 10)
                        b.getDataOrigins(metric)?.forEach { sources.add(it.packageName) }
                    Reading(start, minOf(b.endTime, until).toEpochMilli(), local, offset,
                        prev?.inferred ?: (supplied == null), count, now.toEpochMilli())
                }
                dao.save(changes)
            }
            day = next
        }
        store.edit {
            it[success] = now.toEpochMilli()
            it.remove(failure)
            it[errors] = 0
            if (sources.isNotEmpty()) it[sourceNames] = sources.joinToString()
        }
        checkGoals()
        return true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val p = store.edit { it[failure] = e.javaClass.simpleName; it[errors] = (it[errors] ?: 0) + 1 }
        if ((p[errors] ?: 0) >= 2) sendNotice(5)
        return false
    } finally {
        progress.value = ""
        archiveLock.unlock()
    }
}

private suspend fun Context.ensureActiveRead() {
    currentCoroutineContext().ensureActive()
    check(allowed(READ))
}
