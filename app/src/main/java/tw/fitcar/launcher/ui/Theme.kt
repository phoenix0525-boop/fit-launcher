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
)

val DayPalette = Palette(
    isNight = false,
    bg = Color(0xFFECEFF2), bgDeep = Color(0xFFECEFF2),
    surface = Color(0xFFF7F8FA), surfaceStrong = Color(0xFFF7F8FA), surfaceMuted = Color(0xFFF7F8FA),
    text = Color(0xFF14181F), textSoft = Color(0xFF5C6573), line = Color.Black.copy(alpha = .07f),
    accent = Color(0xFF2E6BE6), accentStrong = Color(0xFF2058C6), accentSoft = Color(0xFFDCE8FB),
    success = Color(0xFF355C48), danger = Color(0xFF8B3732),
)
val NightPalette = Palette(
    isNight = true,
    bg = Color(0xFF0F1318), bgDeep = Color(0xFF0F1318),
    surface = Color(0xFF181E27), surfaceStrong = Color(0xFF181E27), surfaceMuted = Color(0xFF181E27),
    text = Color(0xFFF2F4F8), textSoft = Color(0xFF94A0B2), line = Color.White.copy(alpha = .09f),
    accent = Color(0xFF5B91F5), accentStrong = Color(0xFF9DBDFF), accentSoft = Color(0xFF1C304C),
    success = Color(0xFF93B5A5), danger = Color(0xFFDC958D),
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
            bg = Color(if (night) 0xFF0B0D11 else 0xFF161A20),
            bgDeep = Color(if (night) 0xFF0B0D11 else 0xFF161A20),
            surface = Color(if (night) 0xFF141820 else 0xFF20262F),
            surfaceStrong = Color(if (night) 0xFF141820 else 0xFF20262F),
            surfaceMuted = Color(if (night) 0xFF141820 else 0xFF20262F),
            text = Color(if (night) 0xFFE6EBF2 else 0xFFF4F6F9), textSoft = Color(if (night) 0xFF8590A0 else 0xFF8E99A8),
            textSecondaryToken = Color(if (night) 0xFF748091 else 0xFF8E99A8),
            line = Color(if (night) 0xFFF39C12 else 0xFFE67E22).copy(alpha = if (night) .22f else .30f),
            accent = Color(if (night) 0xFFF97316 else 0xFFEA580C), accentStrong = Color(0xFFFEBF81),
            accentSoft = Color(0xFF3C2415), success = NightStatusSuccess, danger = NightStatusDanger,
            characterArt = true, artworkStyle = VisualStyle.MECHA, accentSub = Color(if (night) 0xFFA78BFA else 0xFF8B5CF6),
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
            bg = Color(if (night) 0xFF1E1814 else 0xFFF5EFE6), bgDeep = Color(if (night) 0xFF1E1814 else 0xFFF5EFE6),
            surface = Color(if (night) 0xFF29211B else 0xFFFCF9F2), surfaceStrong = Color(if (night) 0xFF29211B else 0xFFFCF9F2),
            surfaceMuted = Color(if (night) 0xFF29211B else 0xFFFCF9F2),
            text = Color(if (night) 0xFFF7EFE1 else 0xFF3A2618), textSoft = Color(if (night) 0xFFB5A08B else 0xFF705947),
            textSecondaryToken = Color(if (night) 0xFFB5A08B else 0xFF826B58),
            line = Color(if (night) 0xFFE6C280 else 0xFF6F4E37).copy(alpha = if (night) .14f else .12f),
            accent = Color(if (night) 0xFFEAB308 else 0xFFD99B26),
            accentStrong = Color(if (night) 0xFFFFD46E else 0xFF795012), accentSoft = Color(if (night) 0xFF3C2D16 else 0xFFF8E2BA),
            characterArt = true, artworkStyle = VisualStyle.POMPOMPURIN, accentSub = Color(if (night) 0xFFC68B59 else 0xFF8D5B3C),
        )
        VisualStyle.SPIDERMAN -> base.copy(
            bg = Color(if (night) 0xFF0E131B else 0xFFE9EEF3), bgDeep = Color(if (night) 0xFF0E131B else 0xFFE9EEF3),
            surface = Color(if (night) 0xFF17202C else 0xFFF5F7FA), surfaceStrong = Color(if (night) 0xFF17202C else 0xFFF5F7FA),
            surfaceMuted = Color(if (night) 0xFF17202C else 0xFFF5F7FA),
            text = Color(if (night) 0xFFF1F5F9 else 0xFF131B26), textSoft = Color(if (night) 0xFF8FA3B8 else 0xFF526071),
            line = Color(if (night) 0xFFE63946 else 0xFF1E3A5F).copy(alpha = if (night) .18f else .10f),
            accent = Color(if (night) 0xFFE63946 else 0xFFC82333),
            accentStrong = Color(if (night) 0xFFFFA3A9 else 0xFFAC1F2B), accentSoft = Color(if (night) 0xFF43242F else 0xFFFBE0E2),
            characterArt = true, artworkStyle = VisualStyle.SPIDERMAN, accentSub = Color(if (night) 0xFF3B82F6 else 0xFF1D4E89),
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
    val c = if (theme == ThemeChoice.NIGHT) accent.night else accent.day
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
