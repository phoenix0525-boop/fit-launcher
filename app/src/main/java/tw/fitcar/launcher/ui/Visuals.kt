package tw.fitcar.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 0.4.41 美術統一：間距、卡片質感、按壓回饋集中在這裡，新畫面一律從這裡取值。
 * 原則：日系簡潔、不搶地圖；陰影只在日間且卡片不透明時出現，夜間與桌布／全版主題不加陰影。
 */
object Space {
    val XS: Dp = 4.dp
    val S: Dp = 8.dp
    val M: Dp = 12.dp
    val L: Dp = 16.dp
    val XL: Dp = 24.dp
}

internal object CardLook {
    /** 卡片頂部比底部亮一點（surfaceStrong 混入比例），做出柔和的玻璃面。 */
    const val TOP_HIGHLIGHT_MIX = 0.55f
    /** 外框上緣的亮邊（日／夜）。 */
    const val EDGE_DAY_ALPHA = 0.70f
    const val EDGE_NIGHT_ALPHA = 0.10f
    /** 日間陰影高度與顏色透明度。 */
    val SHADOW: Dp = 6.dp
    const val SHADOW_ALPHA = 0.10f
    /** 按下時縮放比例。 */
    const val PRESSED_SCALE = 0.95f

    /** 是否畫陰影：只在日間、非機甲、卡片完全不透明時（半透明卡片下的陰影會透出成髒污）。 */
    fun shadowed(isNight: Boolean, mecha: Boolean, opacity: Float): Boolean = !isNight && !mecha && opacity >= 0.99f
}

/** 卡片底色：上亮下原色的垂直漸層；[alpha] 沿用原本的卡片透明度設定。 */
internal fun Palette.cardBrush(alpha: Float): Brush = Brush.verticalGradient(
    listOf(lerp(surface, surfaceStrong, CardLook.TOP_HIGHLIGHT_MIX).copy(alpha = alpha), surface.copy(alpha = alpha)),
)

/** 卡片外框：上緣帶一點亮邊，往下回到原本的分隔線色。 */
internal fun Palette.cardEdge(): Brush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = if (isNight) CardLook.EDGE_NIGHT_ALPHA else CardLook.EDGE_DAY_ALPHA), line),
)

/** 主要按鈕（播放鍵等）用的強調色漸層。 */
internal fun Palette.accentBrush(): Brush = Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.10f), accentStrong))

/** 柔和陰影；不符合 [CardLook.shadowed] 時不做任何事。須放在 clip 之前。 */
internal fun Modifier.softShadow(p: Palette, shape: Shape, opacity: Float = 1f, elevation: Dp = CardLook.SHADOW): Modifier =
    if (!CardLook.shadowed(p.isNight, p.artworkStyle == VisualStyle.MECHA, opacity)) this
    else this.shadow(elevation, shape, clip = false,
        ambientColor = Color.Black.copy(alpha = CardLook.SHADOW_ALPHA), spotColor = Color.Black.copy(alpha = CardLook.SHADOW_ALPHA))

/** 按壓縮放動畫值；在 graphicsLayer 內讀取，只觸發重繪、不觸發重組。 */
@Composable
internal fun rememberPressScale(interaction: MutableInteractionSource): State<Float> {
    val pressed by interaction.collectIsPressedAsState()
    return animateFloatAsState(if (pressed) CardLook.PRESSED_SCALE else 1f, tween(if (pressed) 60 else 140), label = "press")
}

internal fun Modifier.pressScale(scale: State<Float>): Modifier = this.graphicsLayer {
    val s = scale.value
    scaleX = s
    scaleY = s
}
