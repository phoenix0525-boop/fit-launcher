package tw.fitcar.launcher.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualsPolicyTest {
    @Test fun blurredCoverNeverExceedsReadableShare() {
        // 0.4.41 模糊封面合成後占比不得超過 0.4.40 已驗證的 10%（VisualStyleTest.albumCoverKeepsPrimaryTextReadable）
        assertTrue(blurredCoverShare() <= PLAYER_COVER_ALPHA + 0.0001f)
    }

    @Test fun guidanceHeightGrowsWithAccessibilityFontWithoutChangingNavigationState() {
        assertTrue(guidanceStripHeight(1f) >= 76f)
        assertTrue(guidanceStripHeight(1.25f) >= 88f)
        assertTrue(guidanceStripHeight(1.5f) > guidanceStripHeight(1.25f))
    }

    @Test fun shadowOnlyOnOpaqueDayCards() {
        assertTrue(CardLook.shadowed(isNight = false, mecha = false, opacity = 1f))
        assertFalse("夜間不加陰影", CardLook.shadowed(isNight = true, mecha = false, opacity = 1f))
        assertFalse("機甲維持原本切角飾條", CardLook.shadowed(isNight = false, mecha = true, opacity = 1f))
        assertFalse("半透明卡片下的陰影會透出", CardLook.shadowed(isNight = false, mecha = false, opacity = .8f))
    }
}
