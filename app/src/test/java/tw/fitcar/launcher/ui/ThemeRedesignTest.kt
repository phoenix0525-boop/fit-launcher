package tw.fitcar.launcher.ui

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tw.fitcar.launcher.data.ThemeChoice

/** 2026-12-30 四主題重編護欄：分層表面、導航膠囊、形狀 token 與文字對比。 */
class ThemeRedesignTest {
    private val four = listOf(
        VisualStyle.ORIGINAL, VisualStyle.MECHA, VisualStyle.POMPOMPURIN, VisualStyle.SPIDERMAN,
    )

    @Test fun fourThemesLayeredSurfacesAndReadableText() {
        four.forEach { style -> ThemeChoice.entries.forEach { theme -> AccentTheme.entries.forEach { accent ->
            val p = paletteFor(theme, accent, style)
            assertNotEquals("$style $theme bg layer", p.bg, p.bgDeep)
            assertNotEquals("$style $theme surface layer", p.surfaceStrong, p.surfaceMuted)
            listOf(p.bg, p.surface, p.surfaceStrong, p.surfaceMuted).forEach { bg ->
                listOf(p.text, p.textSoft, p.accentStrong).forEach { fg ->
                    assertTrue("$style $theme $accent text on $bg",
                        Contrast.ratio(fg.toArgb().toLong(), bg.toArgb().toLong()) >= 4.5)
                }
            }
            // 導航膠囊：主/次文字在膠囊底色 ≥ 4.5:1；箭頭晶片用 accent + onAccent。
            listOf(p.navFg, p.navSub).forEach { fg ->
                assertTrue("$style $theme nav capsule",
                    Contrast.ratio(fg.toArgb().toLong(), p.navBg.toArgb().toLong()) >= 4.5)
            }
            assertTrue("$style $theme $accent onAccent",
                Contrast.ratio(p.onAccent.toArgb().toLong(), p.accent.toArgb().toLong()) >= 4.5)
            assertTrue("$style $theme $accent accentStrong on soft",
                Contrast.ratio(p.accentStrong.toArgb().toLong(), p.accentSoft.toArgb().toLong()) >= 4.5)
        } } }
    }

    @Test fun shapeTokensPerTheme() {
        fun day(style: VisualStyle) = styledBase(false, style)
        assertEquals(24f, day(VisualStyle.ORIGINAL).cardRadiusDp)
        assertEquals(12f, day(VisualStyle.MECHA).cardRadiusDp)
        assertEquals(28f, day(VisualStyle.POMPOMPURIN).cardRadiusDp)
        assertEquals(18f, day(VisualStyle.SPIDERMAN).cardRadiusDp)
        four.forEach { style -> ThemeChoice.entries.forEach { theme ->
            val p = paletteFor(theme, style.defaultAccent, style)
            assertTrue("$style border", p.borderWidthDp >= 1f)
            assertTrue("$style button radius", p.buttonRadiusDp >= 8f)
        } }
    }

    /** 機甲日夜皆深底：改強調色時取夜間組，強調字不落入深底低對比。 */
    @Test fun mechaAccentOverrideUsesNightColors() {
        val p = paletteFor(ThemeChoice.DAY, AccentTheme.MIST_BLUE, VisualStyle.MECHA)
        assertEquals(AccentTheme.MIST_BLUE.night.accent, p.accent.toArgb().toLong() and 0xFFFFFFFFL)
        assertTrue(Contrast.ratio(p.accentStrong.toArgb().toLong(), p.surface.toArgb().toLong()) >= 4.5)
    }
}
