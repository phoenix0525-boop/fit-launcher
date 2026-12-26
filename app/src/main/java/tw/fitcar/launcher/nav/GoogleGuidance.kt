package tw.fitcar.launcher.nav

/** Notification text only; no screenshots, route inference or distance extrapolation. */
data class GoogleGuidance(val primary: String, val secondary: String?, val distance: String?, val eta: String?, val arrow: String) {
    companion object {
        private fun clean(value: CharSequence?) = value?.toString()?.filterNot(Char::isISOControl)?.trim()?.take(256).orEmpty()
        fun parse(title: CharSequence?, text: CharSequence?, subText: CharSequence?, navigationCategory: Boolean = false): GoogleGuidance? {
            val t = clean(title); val x = clean(text); val sub = clean(subText)
            val main = "$t $x"
            val arrow = TaiwanTurnParser.direction(main)
            val navigation = Regex("導航|导航|navigation|駛入匝道|take the exit", RegexOption.IGNORE_CASE).containsMatchIn(main)
            // Distance + road name is valid when the selected Google notification declares navigation.
            // Do not infer an arrow from a notification image or relax unrelated Maps notifications.
            if (t.isBlank() && x.isBlank() || arrow.isBlank() && !navigation && !navigationCategory && !TaiwanTurnParser.hasInstruction(main)) return null
            val distance = TaiwanTurnParser.distance(main)
            val eta = TaiwanTurnParser.eta(sub)
            return GoogleGuidance(t.ifBlank { x }, x.takeIf { t.isNotBlank() && it.isNotBlank() }, distance, eta, arrow)
        }
    }
}
/** 30 秒即失效；不以 GPS 車速、距離或圖片推算下一轉向。 */
object GuidanceFreshness {
    /** 速度未知時的上限；UI 測試以此建立「已過期」狀態。 */
    const val MAX_AGE_MS = 30_000L
    const val NEAR_MOVING_MS = 30_000L
    const val FAR_MOVING_MS = MAX_AGE_MS
    const val STOPPED_MS = MAX_AGE_MS
    const val STOPPED_KMH = 5f

    fun distanceMeters(distance: String?): Int? {
        val m = Regex("(\\d+(?:\\.\\d+)?)\\s*(公尺|公里|米|千米|km|m)", RegexOption.IGNORE_CASE).find(distance ?: return null) ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        return (if ((m.groupValues[2].equals("公里") || m.groupValues[2].equals("千米")) || m.groupValues[2].equals("km", true)) v * 1000 else v).toInt()
    }

    @Suppress("UNUSED_PARAMETER")
    fun limitMs(distanceMeters: Int?, speedKmh: Float?): Long = MAX_AGE_MS

    fun isFresh(receivedElapsed: Long, now: Long, connected: Boolean, distanceMeters: Int? = null, speedKmh: Float? = null): Boolean =
        connected && receivedElapsed > 0 && now - receivedElapsed in 0 until limitMs(distanceMeters, speedKmh)
}
