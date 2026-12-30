package tw.fitcar.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.*
import tw.fitcar.launcher.data.ThemeChoice

/** 色票沿用第一階段原型 styles.css（日系原廠風：暖白／炭灰＋低飽和霧藍）。 */
@Immutable
data class Palette(
    val isNight: Boolean,
    val bg: Color,
    val bgDeep: Color,
    val surface: Color,
    val surfaceStrong: Color,
    val surfaceMuted: Color,
    val text: Color,
    val textSoft: Color,
    val line: Color,
    val accent: Color,
    val accentStrong: Color,
    val accentSoft: Color,
    val success: Color,
    val danger: Color,
    val characterArt: Boolean = false,
    val artworkStyle: VisualStyle = VisualStyle.ORIGINAL,
    val accentSub: Color? = null,
    val textSecondaryToken: Color? = null,
    // 2026-12-30 四主題重編：形狀 token 與導航膠囊專色（null 時由表面色衍生）。
    val cardRadiusDp: Float = 20f,
    val buttonRadiusDp: Float = 12f,
    val borderWidthDp: Float = 1f,
    val shadowDp: Float = 2f,
    val navCapsuleBg: Color? = null,
    val navCapsuleFg: Color? = null,
    val navCapsuleSub: Color? = null,
    val navCapsuleEdge: Color? = null,
)

val Palette.navBg: Color get() = navCapsuleBg ?: surfaceStrong
val Palette.navFg: Color get() = navCapsuleFg ?: text
val Palette.navSub: Color get() = navCapsuleSub ?: textSoft
val Palette.navEdge: Color get() = navCapsuleEdge ?: line

// 標準：原廠極簡高級感——冷灰分層、白卡、深色導航膠囊。
val DayPalette = Palette(
    isNight = false,
    bg = Color(0xFFE9EDF2), bgDeep = Color(0xFFDDE3EB),
    surface = Color(0xFFFFFFFF), surfaceStrong = Color(0xFFFFFFFF), surfaceMuted = Color(0xFFE8ECF1),
    text = Color(0xFF14181F), textSoft = Color(0xFF55606E), line = Color.Black.copy(alpha = .12f),
    accent = Color(0xFF2E6BE6), accentStrong = Color(0xFF1D4FA3), accentSoft = Color(0xFFDCE8FB),
    success = Color(0xFF355C48), danger = Color(0xFF8B3732),
    cardRadiusDp = 24f, buttonRadiusDp = 16f, shadowDp = 3f,
    navCapsuleBg = Color(0xFF141820), navCapsuleFg = Color.White,
    navCapsuleSub = Color(0xFFC7D2E0), navCapsuleEdge = Color(0xFF2E6BE6).copy(alpha = .55f),
)
val NightPalette = Palette(
    isNight = true,
    bg = Color(0xFF0B0F14), bgDeep = Color(0xFF070A0E),
    surface = Color(0xFF171E27), surfaceStrong = Color(0xFF1E2733), surfaceMuted = Color(0xFF121922),
    text = Color(0xFFF2F4F8), textSoft = Color(0xFF9AA7B8), line = Color.White.copy(alpha = .14f),
    accent = Color(0xFF5B91F5), accentStrong = Color(0xFFA8C6FF), accentSoft = Color(0xFF1C304C),
    success = Color(0xFF93B5A5), danger = Color(0xFFDC958D),
    cardRadiusDp = 24f, buttonRadiusDp = 16f, shadowDp = 0f,
    navCapsuleBg = Color(0xFF1E2733), navCapsuleFg = Color.White,
    navCapsuleSub = Color(0xFFB9C6D6), navCapsuleEdge = Color(0xFF5B91F5).copy(alpha = .6f),
)

/**
 * 夜間較亮底色卡片（surfaceStrong）上的狀態文字：原本的 #D18B83／#88AA9A 在運動風、動感風、日系、白色夜間
 * 只有 4.2–4.4:1，略加亮後在所有卡片底色 ≥ 4.5:1；色相不變。
 */
val NightStatusDanger = Color(0xFFDC958D)
val NightStatusSuccess = Color(0xFF93B5A5)

