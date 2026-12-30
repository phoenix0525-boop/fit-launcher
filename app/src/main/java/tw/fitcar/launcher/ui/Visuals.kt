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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 0.4.42 HMI 視覺統一：間距、卡片質感、按壓回饋集中在這裡，新畫面一律從這裡取值。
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
    /** 原廠儀表板式平面材質：日間只有低幅度分層，夜間與半透明卡片不加陰影。 */
    val SHADOW: Dp = 2.dp
    const val SHADOW_ALPHA = 0.07f
    /** 按下時縮放比例。 */
    const val PRESSED_SCALE = 0.95f

    /** 是否畫陰影：只在日間、非機甲、卡片完全不透明時（半透明卡片下的陰影會透出成髒污）。 */
    fun shadowed(isNight: Boolean, mecha: Boolean, opacity: Float): Boolean = !isNight && !mecha && opacity >= 0.99f
}

/** Solid surfaces keep the map and status information visually dominant; preserve transparency controls. */
/** 卡片垂直漸層：surfaceStrong→surface 製造分層；alpha 沿用透明度控制，文字對比以兩端色驗證。 */
internal fun Palette.cardBrush(alpha: Float): Brush =
    Brush.verticalGradient(listOf(surfaceStrong.copy(alpha = alpha), surface.copy(alpha = alpha)))

/** 卡片邊：分隔線色漸層到副強調色（無副色時用 accent 低 alpha），只作邊框不承載文字。 */
internal fun Palette.cardEdge(): Brush =
    Brush.linearGradient(listOf(line, (accentSub ?: accent).copy(alpha = if (isNight) .35f else .28f)))

/** Solid action fill uses the exact color for which onAccent contrast is calculated. */
internal fun Palette.accentBrush(): Brush = SolidColor(accent)

/** 柔和陰影；不符合 [CardLook.shadowed] 時不做任何事。須放在 clip 之前。 */
internal fun Modifier.softShadow(p: Palette, shape: Shape, opacity: Float = 1f, elevation: Dp = p.shadowDp.dp): Modifier =
    if (elevation <= 0.dp || !CardLook.shadowed(p.isNight, p.artworkStyle == VisualStyle.MECHA, opacity)) this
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
