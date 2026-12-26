package tw.fitcar.launcher.nav

import org.junit.Assert.*
import org.junit.Test

class TaiwanTurnParserTest {
    @Test fun TaiwanInstructions() {
        val cases = mapOf("即將抵達目的地" to "◎", "迴轉" to "↶", "進入圓環" to "↻",
            "走右側出口" to "↗", "交流道左側出口" to "↖", "急右轉" to "→",
            "急轉左" to "←", "靠左" to "↖", "靠右" to "↗", "右轉" to "→", "直行" to "↑")
        cases.forEach { (input, direction) -> assertEquals(input, direction, TaiwanTurnParser.direction(input)) }
        assertEquals("", TaiwanTurnParser.direction("駛入匝道"))
        assertTrue(TaiwanTurnParser.hasInstruction("匯入台64線"))
        assertEquals("1.2 公里", TaiwanTurnParser.distance("1.2公里後右轉"))
        assertEquals("300 公尺", TaiwanTurnParser.distance("300公尺後左轉"))
        assertEquals("後右轉 中山路", TaiwanTurnParser.withoutDynamicFields("300 公尺後右轉 · 中山路 12:40"))
    }
    @Test fun genericOngoingNotificationIgnoredForBothProviders() {
        assertNull(GoogleMapsNavParser.parse("導航中", "請看地圖", null, true))
        assertNull(NaviKingNavParser.parse("導航王", "常駐服務", null, true))
        assertNull(NaviKingNavParser.parse("導航中", "剩餘 8 公里", null, true))
        assertEquals("↗", NaviKingNavParser.parse("300 公尺後靠右", "台64線", null)?.direction)
        assertEquals("260 公尺", NaviKingNavParser.parse("260 公尺", "測試道路", null, true)?.distanceText)
    }
}
