package tw.fitcar.launcher.parking

import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class ParkingMemoryStoreTest {
    @get:Rule val temp = TemporaryFolder()
    @Test fun fifoFivePersistsAndClearWorks() {
        val f = temp.newFile("parking.json")
        val s = ParkingMemoryStore(f)
        (1L..6L).forEach { s.record(ParkingMemory(it, 24.0, 121.0, tripDistanceKm = 2.0, tripDurationSec = 100)) }
        assertEquals(listOf(2L,3L,4L,5L,6L), ParkingMemoryStore(f).all().map { it.timestampMs })
        s.updateAddress(6L, "測試路1號")
        assertEquals("測試路1號", s.all().last().nearbyAddress)
        s.clear()
        assertTrue(s.all().isEmpty())
    }
    @Test fun explicitStopDoesNotRequireLongIdleButRejectsMovingOrStaleGps() {
        assertTrue(ParkingCapturePolicy.allows(false, 4_000L, 0L, 10f, 0f, 25.0, true))
        assertFalse(ParkingCapturePolicy.allows(false, 4_000L, 5_000L, 10f, 0f, 25.0, true))
        assertFalse(ParkingCapturePolicy.allows(false, 4_000L, 0L, 10f, 12f, 25.0, true))
        assertFalse(ParkingCapturePolicy.allows(false, 2_000L, 0L, 10f, 0f, 25.0, true))
        assertFalse(ParkingCapturePolicy.allows(true, 120_000L, 0L, 10f, 0f, 200.0, true))
        assertFalse(ParkingCapturePolicy.allows(true, 180_000L, 0L, 10f, 0f, 50.0, true))
        assertTrue(ParkingCapturePolicy.allows(true, 180_000L, 0L, 10f, 0f, 200.0, true))
    }
    @Test fun excludesInvalidCoordinates() {
        val s = ParkingMemoryStore(temp.newFile("parking-invalid.json"))
        listOf(0.0 to 0.0, 91.0 to 121.0, 23.0 to 181.0, Double.NaN to 121.0,
            23.0 to Double.POSITIVE_INFINITY).forEach {
            assertTrue(s.record(ParkingMemory(1, it.first, it.second)).isEmpty())
        }
    }
}
