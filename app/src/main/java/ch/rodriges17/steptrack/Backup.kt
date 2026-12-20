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

private fun JSONArray.items() = List(length()) { getJSONArray(it) }
fun decode(bytes: ByteArray): Snapshot {
    val obj = JSONObject(String(bytes,Charsets.UTF_8))
    require(obj.getInt("version") == 1)
    val rows = obj.getJSONArray("rows").items().map {
        Reading(it.getLong(0),it.getLong(1),it.getString(2),it.getInt(3),it.getBoolean(4),it.getLong(5),it.getLong(6))
            .also { r ->
                require(r.steps >= 0 && r.endUtc > r.utc && r.endUtc-r.utc <= 900000 &&
                    r.local().toLocalDate().toString() == r.day)
            }
    }
    require(rows.distinctBy { it.utc }.size == rows.size)
    val goals = obj.getJSONArray("goals").items().map {
        Goal(LocalDate.parse(it.getString(0)).toString(),it.getInt(1),it.getLong(2)).also { g -> require(g.amount > 0) }
    }
    val exclusions = obj.getJSONArray("excluded").items().map {
        Exclusion(it.getString(0),it.getString(1)).also { x -> require(validRange(x.first,x.last)) }
    }
    val settings = obj.getJSONObject("settings")
    require(settings.optInt("theme",0) in 0..2)
    return Snapshot(rows,goals,exclusions,settings)
}

suspend fun Context.restore(data: Snapshot, replace: Boolean, password: CharArray) = archiveLock.withLock {
    val before = snapshot()
    val copy = java.io.File(noBackupFilesDir,"before-import.stb")
    val temp = java.io.File(noBackupFilesDir,"before-import.tmp")
    temp.writeBytes(seal(before.encode(),password))
    check(temp.renameTo(copy))
    val db = StepDatabase.open(this)
    val dao = db.archive()
    val existing = if (replace) emptyMap() else before.rows.associateBy { it.utc }
    val goals = if (replace) emptyMap() else before.goals.associateBy { it.day }
    val blocks = (if (replace) data.exclusions else data.exclusions + before.exclusions)
        .groupBy { it.first }.map { (_, group) -> group.maxBy { it.last } }
    db.withTransaction {
        if (replace) {
            dao.erase("0001-01-01","9999-12-31")
            dao.clearGoals()
            dao.clearBlocks()
        }
        blocks.forEach { dao.block(it); dao.erase(it.first,it.last) }
        dao.save(data.rows.filter { r ->
            importNewer(existing[r.utc]?.changed,r.changed) && blocks.none { r.day in it.first..it.last }
        })
        data.goals.filter { importNewer(goals[it.day]?.changed,it.changed) }.forEach { dao.goal(it) }
        store.edit { prefs ->
            if (replace) {
                prefs.remove(themeKey); prefs.remove(motionKey); prefs.remove(daily)
                prefs.remove(success)
                prefs.asMap().keys.filter { it.name.startsWith("notify_") || it.name == "time" }.forEach { prefs.remove(it) }
            }
            val s = data.settings
            for (k in s.keys()) {
                if (!replace && prefs.asMap().keys.any { it.name == k }) continue
                when {
                    k == "theme" -> prefs[themeKey] = s.getInt(k)
                    k == "time" -> prefs[stringPreferencesKey(k)] = LocalTime.parse(s.getString(k)).toString()
                    k == "motion" || k == "daily" || k.startsWith("notify_") -> prefs[booleanPreferencesKey(k)] = s.getBoolean(k)
                }
            }
        }
    }
    schedule(store.data.first()[daily] == true)
    planReminder()
}
