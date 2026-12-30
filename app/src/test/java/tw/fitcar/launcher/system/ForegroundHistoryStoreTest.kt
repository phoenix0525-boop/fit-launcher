package tw.fitcar.launcher.system

import org.junit.Assert.*
import org.junit.Test

class ForegroundHistoryStoreTest {
    @Test fun fifoAndConsecutiveDuplicates() {
        val s = ForegroundHistoryStore()
        s.record("not-enabled", 1L)
        assertTrue(s.snapshot().isEmpty())
        s.setEnabled(true)
        (1..11).forEach { s.record("pkg.$it", it.toLong()) }
        s.record("pkg.11", 12L)
        assertEquals(10, s.snapshot().size)
        assertEquals("pkg.2", s.snapshot().first().packageName)
        assertEquals(11L, s.snapshot().last().timestampMs)
        val json = s.snapshotArray().getJSONObject(0)
        assertEquals("pkg.2", json.getString("packageName"))
        assertEquals(2L, json.getLong("timestampMs"))
        assertEquals(2, json.length())
        s.clear()
        assertTrue(s.snapshot().isEmpty())
        s.record("pkg.test", 13L); assertEquals(1, s.snapshot().size)
        s.setEnabled(false); assertTrue(s.snapshot().isEmpty())
    }
}