/** 畫面風格與日夜／強調色分開保存，切換風格不改亮度排程。 */
enum class VisualStyle(val id: String, val label: String, val description: String) {
    ORIGINAL("original", "原有", "冷灰底色與藍色重點"),
    JAPANESE("japanese", "日系", "和紙米白、暖褐文字與柔和卡片"),
    SPORT("sport", "運動風", "冷灰分層與競速紅，俐落清楚"),
    DYNAMIC("dynamic", "動感風", "冰紫底色與電光紫，日夜各有層次"),
    WHITE("white", "白色", "清爽白底、灰白分層與深灰文字"),
    POMPOMPURIN("pompompurin", "布丁狗", "奶油黃、焦糖棕與布丁狗插畫"),
    SPIDERMAN("spiderman", "蜘蛛人", "霧白紅藍、深藍夜間與插畫"),
    MECHA("mecha", "機甲", "石墨黑、紫綠導航、橘白音樂與紅黑捷徑；地圖保持完整");

    val defaultAccent: AccentTheme get() = when (this) {
        ORIGINAL -> AccentTheme.MIST_BLUE
        JAPANESE -> AccentTheme.SAND
        WHITE -> AccentTheme.GRAPHITE
        SPORT -> AccentTheme.SPORT
        DYNAMIC, MECHA -> AccentTheme.DYNAMIC
        POMPOMPURIN -> AccentTheme.CARAMEL
        SPIDERMAN -> AccentTheme.HERO_RED
    }

    companion object {
        fun fromId(id: String?): VisualStyle = entries.firstOrNull { it.id == id } ?: ORIGINAL
    }
}

