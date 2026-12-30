package tw.fitcar.launcher.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import tw.fitcar.launcher.nav.FavoritePlace
import tw.fitcar.launcher.system.BrightnessController
import tw.fitcar.launcher.system.DayPart
import tw.fitcar.launcher.system.Trip
import tw.fitcar.launcher.system.TripMeter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* ---------------- 狀態列裝飾 ---------------- */

/** 狀態列左側淡淡的時段色（清晨／白天／黃昏／夜間），往右漸隱；只是裝飾，不影響日夜主題。 */
internal fun dayPartBrush(part: DayPart, isNight: Boolean): Brush {
    val tint = Color(part.tint)
    return Brush.horizontalGradient(
        0f to tint.copy(alpha = if (isNight) .08f else .10f),
        .6f to tint.copy(alpha = 0f),
    )
}

/** 狀態列底部中央的小握把，提示可以往下拉出快速設定。 */
internal fun Modifier.pullHandle(color: Color): Modifier = this.drawBehind {
    val w = 44.dp.toPx()
    val h = 4.dp.toPx()
    drawRoundRect(color, Offset((size.width - w) / 2f, size.height - h - 3.dp.toPx()), Size(w, h), CornerRadius(h / 2f, h / 2f))
}

/* ---------------- 本次行程小卡 ---------------- */

/** GPS 估算的本次行程：里程、行駛時間、平均速；點一下看明細或歸零。里程未滿 0.1 km 不顯示。 */
@Composable
internal fun TripChip() {
    val p = LocalPalette.current
    val trip by TripMeter.state.collectAsState()
    if (!Trip.visible(trip)) return
    val driving = LocalDriving.current
    var open by remember { mutableStateOf(false) }
    Column(
        Modifier.clip(RadiusMd).background(p.surfaceStrong).border(1.dp, p.line, RadiusMd)
            .clickable { open = true }.heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics { contentDescription = "本次行程 ${Trip.format(trip)}" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("%.1f km".format(trip.distanceM / 1000.0), color = p.text, fontSize = if (driving) 20.sp else 18.sp,
            fontWeight = FontWeight.Medium, maxLines = 1)
        if (!driving) Text(
            Trip.formatDuration(trip.movingMs) + (Trip.averageKmh(trip)?.let { " · 均速 %.0f".format(it) } ?: ""),
            color = p.textSoft, fontSize = TypeScale.NOTE.sp, maxLines = 1,
        )
    }
    if (open) {
        var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
        LaunchedEffect(Unit) { while (true) { now = SystemClock.elapsedRealtime(); delay(30_000) } }
        AlertDialog(
            onDismissRequest = { open = false }, containerColor = p.surface,
            title = { Text("本次行程（GPS 估算）", color = p.text, fontSize = 22.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TripLine("里程", "%.1f km".format(trip.distanceM / 1000.0))
                    TripLine("行駛時間", Trip.formatDuration(trip.movingMs))
                    TripLine("出發至今", Trip.formatDuration(Trip.elapsedMs(trip, now)))
                    TripLine("平均車速", Trip.averageKmh(trip)?.let { "%.0f km/h".format(it) } ?: "行駛 1 分鐘後顯示")
                    TripLine("最高車速", if (trip.maxKmh > 0f) "%.0f km/h".format(trip.maxKmh) else "—")
                    Hint("只用 GPS 計算，不讀取車輛電腦或油耗資料；只存在記憶體，停車 30 分鐘後再出發會自動重算。", size = 14, essential = true)
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("關閉", color = p.accentStrong, fontSize = 18.sp) } },
            dismissButton = { TextButton(onClick = { TripMeter.reset(); open = false }) { Text("歸零", color = p.textSoft, fontSize = 18.sp) } },
        )
    }
}

@Composable
private fun TripLine(label: String, value: String) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = p.textSoft, fontSize = 17.sp)
        Text(value, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}

/* ---------------- 常用目的地 ---------------- */

/** 「更多」對話框內的自訂目的地按鈕。 */
@Composable
internal fun FavoritePlaceButtons(favorites: List<FavoritePlace>, onGo: (FavoritePlace) -> Unit) {
    favorites.forEach { f ->
        SecondaryButton(f.label, { onGo(f) }, Modifier.fillMaxWidth().semantics { contentDescription = "導航到 ${f.label}" },
            icon = { GlyphIcon(Glyph.NAV, size = 20.dp) })
    }
}

/* ---------------- 快速設定抽屜 ---------------- */

/**
 * 從狀態列往下拉出的快速設定：背光、Wi-Fi、藍牙、音量說明、桌面調暗、睡眠、系統設定。
 * 本車機音量由原廠主機控制，這裡只開說明與原廠入口，不送出 Android 音量指令。
 */
@Composable
internal fun BoxScope.QuickSettingsDrawer(open: Boolean, onClose: () -> Unit, actions: HomeActions, allowedNow: () -> Boolean) {
    val p = LocalPalette.current
    AnimatedVisibility(open, enter = fadeIn(tween(140)), exit = fadeOut(tween(120)), modifier = Modifier.matchParentSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .35f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            .semantics { contentDescription = "關閉快速設定" })
    }
    AnimatedVisibility(
        open,
        enter = slideInVertically(tween(200)) { -it } + fadeIn(tween(160)),
        exit = slideOutVertically(tween(160)) { -it } + fadeOut(tween(120)),
        modifier = Modifier.align(Alignment.TopCenter),
    ) {
        QuickSettingsPanel(onClose, actions, allowedNow)
    }
}

