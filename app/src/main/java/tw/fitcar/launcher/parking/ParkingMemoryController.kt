package tw.fitcar.launcher.parking

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import tw.fitcar.launcher.system.GpsSpeed
import tw.fitcar.launcher.system.TripMeter
import tw.fitcar.launcher.system.Trip
import java.io.File

/** GPS can only suggest a stop, not prove the gear or ignition state. No background location permission. */
object ParkingMemoryController {
    private val _items = MutableStateFlow<List<ParkingMemory>>(emptyList())
    val items = _items.asStateFlow()
    private var store: ParkingMemoryStore? = null
    private var capturedStop: Long? = null
    @Synchronized fun initialize(context: Context) {
        if (store == null) {
            store = ParkingMemoryStore(File(context.noBackupFilesDir, "parking_memory.json"))
            _items.value = store?.all().orEmpty()
        }
    }
    /** Fresh accurate stationary fixes required even for screen-off/shutdown. Idle path also requires prior movement. */
    @Synchronized fun capture(context: Context, idle: Boolean): ParkingMemory? {
        initialize(context)
        val gps = GpsSpeed.state.value
        val now = SystemClock.elapsedRealtime()
        val trip = TripMeter.state.value
        val stop = gps.stoppedSinceElapsed ?: return null
        if (!gps.hasRecentPosition(now) || !ParkingCapturePolicy.allows(idle,
                gps.fixElapsed - stop, now - gps.fixElapsed, gps.accuracyM, gps.speedKmh,
                trip.distanceM, gps.permission && gps.providerEnabled)) return null
        if (capturedStop == stop || (gps.speedKmh ?: -1f) !in 0f..1f) return null
        val lat = gps.latitude ?: return null
        val lng = gps.longitude ?: return null
        // Prevent repeated records after Activity restarts while still in the same stop.
        val last = _items.value.lastOrNull()
        if (last != null && (System.currentTimeMillis() - last.timestampMs) in 0..300_000L &&
            Trip.distanceM(last.lat, last.lng, lat, lng) < 50.0) return null
        val entry = ParkingMemory(System.currentTimeMillis(), lat, lng, null, trip.distanceM / 1000,
            Trip.elapsedMs(trip, now) / 1000)
        if (!entry.valid()) return null
        return runCatching {
            _items.value = store!!.record(entry)
            capturedStop = stop
            entry
        }.getOrNull()
    }
    /** 使用者主動清除全部停車紀錄（僅本機檔案）。 */
    @Synchronized fun clearAll(context: Context) {
        initialize(context)
        runCatching { store?.clear() }
        _items.value = emptyList()
        capturedStop = null
    }
    @Synchronized fun updateAddress(timestampMs: Long, label: String) {
        runCatching { _items.value = store?.updateAddress(timestampMs, label).orEmpty() }
    }
}
