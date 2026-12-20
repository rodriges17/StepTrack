package ch.rodriges17.steptrack

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.*
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import org.json.*
import java.time.*

val backupDate = longPreferencesKey("backup")
val backupError = stringPreferencesKey("backupError")
data class Snapshot(val rows: List<Reading>, val goals: List<Goal>, val exclusions: List<Exclusion>,
    val settings: JSONObject) {
    fun encode(): ByteArray {
        val obj = JSONObject().put("version",1).put("settings",settings)
        val r = JSONArray()
        rows.forEach { r.put(JSONArray(listOf(it.utc,it.endUtc,it.day,it.offset,it.inferred,it.steps,it.changed))) }
        val g = JSONArray()
        goals.forEach { g.put(JSONArray(listOf(it.day,it.amount,it.changed))) }
        val x = JSONArray()
        exclusions.forEach { x.put(JSONArray(listOf(it.first,it.last))) }
        return obj.put("rows",r).put("goals",g).put("excluded",x).toString().toByteArray()
    }
}
suspend fun Context.snapshot(): Snapshot {
    val dao = StepDatabase.open(this).archive()
    val p = store.data.first()
    val settings = JSONObject()
    p.asMap().forEach { (k,v) ->
        if (k.name in listOf("theme","motion","daily","time") || k.name.startsWith("notify_")) settings.put(k.name,v)
    }
    return Snapshot(dao.readings().first(),dao.goals().first(),dao.exclusions(),settings)
}

suspend fun Context.writeBackup(uri: Uri, password: CharArray) {
    val data = archiveLock.withLock { snapshot() }
    val bytes = seal(data.encode(),password)
    checkNotNull(contentResolver.openOutputStream(uri,"wt")).use { it.write(bytes) }
    check(checkNotNull(contentResolver.openInputStream(uri)).use { it.readBytes() }.contentEquals(bytes))
    store.edit { it[backupDate] = System.currentTimeMillis(); it.remove(backupError) }
}
