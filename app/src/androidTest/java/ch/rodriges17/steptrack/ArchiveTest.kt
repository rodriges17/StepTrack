package ch.rodriges17.steptrack

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class ArchiveTest {
    private val start = Instant.parse("2026-10-25T00:00:00Z").toEpochMilli()
    private val first = Reading(start,start+900000,"2026-10-25",7200,false,8000,1)
    private val second = first.copy(utc=start+3600000,endUtc=start+4500000,offset=3600,steps=0)
    @Test fun correctedIntervalsAndRepeatedHoursPersist() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "archive-test-" + java.util.UUID.randomUUID()
        suspend fun withDb(block: suspend (StepDatabase) -> Unit) {
            val db = Room.databaseBuilder(context,StepDatabase::class.java,name).build()
            try { block(db) } finally { db.close() }
        }
        try {
            withDb { db ->
                val dao = db.archive()
                dao.save(listOf(first,second))
                repeat(2) { dao.save(listOf(first.copy(steps=8500))) }
            }
            withDb { db ->
                val rows = db.archive().readings().first()
                assertEquals(listOf(8500L,0L),rows.map { it.steps })
                assertEquals(listOf(2,2),rows.map { it.local().hour })
                assertEquals(8500L,rows.sumOf { it.steps })
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun fullSnapshotRoundTrip() {
        val original = Snapshot(listOf(first,second),listOf(Goal("2026-10-01",7000,1)),
            listOf(Exclusion("2026-10-02","2026-10-03")),JSONObject().put("theme",2))
        val bytes = seal(original.encode(),"synthetic".toCharArray())
        val copy = decode(unseal(bytes,"synthetic".toCharArray()))
        assertEquals(original.rows,copy.rows)
        assertEquals(original.goals,copy.goals)
        assertEquals(original.exclusions,copy.exclusions)
        assertEquals(2,copy.settings.getInt("theme"))
    }
}
