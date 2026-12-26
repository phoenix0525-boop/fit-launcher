package tw.fitcar.launcher.parking

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import tw.fitcar.launcher.nav.PlaceCoordinates

data class ParkingMemory(
    val timestampMs: Long, val lat: Double, val lng: Double,
    val nearbyAddress: String? = null, val tripDistanceKm: Double = 0.0,
    val tripDurationSec: Long = 0L,
) {
    fun valid() = timestampMs > 0 && PlaceCoordinates.from(lat, lng) != null &&
        tripDistanceKm.isFinite() && tripDistanceKm >= 0 && tripDurationSec >= 0
}

/** Personal on-device JSON, separate from debug buffers and exported settings. */
class ParkingMemoryStore(private val file: File) {
    @Synchronized fun all(): List<ParkingMemory> = read()
    @Synchronized fun record(item: ParkingMemory): List<ParkingMemory> {
        val previous = read()
        if (!item.valid()) return previous
        val next = (previous.filterNot { it.timestampMs == item.timestampMs } + item).takeLast(MAX)
        write(next)
        return next
    }
    @Synchronized fun updateAddress(timestampMs: Long, address: String): List<ParkingMemory> {
        val before = read()
        val next = before.map { if (it.timestampMs == timestampMs) it.copy(nearbyAddress = address.take(160)) else it }
        if (next != before) write(next)
        return next
    }
    @Synchronized fun clear() { write(emptyList()) }
    private fun read(): List<ParkingMemory> = runCatching {
        if (!file.isFile || file.length() > 32_768) return@runCatching emptyList()
        val a = JSONArray(file.readText())
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            ParkingMemory(o.optLong("timestampMs"), o.optDouble("lat"), o.optDouble("lng"),
                o.optString("nearbyAddress").takeIf { !o.isNull("nearbyAddress") && it.isNotBlank() },
                o.optDouble("tripDistanceKm", 0.0), o.optLong("tripDurationSec", 0))
                .takeIf { it.valid() }
        }.takeLast(MAX)
    }.getOrDefault(emptyList())
    private fun write(items: List<ParkingMemory>) {
        val json = JSONArray()
        items.forEach { i -> json.put(JSONObject().put("timestampMs", i.timestampMs).put("lat", i.lat)
            .put("lng", i.lng).put("nearbyAddress", i.nearbyAddress ?: JSONObject.NULL)
            .put("tripDistanceKm", i.tripDistanceKm).put("tripDurationSec", i.tripDurationSec)) }
        file.parentFile?.mkdirs()
        val staging = File(file.parentFile, file.name + ".tmp")
        staging.writeText(json.toString())
        try { java.nio.file.Files.move(staging.toPath(), file.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
        catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            java.nio.file.Files.move(staging.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
    }
    companion object { const val MAX = 5 }
}
