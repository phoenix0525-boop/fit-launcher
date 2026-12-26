package tw.fitcar.launcher.parking

/** Public GPS fix threshold; a stop estimate is not proof of gear or ignition. */
object ParkingCapturePolicy {
    fun allows(idle: Boolean, durationStoppedMs: Long, ageMs: Long, accuracyM: Float?, speedKmh: Float?,
        distanceM: Double, providerReady: Boolean): Boolean =
        providerReady && ageMs in 0 until 5_000 && (accuracyM ?: -1f) in 0f..25f &&
            (speedKmh ?: -1f) in 0f..1f &&
            durationStoppedMs >= (if (idle) 180_000L else 3_000L) &&
            (!idle || distanceM >= 100.0)
}
