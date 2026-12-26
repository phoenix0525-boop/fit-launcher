package tw.fitcar.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tw.fitcar.launcher.nav.GoogleGuidance

/** Preserve room for both lines at 125% and higher system font scale. */
internal fun guidanceStripHeight(fontScale: Float): Float = maxOf(76f, 56f * fontScale + 18f)

@Composable
internal fun GoogleGuidanceStrip(guidance: GoogleGuidance, onOpenMaps: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Row(
        modifier.fillMaxSize()
            .clip(RadiusMd)
            .background(palette.surfaceStrong.copy(alpha = .96f))
            .border(1.dp, palette.line, RadiusMd)
            .combinedClickableCompat(onClick = onOpenMaps)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics { contentDescription = "導航通知：${guidance.primary}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (guidance.arrow.isNotBlank()) {
            Box(Modifier.size(48.dp).clip(RadiusSm).background(palette.accentSoft),
                contentAlignment = Alignment.Center) {
                Text(guidance.arrow, color = palette.accentStrong, fontSize = 28.sp,
                    lineHeight = 32.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                guidance.primary,
                color = palette.text,
                fontSize = 22.sp,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                lineHeight = 27.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            guidance.secondary?.takeIf(String::isNotBlank)?.let {
                Text(
                    it,
                    color = palette.textSoft,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        guidance.distance?.takeIf { !guidance.primary.contains(it) }?.let {
            Text(it, Modifier.widthIn(max = 112.dp), color = palette.text, fontSize = 18.sp, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
