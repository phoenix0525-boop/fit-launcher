package tw.fitcar.launcher.nav

import org.junit.Assert.*
import org.junit.Test

class NavUpdateThrottlerTest {
    private fun state(distance: String, direction: String = "→", road: String = "中山路", eta: String = "12:30") =
        NavBannerState(direction, distance, road, eta, distance, road)
    @Test fun duplicateDistanceChangesThrottledAndRoadTurnBreakThrough() {
        val policy = NavUpdateThrottler()
        val first = state("300 公尺")
        assertEquals(NavUpdateThrottler.Decision.PUBLISH, policy.decide(first, 1000))
        policy.published(first, 1000)
        assertEquals(NavUpdateThrottler.Decision.IGNORE, policy.decide(first, 1200))
        assertEquals(NavUpdateThrottler.Decision.DEFER, policy.decide(state("280 公尺"), 1200))
        assertEquals(400L, policy.remainingMs(1200))
        assertEquals(NavUpdateThrottler.Decision.DEFER, policy.decide(state("300 公尺", eta = "12:31"), 1500))
        assertEquals(NavUpdateThrottler.Decision.PUBLISH, policy.decide(state("280 公尺"), 1600))
        assertEquals(NavUpdateThrottler.Decision.PUBLISH, policy.decide(state("300 公尺", direction = "←"), 1200))
        assertEquals(NavUpdateThrottler.Decision.PUBLISH, policy.decide(state("300 公尺", road = "中正路"), 1200))
        policy.clear()
        assertEquals(NavUpdateThrottler.Decision.PUBLISH, policy.decide(first, 1200))
    }
}
