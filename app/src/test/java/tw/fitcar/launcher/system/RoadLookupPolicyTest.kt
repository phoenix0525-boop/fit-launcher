package tw.fitcar.launcher.system

import org.junit.Assert.*
import org.junit.Test

class RoadLookupPolicyTest {
    @Test fun requiresBothMovementAndElapsedTime() {
        assertTrue(RoadLookupPolicy.shouldLookup(false, 0, 0f))
        assertFalse(RoadLookupPolicy.shouldLookup(true, 14_999, 51f))
        assertFalse(RoadLookupPolicy.shouldLookup(true, 15_000, 50f))
        assertTrue(RoadLookupPolicy.shouldLookup(true, 15_000, 50.1f))
        assertFalse(RoadLookupPolicy.shouldLookup(true, 20_000, Float.NaN))
    }
}
