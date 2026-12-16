package tw.fitcar.launcher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeComfortTest {
    @Test fun stationaryGateRejectsStaleMissingAndCreepingGps() {
        assertEquals(null, StationaryGuard.updateSince(1_000, 120_000, 121_000, null, 5f))
        assertEquals(null, StationaryGuard.updateSince(1_000, 120_000, 121_000, 1.5f, 5f))
        assertEquals(null, StationaryGuard.updateSince(1_000, 120_000, 121_000, 0f, 26f))
        assertEquals(121_000L, StationaryGuard.updateSince(1_000, 110_000, 121_000, 0f, 5f))
        assertEquals(1_000L, StationaryGuard.updateSince(1_000, 120_000, 121_000, 0f, 5f))
        assertFalse(StationaryGuard.allows(null, 121_000, 122_000, true))
        assertFalse(StationaryGuard.allows(60_000, 121_000, 122_000, true))
        assertFalse(StationaryGuard.allows(1_000, 121_000, 126_000, true))
        assertFalse(StationaryGuard.allows(1_000, 121_000, 122_000, false))
        assertFalse(StationaryGuard.allows(1_000, 121_000, 122_000, true, 180_000))
        assertTrue(StationaryGuard.allows(1_000, 121_000, 122_000, true))
    }

    @Test fun sleepNeedsParkedIdleVisibleAndEnabled() {
        val five = 5 * 60_000L
        assertFalse("預設關閉", SleepPolicy.shouldSleep(SleepPolicy.OFF, Long.MAX_VALUE, false, true, true))
        assertTrue(SleepPolicy.shouldSleep(5, five, stationaryAllowed = true, homeVisible = true, resumed = true))
        assertFalse("未滿時間", SleepPolicy.shouldSleep(5, five - 1, true, true, true))
        assertFalse("行車中不睡", SleepPolicy.shouldSleep(5, five, false, true, true))
        assertFalse("設定頁或所有 App 開著", SleepPolicy.shouldSleep(5, five, true, false, true))
        assertFalse("導航 App 在前景", SleepPolicy.shouldSleep(5, five, true, true, false))
    }

    @Test fun sleepWakesWhenDrivingStarts() {
        assertTrue(SleepPolicy.shouldWake(sleeping = true, stationaryAllowed = false))
        assertFalse(SleepPolicy.shouldWake(sleeping = true, stationaryAllowed = true))
        assertFalse(SleepPolicy.shouldWake(sleeping = false, stationaryAllowed = false))
    }

    @Test fun sleepMinutesClampToChoices() {
        assertEquals(0, SleepPolicy.clamp(-3))
        assertEquals(0, SleepPolicy.clamp(0))
        assertEquals(3, SleepPolicy.clamp(1))
        assertEquals(5, SleepPolicy.clamp(6))
        assertEquals(10, SleepPolicy.clamp(11))
        assertEquals(15, SleepPolicy.clamp(99))
        SleepPolicy.CHOICES.forEach { assertEquals(it, SleepPolicy.clamp(it)) }
        assertEquals("關閉", SleepPolicy.label(0))
        assertEquals("5 分鐘", SleepPolicy.label(5))
        assertTrue(SleepPolicy.WINDOW_BRIGHTNESS in 0.01f..0.2f)
    }

    @Test fun dayPartBoundaries() {
        assertEquals(DayPart.NIGHT, DayPart.of(4 * 60 + 59))
        assertEquals(DayPart.DAWN, DayPart.of(5 * 60))
        assertEquals(DayPart.DAWN, DayPart.of(7 * 60 + 59))
        assertEquals(DayPart.DAY, DayPart.of(8 * 60))
        assertEquals(DayPart.DAY, DayPart.of(16 * 60 + 29))
        assertEquals(DayPart.DUSK, DayPart.of(16 * 60 + 30))
        assertEquals(DayPart.DUSK, DayPart.of(18 * 60 + 59))
        assertEquals(DayPart.NIGHT, DayPart.of(19 * 60))
        assertEquals(DayPart.NIGHT, DayPart.of(0))
        // 跨日與負值也不丟例外
        assertEquals(DayPart.DAWN, DayPart.of(1440 + 6 * 60))
        assertEquals(DayPart.NIGHT, DayPart.of(-1))
    }

    @Test fun quickSettingsNeedsDeliberatePull() {
        assertFalse(QuickSettingsGesture.opens(10f))
        assertFalse(QuickSettingsGesture.opens(-80f))
        assertTrue(QuickSettingsGesture.opens(QuickSettingsGesture.OPEN_DRAG_DP))
        assertTrue(QuickSettingsGesture.opens(120f))
    }

    @Test fun startupAndMapPowerStayConservative() {
        assertTrue(StartupTiming.DEFERRED_MS in 300L..1500L)
        assertEquals(30, MapPower.MAX_FPS)
    }

    @Test fun tripTracksMaxSpeedStartAndAverage() {
        var t = TripState()
        t = Trip.add(t, 25.0, 121.0, 5f, 30f, 1_000)
        assertEquals(1_000L, t.startElapsed)
        assertEquals(30f, t.maxKmh, 0.01f)
        // 不合理的 GPS 車速不採用
        t = Trip.add(t, 25.0, 121.0, 5f, 999f, 2_000)
        assertEquals(30f, t.maxKmh, 0.01f)
        // 每 10 秒北移約 111 m（約 40 km/h），共 6 段 = 60 秒
        var lat = 25.0
        var time = 2_000L
        repeat(6) { lat += 0.001; time += 10_000; t = Trip.add(t, lat, 121.0, 5f, 42f, time) }
        assertEquals(42f, t.maxKmh, 0.01f)
        // 第二筆（原地、1 秒）也算行駛時間，共 61 秒
        assertEquals(61_000L, t.movingMs)
        assertEquals(40.0, Trip.averageKmh(t)!!, 1.0)
        assertTrue(Trip.visible(t))
        assertEquals(time - 1_000L, Trip.elapsedMs(t, time))
        assertEquals("1:05", Trip.formatDuration(65 * 60_000L))
        // 起步不到 1 分鐘不顯示平均
        assertEquals(null, Trip.averageKmh(TripState(distanceM = 500.0, movingMs = 30_000L)))
        assertFalse(Trip.visible(TripState(distanceM = 99.0)))
        assertEquals(0L, Trip.elapsedMs(TripState(), 5_000))
        // 久停後新的一趟：重新計算起點與最高速
        val fresh = Trip.add(t, lat, 121.0, 5f, 10f, time + Trip.NEW_TRIP_GAP_MS)
        assertEquals(time + Trip.NEW_TRIP_GAP_MS, fresh.startElapsed)
        assertEquals(10f, fresh.maxKmh, 0.01f)
        assertEquals(0.0, fresh.distanceM, 0.001)
    }
}
