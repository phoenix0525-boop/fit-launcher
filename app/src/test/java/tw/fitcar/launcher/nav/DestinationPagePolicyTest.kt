package tw.fitcar.launcher.nav

import org.junit.Assert.*
import org.junit.Test

class DestinationPagePolicyTest {
    @Test fun onlyConfiguredDestinationsListed() {
        val items = DestinationPagePolicy.items(
            hasHome = true, hasWork = false,
            favorites = listOf(FavoritePlace("夜市", "中壢夜市"), FavoritePlace("機場", "", 25.0, 121.0)),
        )
        assertEquals(listOf("回家", "夜市", "機場"), items.map { it.label })
        assertEquals(DestinationKind.HOME, items[0].kind)
        assertEquals(1, items[2].favoriteIndex)
        assertEquals("已設定座標", items[2].subtitle)
    }

    @Test fun emptyWhenNothingConfigured() {
        assertTrue(DestinationPagePolicy.isEmpty(false, false, emptyList()))
        assertFalse(DestinationPagePolicy.isEmpty(false, true, emptyList()))
    }

    @Test fun buttonHeightWellAboveMinimumTouchTarget() {
        assertTrue(DestinationPagePolicy.BUTTON_HEIGHT_DP >= 72)
    }
}