fun styledBase(night: Boolean, style: VisualStyle): Palette {
    val base = if (night) NightPalette else DayPalette
    return when (style) {
        VisualStyle.ORIGINAL -> base
        VisualStyle.MECHA -> base.copy(
            bg = Color(if (night) 0xFF080A0E else 0xFF12161D),
            bgDeep = Color(if (night) 0xFF05070A else 0xFF0C0F14),
            surface = Color(if (night) 0xFF12171F else 0xFF1D242E),
            surfaceStrong = Color(if (night) 0xFF1A212C else 0xFF252E3A),
            surfaceMuted = Color(if (night) 0xFF0E131A else 0xFF171D26),
            text = Color(if (night) 0xFFEAF0F7 else 0xFFF4F6F9), textSoft = Color(if (night) 0xFF93A1B1 else 0xFF9BA7B5),
            textSecondaryToken = Color(if (night) 0xFF93A1B1 else 0xFF9BA7B5),
            line = Color(if (night) 0xFFF39C12 else 0xFFE67E22).copy(alpha = if (night) .30f else .38f),
            accent = Color(if (night) 0xFFF97316 else 0xFFEA580C),
            accentStrong = Color(if (night) 0xFFFFC08A else 0xFFFFB37A),
            accentSoft = Color(if (night) 0xFF3A2210 else 0xFF3C2415), success = NightStatusSuccess, danger = NightStatusDanger,
            characterArt = true, artworkStyle = VisualStyle.MECHA, accentSub = Color(if (night) 0xFFA78BFA else 0xFF8B5CF6),
            cardRadiusDp = 12f, buttonRadiusDp = 8f, borderWidthDp = 1.5f, shadowDp = 0f,
            navCapsuleBg = Color(0xFF0D1117), navCapsuleFg = Color.White,
            navCapsuleSub = Color(0xFFC9D4E2), navCapsuleEdge = Color(if (night) 0xFFF97316 else 0xFFEA580C).copy(alpha = .7f),
        )
        VisualStyle.SPORT -> if (night) base.copy(
            bg = Color(0xFF1D2026), bgDeep = Color(0xFF12151A),
            surface = Color(0xFF292D34), surfaceStrong = Color(0xFF353A43),
            surfaceMuted = Color(0xFF242830), text = Color(0xFFF5F3F1),
            textSoft = Color(0xFFC2BDBB), line = Color(0xFF4E5560),
            success = NightStatusSuccess, danger = NightStatusDanger,
        ) else base.copy(
            bg = Color(0xFFE8EAEE), bgDeep = Color(0xFFD7DBE2),
            surface = Color(0xFFF4F5F8), surfaceStrong = Color(0xFFFFFFFF),
            surfaceMuted = Color(0xFFE2E5EB), text = Color(0xFF242933),
            textSoft = Color(0xFF5A606C), line = Color(0xFFB7BDC8),
        )
        VisualStyle.DYNAMIC -> if (night) base.copy(
            bg = Color(0xFF211D2E), bgDeep = Color(0xFF15121F),
            surface = Color(0xFF2C273D), surfaceStrong = Color(0xFF39324E),
            surfaceMuted = Color(0xFF252135), text = Color(0xFFF5F0FF),
            textSoft = Color(0xFFC4BAD6), line = Color(0xFF584D70),
            success = NightStatusSuccess, danger = NightStatusDanger,
        ) else base.copy(
            bg = Color(0xFFEDE8F7), bgDeep = Color(0xFFDCD4EF),
            surface = Color(0xFFF7F3FD), surfaceStrong = Color(0xFFFFFFFF),
            surfaceMuted = Color(0xFFE7E0F2), text = Color(0xFF302540),
            textSoft = Color(0xFF655773), line = Color(0xFFC4B6D8),
        )
        VisualStyle.POMPOMPURIN -> base.copy(
            bg = Color(if (night) 0xFF1B140F else 0xFFF3EAD9), bgDeep = Color(if (night) 0xFF120D09 else 0xFFEADFC8),
            surface = Color(if (night) 0xFF2A2018 else 0xFFFFFAF0), surfaceStrong = Color(if (night) 0xFF352A1F else 0xFFFFFFF7),
            surfaceMuted = Color(if (night) 0xFF211912 else 0xFFF1E4CC),
            text = Color(if (night) 0xFFF7EFE1 else 0xFF3A2618), textSoft = Color(if (night) 0xFFC2AB90 else 0xFF6B5138),
            textSecondaryToken = Color(if (night) 0xFFC2AB90 else 0xFF6B5138),
            line = Color(if (night) 0xFFE6C280 else 0xFF6F4E37).copy(alpha = if (night) .22f else .18f),
            accent = Color(if (night) 0xFFEAB308 else 0xFFD99B26),
            accentStrong = Color(if (night) 0xFFFFD46E else 0xFF7A520E), accentSoft = Color(if (night) 0xFF3C2D16 else 0xFFF8E2BA),
            characterArt = true, artworkStyle = VisualStyle.POMPOMPURIN, accentSub = Color(if (night) 0xFFC68B59 else 0xFF8D5B3C),
            cardRadiusDp = 28f, buttonRadiusDp = 20f, shadowDp = if (night) 0f else 4f,
            navCapsuleBg = Color(if (night) 0xFF2A2018 else 0xFF3A2618), navCapsuleFg = Color(0xFFFFF6E5),
            navCapsuleSub = Color(0xFFE8D5B5), navCapsuleEdge = Color(if (night) 0xFFEAB308 else 0xFFD99B26).copy(alpha = .65f),
        )
        VisualStyle.SPIDERMAN -> base.copy(
            bg = Color(if (night) 0xFF0A1018 else 0xFFE6EBF2), bgDeep = Color(if (night) 0xFF060B12 else 0xFFD8E0EA),
            surface = Color(if (night) 0xFF141E2A else 0xFFFFFFFF), surfaceStrong = Color(if (night) 0xFF1C2938 else 0xFFFFFFFF),
            surfaceMuted = Color(if (night) 0xFF0F1722 else 0xFFE9EEF5),
            text = Color(if (night) 0xFFF1F5F9 else 0xFF131B26), textSoft = Color(if (night) 0xFF9DB0C2 else 0xFF4C5B6B),
            line = Color(if (night) 0xFFE63946 else 0xFF1E3A5F).copy(alpha = if (night) .28f else .16f),
            accent = Color(if (night) 0xFFE63946 else 0xFFC82333),
            accentStrong = Color(if (night) 0xFFFFA3A9 else 0xFFA51E2C), accentSoft = Color(if (night) 0xFF43242F else 0xFFFBE0E2),
            characterArt = true, artworkStyle = VisualStyle.SPIDERMAN, accentSub = Color(if (night) 0xFF3B82F6 else 0xFF1D4E89),
            cardRadiusDp = 18f, buttonRadiusDp = 12f, borderWidthDp = 1.5f, shadowDp = if (night) 0f else 3f,
            navCapsuleBg = Color(0xFF121924), navCapsuleFg = Color.White,
            navCapsuleSub = Color(0xFFC7D6EA), navCapsuleEdge = Color(if (night) 0xFFE63946 else 0xFFC82333).copy(alpha = .7f),
        )
        VisualStyle.JAPANESE -> if (night) base.copy(
            bg = Color(0xFF24221F), bgDeep = Color(0xFF191815),
            surface = Color(0xFF302D28), surfaceStrong = Color(0xFF3B3731),
            surfaceMuted = Color(0xFF292621), text = Color(0xFFF3EEE4),
            textSoft = Color(0xFFC0B7A8), line = Color(0xFF524C42), danger = NightStatusDanger,
        ) else base.copy(
            bg = Color(0xFFEDE8DE), bgDeep = Color(0xFFE1DACD),
            surface = Color(0xFFF7F3EA), surfaceStrong = Color(0xFFFFFCF5),
            surfaceMuted = Color(0xFFE7E0D3), text = Color(0xFF38342E),
            textSoft = Color(0xFF665D52), line = Color(0xFFC9C0B1),
        )
        VisualStyle.WHITE -> if (night) base.copy(
            bg = Color(0xFF1C1E21), bgDeep = Color(0xFF121416),
            surface = Color(0xFF272A2E), surfaceStrong = Color(0xFF33373C),
            surfaceMuted = Color(0xFF222529), text = Color(0xFFF4F5F6),
            textSoft = Color(0xFFBAC0C7), line = Color(0xFF494F57), danger = NightStatusDanger,
        ) else base.copy(
            bg = Color(0xFFF4F5F7), bgDeep = Color(0xFFE7E9ED),
            surface = Color(0xFFFFFFFF), surfaceStrong = Color(0xFFFFFFFF),
            surfaceMuted = Color(0xFFEDEFF2), text = Color(0xFF252A31),
            textSoft = Color(0xFF59616B), line = Color(0xFFCCD1D8),
        )
    }
}

