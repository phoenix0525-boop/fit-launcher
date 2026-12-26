package tw.fitcar.launcher.system

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import tw.fitcar.launcher.check.Status

enum class AudioProbeMethod(val label: String) {
    ABSOLUTE("桌面絕對設定：降低一格"), RELATIVE("桌面相對調整：降低一格"),
    CURRENT("系統目前音量：降低一次"),
    ASSISTANT("原廠語音：20 秒觀察"), KEYS("原廠按鍵：20 秒觀察");
    val observesOnly get() = this == ASSISTANT || this == KEYS
}

/** Output device types are available outputs, not proof of the currently routed amplifier. */
data class AudioReading(val streams: Map<String, Int>, val minimumMusic: Int, val maximumMusic: Int,
    val fixed: Boolean, val mode: Int, val musicActive: Boolean, val outputTypes: List<Int>,
    val mutedStreams: Set<String> = emptySet()) {
    val music get() = streams.getValue("MUSIC")
    fun text() = "${streams.entries.joinToString { "${it.key}=${it.value}" }}; MUSIC範圍=$minimumMusic..$maximumMusic; fixed=$fixed; mode=$mode; musicActive=$musicActive; 靜音流=${mutedStreams.sorted()}; 可用輸出類型=$outputTypes（非實際路由證明）"
}
data class AudioProbeSample(val elapsedMs: Long, val reading: AudioReading)
interface AudioProbePort {
    /** Only injectable test fakes may explicitly enable legacy control simulation. */
    val allowWriteDiagnostics: Boolean get() = false
    fun read(): AudioReading
    fun setMusic(target: Int)
    fun lowerMusic()
    fun lowerCurrent()
    /** Read-only extras for observation methods; fakes may keep the defaults. */
    fun settings(): SettingsSnapshot = SettingsSnapshot()
    fun beginEvents() {}
    fun endEvents(): List<String> = emptyList()
}
data class AudioProbeReport(val method: AudioProbeMethod, val samples: List<AudioProbeSample>, val error: String? = null,
    val skipReason: String? = null, val requestAttempted: Boolean = false,
    val settingsDiff: SettingsDiffResult? = null, val volumeEvents: List<String> = emptyList()) {
    val verifiesVehicleSound get() = false
    /** [audibleReported] 為 true 時不再要求「請另行回報」。 */
    fun summary(audibleReported: Boolean = false): String {
        if (error != null) return "檢測未完成：$error；不能判定控制有效或故障原因。"
        if (skipReason != null) return "未送出音量請求：$skipReason"
        val before = samples.firstOrNull()?.reading ?: return "尚無樣本，不能判定。"
        val after = samples.last().reading
        if (samples.any { it.reading.mode != before.mode || it.reading.musicActive != before.musicActive }) {
            return "觀察期間播放活動或音訊模式變動；不能把取樣變化直接歸因為調整音量。" +
                if (audibleReported) "" else "請另行回報實際聲音。"
        }
        if (method.observesOnly || method == AudioProbeMethod.CURRENT) {
            val changed = samples.any { it.reading.streams != before.streams }
            val mutedChanged = samples.any { it.reading.mutedStreams != before.mutedStreams }
            return (if (method == AudioProbeMethod.CURRENT) "已呼叫系統目前音量降低一次。" else "") +
                (if (changed) "觀察期間 Android 音量數值有變化。" else "未觀察到 Android 音量數值變化。") +
                (if (mutedChanged) "靜音旗標有變化。" else "") +
                (settingsDiff?.let { if (it.audioChanges.isEmpty()) "系統設定未見音訊相關變化。" else "系統設定有 ${it.audioChanges.size} 項音訊相關變化（見報告）。" } ?: "") +
                "Android 數值不能代表實際聲音" + (if (audibleReported) "，以上方聽感回報為準" else "，請另行回報實際聽感") +
                "；無法僅憑此判定原廠介面、權限或硬體原因。"
        }
        val target = (before.music - 1).coerceAtLeast(before.minimumMusic)
        val reachedEarly = samples.drop(1).dropLast(1).any { it.reading.music == target }
        return VolumeVerification.check(before.music, target, if (reachedEarly) target else before.music,
            after.music, before.fixed).message
    }
    fun text() = "${method.label}\n請求曾嘗試=$requestAttempted（非成功確認）\n${summary()}\n" + details()
    fun details() = samples.joinToString("\n") { "+${it.elapsedMs}ms ${it.reading.text()}" } +
        (if (method.observesOnly) "\n系統音量廣播 ${volumeEvents.size} 次" + volumeEvents.joinToString("") { "\n$it" } else "") +
        (settingsDiff?.let { "\n" + it.text() } ?: "")
}