@Composable
private fun QuickSettingsPanel(onClose: () -> Unit, actions: HomeActions, allowedNow: () -> Boolean) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val status by tw.fitcar.launcher.system.SystemStatusMonitor.state.collectAsState()
    val indicators = remember(status) { tw.fitcar.launcher.system.StatusIndicators.build(status) }
    val network = indicators.firstOrNull { it.kind == tw.fitcar.launcher.system.IndicatorKind.NETWORK }
    val bluetooth = indicators.firstOrNull { it.kind == tw.fitcar.launcher.system.IndicatorKind.BLUETOOTH }
    var volume by remember { mutableStateOf(false) }
    if (volume) VolumeGuidanceDialog { volume = false }
    FitCard(Modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp).widthIn(max = 760.dp).fillMaxWidth()
        // 面板本身吃掉點擊，不會穿透到底下的遮罩而關閉
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        padding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
        CardTitle("快速設定") { SecondaryButton("收起", onClose) }
        actions.setBrightness?.let { setBrightness ->
            val current = remember { BrightnessController.currentPercent(context) }
            var temp by remember { mutableFloatStateOf((current ?: 50).toFloat()) }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("背光 ${temp.toInt()}%", color = p.text, fontSize = 18.sp, maxLines = 1, modifier = Modifier.widthIn(min = 110.dp))
                Slider(temp, { temp = it }, Modifier.weight(1f).semantics { contentDescription = "系統背光" },
                    valueRange = 1f..100f, onValueChangeFinished = { if (allowedNow()) setBrightness(temp.toInt()) },
                    colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.surfaceMuted))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile("Wi-Fi", network?.label ?: "—", Modifier.weight(1f)) {
                if (allowedNow()) openPanel(context, if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIFI_SETTINGS)
            }
            QuickTile("藍牙", bluetooth?.label ?: "—", Modifier.weight(1f)) {
                if (allowedNow()) openPanel(context, Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_SETTINGS)
            }
            QuickTile("音量", "原廠主機控制", Modifier.weight(1f)) { if (allowedNow()) volume = true }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { DesktopDimShortcut(allowedNow) }
            actions.sleepNow?.let { sleep -> SecondaryButton("睡眠畫面", { onClose(); if (allowedNow()) sleep() }, Modifier.weight(1f)) }
            actions.openSystemSettings?.let { open -> SecondaryButton("系統設定", { onClose(); if (allowedNow()) open() }, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun QuickTile(title: String, state: String, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction)
    Column(
        modifier.pressScale(scale).clip(RadiusMd).background(p.surfaceStrong).border(1.dp, p.line, RadiusMd)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
            .heightIn(min = 72.dp).padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics { contentDescription = "$title，$state" },
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(state, color = p.textSoft, fontSize = TypeScale.NOTE.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun openPanel(context: Context, action: String, fallback: String) {
    val flags = Intent.FLAG_ACTIVITY_NEW_TASK
    try { context.startActivity(Intent(action).addFlags(flags)) }
    catch (_: Exception) {
        try { context.startActivity(Intent(fallback).addFlags(flags)) }
        catch (_: Exception) { Toast.makeText(context, "車機沒有提供這個設定頁", Toast.LENGTH_LONG).show() }
    }
}

/* ---------------- 睡眠畫面 ---------------- */

/**
 * 睡眠／勿擾畫面：近黑底、低亮度大時鐘與目前歌曲；點任何地方喚醒（喚醒那一下不會點到底下按鈕），
 * 開始行車也會自動喚醒。每分鐘微移位置，避免長時間同位置顯示。
 */
@Composable
fun SleepScreen() {
    val media by tw.fitcar.launcher.media.MediaRepository.state.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - now % 60_000L + 50L)
        }
    }
    val time = remember { SimpleDateFormat("HH:mm", Locale.TAIWAN) }
    val date = remember { SimpleDateFormat("M月d日 EEEE", Locale.TAIWAN) }
    val minute = (now / 60_000L % 5L).toInt()
    val ink = Color(0xFF8E959C)
    Box(
        Modifier.fillMaxSize().background(Color(0xF5050607))
            .semantics { contentDescription = "睡眠畫面，點一下喚醒" },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.offset(x = ((minute - 2) * 8).dp, y = ((minute % 3 - 1) * 6).dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(time.format(Date(now)), color = ink, fontSize = 96.sp, fontWeight = FontWeight.Light, lineHeight = 104.sp, maxLines = 1)
            Text(date.format(Date(now)), color = ink.copy(alpha = .8f), fontSize = 22.sp, maxLines = 1)
            if (media.hasSession && media.isPlaying && !media.title.isNullOrBlank()) Text(
                "♪ " + listOfNotNull(media.title, media.artist).joinToString(" · "),
                color = ink.copy(alpha = .8f), fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 640.dp).padding(top = 10.dp),
            )
            Text("點一下螢幕喚醒", color = ink.copy(alpha = .6f), fontSize = 16.sp, modifier = Modifier.padding(top = 18.dp))
        }
    }
}
