package tw.fitcar.launcher.ui

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Draw only the selected session's current bitmap; no download or old-track cache. */
internal const val PLAYER_COVER_ALPHA = .04f

/**
 * 0.4.41：Android 12 以上把封面模糊後以較高透明度鋪底，再蓋一層卡片色；
 * 合成後封面實際占比 = [BLURRED_COVER_ALPHA] ×（1 − [BLURRED_COVER_SCRIM]）≤ [PLAYER_COVER_ALPHA]，
 * 文字對比與 0.4.40 的檢查相同或更好。Android 11 以下不支援 blur；新機甲色票採 4% 平鋪，保障次要文字對比。
 */
internal const val BLURRED_COVER_ALPHA = .30f
internal const val BLURRED_COVER_SCRIM = .87f

internal fun blurredCoverShare(): Float = BLURRED_COVER_ALPHA * (1f - BLURRED_COVER_SCRIM)

@Composable
internal fun BoxScope.PlayerCoverBackground(art: Bitmap) {
    val bitmap = remember(art) { art.asImageBitmap() }
    val canBlur = Build.VERSION.SDK_INT >= 31
    Image(bitmap, contentDescription = null,
        modifier = Modifier.matchParentSize()
            .then(if (canBlur) Modifier.blur(28.dp) else Modifier)
            .semantics { contentDescription = "無歌詞專輯封面底圖" },
        contentScale = ContentScale.Crop, alpha = if (canBlur) BLURRED_COVER_ALPHA else PLAYER_COVER_ALPHA)
    if (canBlur) Box(Modifier.matchParentSize().background(LocalPalette.current.surface.copy(alpha = BLURRED_COVER_SCRIM)))
}