object AudioProbe {
    /** Only explicit button actions lower once; CURRENT lets Android select a stream. No fallback, raise or restore. */
    suspend fun run(method: AudioProbeMethod, port: AudioProbePort,
        pause: suspend (Long) -> Unit = { delay(it) }, clock: () -> Long = { System.nanoTime() / 1_000_000 },
        progress: (Int) -> Unit = {}): AudioProbeReport {
        val samples = mutableListOf<AudioProbeSample>()
        var attempted = false
        val start = clock()
        fun sample() { samples += AudioProbeSample((clock() - start).coerceAtLeast(0), port.read()) }
        try {
            sample()
            val before = samples.first().reading
            if (!method.observesOnly && !port.allowWriteDiagnostics) {
                return AudioProbeReport(method, samples, skipReason = "原廠音量由原廠主機控制；本版僅提供唯讀觀察。")
            }
            if (method == AudioProbeMethod.CURRENT && (before.fixed || before.mode != 0 || !before.musicActive || before.music <= before.minimumMusic)) {
                return AudioProbeReport(method, samples, skipReason = "需非固定音量、一般音訊模式且有音樂播放，Android媒體數值須高於最低值；請結束通話或語音播報後再測。")
            }
            if (!method.observesOnly && !before.fixed && before.music > before.minimumMusic) {
                attempted = true
                when (method) {
                    AudioProbeMethod.ABSOLUTE -> port.setMusic(before.music - 1)
                    AudioProbeMethod.RELATIVE -> port.lowerMusic()
                    AudioProbeMethod.CURRENT -> port.lowerCurrent()
                    else -> error("observation cannot write")
                }
            }
            val settingsBefore = if (method.observesOnly) port.settings() else null
            if (method.observesOnly) port.beginEvents()
            val intervals = if (method.observesOnly) List(20) { 1000L } else listOf(150L, 450L, 900L)
            intervals.forEachIndexed { i, ms -> pause(ms); sample(); progress(i + 1) }
            if (settingsBefore != null) {
                val events = port.endEvents()
                return AudioProbeReport(method, samples, requestAttempted = attempted,
                    settingsDiff = SettingsDiff.diff(settingsBefore, port.settings()), volumeEvents = events)
            }
        } catch (e: CancellationException) { if (method.observesOnly) port.endEvents(); throw e }
        catch (e: Exception) { if (method.observesOnly) port.endEvents(); return AudioProbeReport(method, samples, e.javaClass.simpleName, requestAttempted = attempted) }
        return AudioProbeReport(method, samples, requestAttempted = attempted)
    }
}

/** 使用者回報的實際聽感；null 表示尚未回報。 */
enum class AudibleAnswer(val label: String) { QUIETER("有變小"), UNCHANGED("沒有變化"), UNSURE("不確定") }

/**
 * 把一次音量檢測與使用者聽感合成為檢測結果。Android 數值只當旁證：
 * - 本程式實際送出控制、使用者回報「沒有變化」→ 有問題（不能被 0 問題掩蓋）。
 * - 尚未回報或不確定 → 待測試，不算正常。
 * - 觀察原廠按鍵／原廠語音時本程式沒有送出控制，結果只記錄為資訊。
 */
data class AudioVerdict(val status: Status, val finding: String, val suggestion: String)

object AudioVerdicts {
    fun of(report: AudioProbeReport, answer: AudibleAnswer?): AudioVerdict {
        val heard = answer?.let { "實際聲音：${it.label}（使用者回報）。" } ?: "實際聲音：尚未回報。"
        val numbers = report.summary(answer != null)
        val body = "${report.method.label}\n請求曾嘗試=${report.requestAttempted}（非成功確認）\n$heard$numbers\n${report.details()}"
        if (report.error != null) return AudioVerdict(Status.FAIL, body, "檢測本身失敗（${report.error}），請重測；若重複失敗，匯出報告分析。")
        if (report.skipReason != null) return AudioVerdict(Status.TODO, body, "條件不符未送出請求，依提示調整後再測。")
        if (!report.method.observesOnly && !report.requestAttempted)
            return AudioVerdict(Status.TODO, body, "這次沒有送出音量控制（已在最低值或固定音量），不能判定控制是否有效。")
        if (report.method.observesOnly) return AudioVerdict(
            if (answer == null || answer == AudibleAnswer.UNSURE) Status.TODO else Status.INFO, body,
            if (answer == null) "請按「有變小／沒有變化／不確定」回報實際聽感。" else "觀察原廠功能，本程式未送出音量控制。")
        return when (answer) {
            null -> AudioVerdict(Status.TODO, body, "請按「有變小／沒有變化／不確定」回報實際聽感。")
            AudibleAnswer.UNSURE -> AudioVerdict(Status.TODO, body, "聽感不確定，請在安靜環境重測一次。")
            AudibleAnswer.QUIETER -> AudioVerdict(Status.PASS, body, "實際聲音有變化（使用者回報）；Android 數值僅供對照。")
            AudibleAnswer.UNCHANGED -> AudioVerdict(Status.FAIL, body,
                "本程式已送出控制但實際聲音沒有變化：這個控制方式在本車機無效，請改用原廠音量鍵；不要依 Android 數值判斷成功。")
        }
    }
}
