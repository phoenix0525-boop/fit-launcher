package tw.fitcar.launcher.system
import org.junit.Assert.*
import org.junit.Test
class GpsStateTest {
    private val fix = GpsState(permission = true, providerEnabled = true, latitude = 25.0, longitude = 121.5, fixElapsed = 1000)
    @Test fun stationaryFixDoesNotNeedSpeedToPositionMap() { assertTrue(fix.hasRecentPosition(2000)) }
    @Test fun staleOrFutureFixCannotBeCurrentVehiclePosition() {
        assertFalse(fix.hasRecentPosition(11000))
        assertFalse(fix.hasRecentPosition(500))
    }
    @Test fun speedFreshnessRejectsFutureStaleDisabledAndInvalidSpeed() {
        val moving = fix.copy(speedKmh = 50f)
        assertTrue(moving.isFresh(1000)); assertTrue(moving.isFresh(5999))
        assertFalse(moving.isFresh(999)); assertFalse(moving.isFresh(6000))
        assertFalse(moving.copy(permission = false).isFresh(2000))
        assertFalse(moving.copy(providerEnabled = false).isFresh(2000))
        assertFalse(moving.copy(speedKmh = Float.NaN).isFresh(2000))
        assertFalse(moving.copy(speedKmh = -1f).isFresh(2000))
        val cleared = moving.withoutFix()
        assertFalse(cleared.isFresh(2000)); assertFalse(cleared.hasRecentPosition(2000))
        assertNull(cleared.speedKmh); assertNull(cleared.latitude); assertEquals(0L, cleared.fixElapsed)
    }
    @Test fun permissionAndGpsMustBeEnabled() {
        assertFalse(fix.copy(permission = false).hasRecentPosition(2000))
        assertFalse(fix.copy(providerEnabled = false).hasRecentPosition(2000))
    }
}
