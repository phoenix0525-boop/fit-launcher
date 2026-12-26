package tw.fitcar.launcher.nav

/** Normalized text-only navigation banner; no image parsing or inferred vehicle movements. */
data class NavBannerState(
    val direction: String,
    val distanceText: String?,
    val roadOrInstruction: String,
    val etaText: String?,
    val primary: String,
    val secondary: String?,
) {
    fun asGuidance() = GoogleGuidance(primary, secondary, distanceText, etaText, direction)

    companion object {
        fun from(guidance: GoogleGuidance): NavBannerState {
            val road = listOfNotNull(guidance.primary, guidance.secondary)
                .joinToString(" · ").let(TaiwanTurnParser::withoutDynamicFields)
            return NavBannerState(guidance.arrow, guidance.distance, road, guidance.eta, guidance.primary, guidance.secondary)
        }
    }
}

object TaiwanTurnParser {
    private val turns = listOf(
        "◎" to "已抵達|抵達目的地|到達目的地|即將抵達|目的地在|you have arrived",
        "↶" to "迴轉|回轉|掉頭|u[- ]?turn",
        "↻" to "圓環|圆环|roundabout",
        "↗" to "(?:交流道|匝道|出口).{0,12}(?:右側|右方|靠右|向右)|(?:右側|右邊|右方|靠右).{0,12}(?:出口|匝道|交流道)|靠右|右前方|keep right",
        "↖" to "(?:交流道|匝道|出口).{0,12}(?:左側|左方|靠左|向左)|(?:左側|左邊|左方|靠左).{0,12}(?:出口|匝道|交流道)|靠左|左前方|keep left",
        "→" to "右急轉|急右轉|急轉右|右轉|向右|turn right",
        "←" to "左急轉|急左轉|急轉左|左轉|向左|turn left",
        "↑" to "直行|直走|繼續行駛|continue straight",
    ).map { (direction, pattern) -> direction to Regex(pattern, RegexOption.IGNORE_CASE) }
    private val distance = Regex("(?<![0-9.])(\\d+(?:\\.\\d+)?)\\s*(公尺|公里|米|千米|km|m)(?![a-zA-Z])", RegexOption.IGNORE_CASE)
    private val eta = Regex("(?<!\\d)([01]?\\d|2[0-3]):([0-5]\\d)(?!\\d)")
    private val instructionOnly = Regex("駛入匝道|離開匝道|匯入|併入|進入交流道|駛出交流道|take the exit|merge", RegexOption.IGNORE_CASE)

    fun direction(text: String): String = turns.firstOrNull { it.second.containsMatchIn(text) }?.first.orEmpty()
    fun distance(text: String): String? = distance.findAll(text).firstOrNull { match ->
        val prefix = text.substring((match.range.first - 12).coerceAtLeast(0), match.range.first)
        !Regex("(?:剩餘|剩下|全程|總長|總距離|remaining|total)\\s*(?:距離|distance)?\\s*[:：]?\\s*$", RegexOption.IGNORE_CASE).containsMatchIn(prefix)
    }?.let { "${it.groupValues[1]} ${it.groupValues[2]}" }
    fun eta(text: String): String? = eta.find(text)?.value
    fun hasInstruction(text: String) = direction(text).isNotEmpty() || instructionOnly.containsMatchIn(text)
    fun withoutDynamicFields(text: String): String = eta.replace(distance.replace(text, ""), "")
        .replace(Regex("[·，,：:；;\\s]+"), " ").trim()
}
object GoogleMapsNavParser {
    fun parse(title: CharSequence?, text: CharSequence?, subText: CharSequence?, navigationCategory: Boolean = false): NavBannerState? =
        GoogleGuidance.parse(title, text, subText, navigationCategory)?.takeIf {
            it.distance != null || TaiwanTurnParser.hasInstruction("${it.primary} ${it.secondary.orEmpty()}")
        }?.let { NavBannerState.from(it) }
}
object NaviKingNavParser {
    // Verified app only. No undocumented notification-field or destination guesses.
    fun parse(title: CharSequence?, text: CharSequence?, subText: CharSequence?, navigationCategory: Boolean = false): NavBannerState? =
        GoogleMapsNavParser.parse(title, text, subText, navigationCategory)
}

/** Pure scheduling policy; latest distance/ETA may be coalesced, never block a changed instruction. */
class NavUpdateThrottler(private val intervalMs: Long = 600L) {
    enum class Decision { PUBLISH, IGNORE, DEFER }
    private var last: NavBannerState? = null
    private var lastAt = 0L
    fun decide(next: NavBannerState, nowMs: Long): Decision {
        val previous = last
        val changedInstruction = previous == null || previous.direction != next.direction || previous.roadOrInstruction != next.roadOrInstruction
        if (!changedInstruction && previous?.distanceText == next.distanceText && previous?.etaText == next.etaText) return Decision.IGNORE
        if (!changedInstruction && nowMs - lastAt < intervalMs) return Decision.DEFER
        return Decision.PUBLISH
    }
    fun published(next: NavBannerState, nowMs: Long) { last = next; lastAt = nowMs }
    fun remainingMs(nowMs: Long) = (intervalMs - (nowMs - lastAt)).coerceAtLeast(0)
    fun clear() { last = null; lastAt = 0 }
}
