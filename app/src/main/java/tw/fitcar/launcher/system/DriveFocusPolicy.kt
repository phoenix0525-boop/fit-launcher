package tw.fitcar.launcher.system

/**
 * 行駛極簡頁狀態機（純邏輯，可 JVM 測試）。
 * - 手動進入：停車或行駛中一鍵進入，直到使用者退出。
 * - 自動進入：[autoArmed] 開啟時，driving（沿用 DrivingMode 遲滯判定）即顯示；
 *   停車（driving=false）自動回到一般桌面。
 * - 行駛中退出只抑制「這一趟」：停車後清除抑制，下一趟行駛仍可自動進入，
 *   避免使用者按一次退出就永久失去自動極簡，也避免同一趟反覆跳回來。
 */
data class DriveFocusState(
    val manual: Boolean = false,
    val autoArmed: Boolean = true,
    val suppressedThisTrip: Boolean = false,
)

object DriveFocusPolicy {
    fun visible(state: DriveFocusState, driving: Boolean): Boolean =
        state.manual || (state.autoArmed && driving && !state.suppressedThisTrip)

    fun enterManual(state: DriveFocusState): DriveFocusState =
        state.copy(manual = true, suppressedThisTrip = false)

    fun exit(state: DriveFocusState, driving: Boolean): DriveFocusState =
        state.copy(manual = false, suppressedThisTrip = driving)

    fun toggleAuto(state: DriveFocusState): DriveFocusState =
        state.copy(autoArmed = !state.autoArmed, suppressedThisTrip = false)

    /** 停車時清除本趟抑制；其餘狀態不變（手動模式停車仍保留，由使用者退出）。 */
    fun onDrivingChanged(state: DriveFocusState, driving: Boolean): DriveFocusState =
        if (!driving && state.suppressedThisTrip) state.copy(suppressedThisTrip = false) else state
}
