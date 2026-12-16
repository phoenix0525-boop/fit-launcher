package tw.fitcar.launcher.system

/**
 * 0.4.41：主畫面舒適功能的純邏輯（JVM 單元測試）。
 * 只使用 GPS 車速、觸控時間與時鐘，不讀 MCU／FYT 私有介面。
 */

/** 睡眠／勿擾：停車且一段時間沒有觸控，蓋上暗色時鐘畫面並暫停地圖與能量柱。預設關閉。 */
object StationaryGuard {
    const val MIN_STOP_MS = 120_000L
    const val MAX_FIX_AGE_MS = 5_000L

    fun updateSince(previousSince: Long?, previousFix: Long, fix: Long, speedKmh: Float?, accuracyM: Float?): Long? {
        if (fix <= 0L || speedKmh == null || speedKmh !in 0f..1f ||
            accuracyM == null || accuracyM !in 0f..25f) return null
        return if (previousSince != null && fix - previousFix in 1..MAX_FIX_AGE_MS) previousSince else fix
    }

    fun allows(since: Long?, fix: Long, now: Long, enabled: Boolean, minimumMs: Long = MIN_STOP_MS): Boolean =
        enabled && since != null && fix > 0L && now - fix in 0 until MAX_FIX_AGE_MS &&
            fix - since >= minimumMs.coerceAtLeast(MIN_STOP_MS)
}

object SleepPolicy {
    const val OFF = 0
    /** 設定頁可選的分鐘數；0 = 關閉。 */
    val CHOICES = listOf(OFF, 3, 5, 10, 15)

    fun clamp(minutes: Int): Int =
        if (minutes <= OFF) OFF else CHOICES.filter { it > OFF }.minByOrNull { kotlin.math.abs(it - minutes) } ?: OFF

    /**
     * 是否進入睡眠：設定開啟、已累積足夠且可靠的 GPS 靜止時間、主畫面在最上層且 Activity 在前景、
     * 距離最後一次觸控已達設定分鐘數。
     */
    fun shouldSleep(minutes: Int, idleMs: Long, stationaryAllowed: Boolean, homeVisible: Boolean, resumed: Boolean): Boolean =
        minutes > OFF && stationaryAllowed && homeVisible && resumed && idleMs >= minutes * 60_000L

    /** 已在睡眠中：不再能確認持續靜止（含 GPS 失效）就喚醒。 */
    fun shouldWake(sleeping: Boolean, stationaryAllowed: Boolean): Boolean = sleeping && !stationaryAllowed

    /** 睡眠時本視窗亮度（0–1，只影響車機桌面視窗，不寫系統亮度）。 */
    const val WINDOW_BRIGHTNESS = 0.05f

    fun label(minutes: Int): String = if (minutes <= OFF) "關閉" else "$minutes 分鐘"
}

/** 一天中的時段，用於狀態列淡淡的日夜漸層色（只影響裝飾，不影響日夜主題判斷）。 */
enum class DayPart(val label: String, val tint: Long) {
    DAWN("清晨", 0xFFF2B880),
    DAY("白天", 0xFF8FB8D0),
    DUSK("黃昏", 0xFFE0875A),
    NIGHT("夜間", 0xFF5B6CB0);

    companion object {
        /** [minuteOfDay] 0–1439：05:00–07:59 清晨、08:00–16:29 白天、16:30–18:59 黃昏，其餘夜間。 */
        fun of(minuteOfDay: Int): DayPart {
            val m = ((minuteOfDay % 1440) + 1440) % 1440
            return when (m) {
                in 300 until 480 -> DAWN
                in 480 until 990 -> DAY
                in 990 until 1140 -> DUSK
                else -> NIGHT
            }
        }
    }
}

/**
 * 地圖省電：限制 MapLibre 最高繪製幀率。地圖看不到時（設定、所有 App、睡眠畫面、Activity 暫停）
 * 由 LocalHomeVisible 與生命週期完全暫停繪製（睡眠畫面在 0.4.41 併入 LocalHomeVisible）。
 */
object MapPower {
    /** 測試上限；流暢度、GPU 負載與功耗均以實車量測為準。 */
    const val MAX_FPS = 30
}

/** 啟動與喚醒：先畫出桌面，再做不影響第一個畫面的工作。 */
object StartupTiming {
    /** 第一個畫面後才執行的工作（天氣、檢測紀錄、系統服務自我修復）延後的毫秒數。 */
    const val DEFERRED_MS = 700L
}

/** 快速設定抽屜：在狀態列往下拉超過門檻才打開，避免輕觸或水平滑動誤開。 */
object QuickSettingsGesture {
    const val OPEN_DRAG_DP = 48f
    fun opens(totalDragDp: Float): Boolean = totalDragDp >= OPEN_DRAG_DP
}
