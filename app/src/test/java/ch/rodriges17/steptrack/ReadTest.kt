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
}
