package ch.rodriges17.steptrack
import org.junit.Assert.*
import org.junit.Test

class ReadTest {
    @Test fun onlyProviderTotalsAreCounted() {
        assertNull(total(false, listOf(500L)))
        assertNull(total(true, emptyList()))
        assertEquals(0L, total(true, listOf(0L, null)))
        assertEquals(8500L, total(true, listOf(8000L, 500L)))
    }
    @Test fun zurichClockChanges() {
        val zone = java.time.ZoneId.of("Europe/Zurich")
        assertEquals(92, slots(java.time.LocalDate.parse("2026-03-29"), zone))
        assertEquals(100, slots(java.time.LocalDate.parse("2026-10-25"), zone))
    }
    @Test fun gapAndCorrections() {
        assertEquals("2026-11-13", resumeDay("2026-11-20", "2026-12-20"))
        assertEquals(8500L, corrected(8000, 8500))
        assertEquals(8500L, corrected(8500, null))
        assertEquals(0L, corrected(8500, 0))
    }
    @Test fun backgroundRequiresBothGrants() {
        assertFalse(canSchedule(true, true, false))
        assertFalse(canSchedule(false, true, true))
        assertTrue(canSchedule(true, true, true))
    }
    @Test fun firstGoalIsRetroactive() {
        val goals = mapOf("2026-11-01" to 10000, "2026-12-01" to 7000)
        assertEquals(10000, goalAt("2026-09-01", goals))
        assertEquals(7000, goalAt("2026-12-01", goals))
        assertNull(validGoal("0"))
        assertNull(validGoal("1.5"))
    }
    @Test fun overTarget() {
        assertEquals(125L, percent(12500, 10000))
        assertEquals("2’500", number(2500))
    }
    @Test fun openTodayKeepsRun() {
        val d = java.time.LocalDate.parse("2026-12-20")
        val data = (1L..3).associate { d.minusDays(it) to 10000L }
        assertEquals(3, runs(data, emptyMap(), d).first?.length)
        assertEquals(4, runs(data + (d to 10000L), emptyMap(), d).first?.length)
        assertEquals(10000L, mean(data.values))
        assertEquals(5000L, mean(listOf(10000L,0L)))
    }
    @Test fun touchReadsCumulative() {
        assertEquals(listOf(5L, null, 5L, 12L), cumulative(listOf(5, null, 0, 7)))
    }
    @Test fun februaryAndIsoWeek() {
        val d = java.time.LocalDate.parse("2024-02-11")
        assertEquals(29, period(d, 2).count())
        assertEquals("2025-12-29", period(java.time.LocalDate.parse("2026-01-01"),1).first().toString())
    }
    @Test fun yearsPreserveGaps() {
        val data = mapOf(java.time.LocalDate.parse("2024-01-01") to 0L, java.time.LocalDate.parse("2026-12-01") to 8000L)
        assertEquals(listOf(0L,null,8000L), grouped(data, 4, data.keys.last()).values.toList())
    }
    @Test fun averageExcludesToday() {
        val today = java.time.LocalDate.parse("2026-12-20")
        val data = listOf(2000L,12000L,8000L,10000L).mapIndexed { i,n -> today.minusDays(i.toLong()) to n }.toMap()
        val summary = summary(data, today, emptyMap())
        assertEquals(32000L, summary.sum)
        assertEquals(10000L, summary.average)
        assertEquals(2, summary.reached)
    }
    @Test fun calendarDistinguishesNoReading() {
        assertEquals("–", calendarMark(null,10000))
        assertEquals("0", calendarMark(0L,10000))
        assertEquals("✓", calendarMark(10000L,10000))
    }
    @Test fun recordsExcludeCurrentMonth() {
        val d = java.time.LocalDate.parse("2026-12-20")
        assertEquals(7000L, record(mapOf(d to 12000L, d.minusMonths(1) to 7000L),d,2)?.second)
    }
    @Test fun activityIncludesZero() {
        assertEquals(listOf(200L,null,0L), pattern(listOf(0 to 400L,0 to 0L,2 to 0L),3))
    }
    @Test fun exclusionIsInclusive() {
        assertFalse(validRange("2026-02-30","2026-03-01"))
        assertFalse(validRange("2026-03-01","2026-02-01"))
        assertTrue(validRange("2026-03-01","2026-03-01"))
    }
    @Test fun allCsvLevelsPreserveTotal() {
        val d = java.time.OffsetDateTime.parse("2026-12-14T00:00:00+01:00")
        val sample = (0..6).map { d.plusDays(it.toLong()) to if (it == 6) 7155L else 10000L }
        repeat(6) { assertEquals(67155L, exportGroups(sample,it).values.sum()) }
    }
    @Test fun encryptedRoundTrip() {
        val bytes = "synthetic".toByteArray()
        val backup = seal(bytes,"demo".toCharArray())
        assertArrayEquals(bytes,unseal(backup,"demo".toCharArray()))
        assertTrue(runCatching { unseal(backup,"wrong".toCharArray()) }.isFailure)
        backup[backup.lastIndex] = 1.toByte().let { (backup.last().toInt() xor it.toInt()).toByte() }
        assertTrue(runCatching { unseal(backup,"demo".toCharArray()) }.isFailure)
    }
    @Test fun localWinsTies() {
        assertFalse(importNewer(7L,7L))
        assertTrue(importNewer(null,1L))
        assertTrue(importNewer(7L,8L))
    }
    @Test fun rotateOnlyAfterSuccess() {
        val ids = (1..6).map { it.toString() }
        assertEquals(listOf("1"), expired(ids,true))
        assertTrue(expired(ids,false).isEmpty())
    }
    @Test fun notificationGate() {
        assertFalse(announce(false,true,true,false))
        assertFalse(announce(true,true,false,false))
        assertFalse(announce(true,true,true,true))
        assertFalse(announce(true,false,true,false))
        assertTrue(announce(true,true,true,false))
    }
    @Test fun compareOnlyCommonDaysForShorterMonth() {
        val today = java.time.LocalDate.parse("2026-03-31")
        val (now,prev) = compareDates(today,today,2)
        assertEquals(28,now.size)
        assertEquals(28,prev.size)
        assertEquals("2026-03-28",now.last().toString())
    }
}