val LocalPalette = staticCompositionLocalOf { DayPalette }

/** 警示色（超速等）：橘色，避免與主題紅色按鈕／選取混淆；文字用 contrastInk 自動挑深或白。 */
val WarningOrange = Color(0xFFE8820C)

/**
 * 停用但仍需看得見的圖示／文字（例如播放器不支援的上一首）。
 * 原本用分隔線色，對比只有 1.3–1.7；改為次要文字色 85%，在卡片背景合成後至少 3:1。
 */
val Palette.disabledContent: Color get() = textSoft.copy(alpha = 0.85f)

fun paletteFor(theme: ThemeChoice, accent: AccentTheme = AccentTheme.MIST_BLUE, style: VisualStyle = VisualStyle.ORIGINAL): Palette {
    val base = styledBase(theme == ThemeChoice.NIGHT, style)
    if (style in setOf(VisualStyle.ORIGINAL, VisualStyle.MECHA, VisualStyle.POMPOMPURIN, VisualStyle.SPIDERMAN) && accent == style.defaultAccent) return base
    // 機甲日夜皆深色底：使用者改強調色時也取夜間組，避免深色強調字落在深色卡片上。
    val c = if (theme == ThemeChoice.NIGHT || style == VisualStyle.MECHA) accent.night else accent.day
    return base.copy(accent = Color(c.accent), accentStrong = Color(c.accentStrong), accentSoft = Color(c.accentSoft))
}

fun contrastInk(background: Color): Color {
    val dark = Color.Black
    return if (Contrast.ratio(Color.White.toArgb().toLong(), background.toArgb().toLong()) >=
        Contrast.ratio(dark.toArgb().toLong(), background.toArgb().toLong())) Color.White else dark
}
val Palette.onAccent: Color get() = contrastInk(accent)

@Composable
fun FitTheme(palette: Palette, appearanceOverride: ThemeAppearanceOptions? = null, content: @Composable () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val appearance by ThemeAppearanceStore.state.collectAsState()
    LaunchedEffect(context) { ThemeAppearanceStore.initialize(context) }
    val scheme = if (palette.isNight || palette.artworkStyle == VisualStyle.MECHA) {
        darkColorScheme(
            primary = palette.accent, onPrimary = palette.onAccent,
            background = palette.bg, onBackground = palette.text,
            surface = palette.surface, onSurface = palette.text,
            surfaceVariant = palette.surfaceMuted, onSurfaceVariant = palette.textSoft,
            outline = palette.line, error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.accent, onPrimary = palette.onAccent,
            background = palette.bg, onBackground = palette.text,
            surface = palette.surface, onSurface = palette.text,
            surfaceVariant = palette.surfaceMuted, onSurfaceVariant = palette.textSoft,
            outline = palette.line, error = palette.danger,
        )
    }
    CompositionLocalProvider(LocalPalette provides palette, LocalThemeAppearance provides (appearanceOverride ?: appearance)) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
