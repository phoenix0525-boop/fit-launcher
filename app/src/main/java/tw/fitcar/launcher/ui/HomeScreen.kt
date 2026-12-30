package tw.fitcar.launcher.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import tw.fitcar.launcher.data.AppEntry
import tw.fitcar.launcher.data.ShortcutSlots
import tw.fitcar.launcher.media.MediaUiState
import tw.fitcar.launcher.system.GpsState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 捷徑格的解析結果：empty = 空格；missing = 已綁定但 App 找不到。 */
data class SlotView(val key: String?, val entry: AppEntry?) {
    val isEmpty get() = key == null
    val isMissing get() = key != null && entry == null
}

class HomeActions(
    val openAllApps: () -> Unit,
    val openSettings: () -> Unit,
    val openNav: () -> Unit,
    val openNavFullscreen: () -> Unit,
    val bindNav: () -> Unit,
    val openMusicApp: () -> Unit,
    val bindMusic: () -> Unit,
    val grantNotificationAccess: () -> Unit,
    val playPause: () -> Unit,
    val next: () -> Unit,
    val previous: () -> Unit,
    val seekTo: (Long) -> Unit,
    val openShield: () -> Unit,
    val launchSlot: (Int) -> Unit,
    val pickSlot: (Int) -> Unit,
    val editSlot: (Int) -> Unit,
    val voice: (() -> Unit)? = null,
    val openGoogleNav: (() -> Unit)? = null,
    val goHome: (() -> Unit)? = null,
    val goWork: (() -> Unit)? = null,
    /** 音樂卡快速切換：開啟指定套件的播放器。 */
    val openPlayer: ((String) -> Unit)? = null,
    /** 狀態列「目前位置」在未授權時可直接請求定位。 */
    val requestLocation: (() -> Unit)? = null,
    val openKingNav: (() -> Unit)? = null,
    /** 0.4.41：自訂常用目的地，地址交給與回家／公司相同的導航流程。 */
    val goPlace: ((tw.fitcar.launcher.nav.FavoritePlace) -> Unit)? = null,
    /** 0.4.41 快速設定：設定系統背光（百分比）；null = 不顯示背光滑桿。 */
    val setBrightness: ((Int) -> Unit)? = null,
    val openSystemSettings: (() -> Unit)? = null,
    /** 0.4.41：立即進入睡眠畫面。 */
    val sleepNow: (() -> Unit)? = null,
)

@Composable
fun HomeScreen(
    nav: AppEntry?,
    navModeLabel: String,
    splitResult: Boolean?,
    music: AppEntry?,
    shield: AppEntry?,
    media: MediaUiState,
    gps: GpsState,
    slots: List<SlotView>,
    actions: HomeActions,
    mapContent: @Composable (GpsState, Modifier) -> Unit = { fix, modifier -> FreeMapPanel(fix, modifier) },
    /** 最近播放器（套件, 名稱），固定模式時傳空清單。 */
    recentPlayers: List<Pair<String, String>> = emptyList(),
    hasHome: Boolean = false,
    hasWork: Boolean = false,
    speedAlertKmh: Int = 0,
    /** Test seam for deterministic lyric layout; production uses DesktopLyrics. */
    lyricsContent: (@Composable (MediaUiState) -> Unit)? = null,
    wallpaperOverride: tw.fitcar.launcher.wallpaper.WallpaperState? = null,
    googleGuidanceOverride: tw.fitcar.launcher.nav.GoogleGuidanceState? = null,
    googleGuidanceNow: Long? = null,
    /** 0.4.41：自訂常用目的地（只含已填地址的格子），放在「更多」。 */
    favorites: List<tw.fitcar.launcher.nav.FavoritePlace> = emptyList(),
    stationaryActionsAllowed: Boolean = false,
    stationaryActionsAllowedNow: () -> Boolean = { false },
    /** 測試與既有手動模式可保留一般行駛版面；正式預設自動極簡。 */
    initiallyAutoFocus: Boolean? = null,
) {
    val p = LocalPalette.current
    val driving = rememberDriving(gps)
    // 0.4.41 快速設定抽屜：從狀態列往下拉開啟；主畫面被蓋住時自動收起
    var quickOpen by remember { mutableStateOf(false) }
    val homeVisible = LocalHomeVisible.current
    val quickAllowed = homeVisible && stationaryActionsAllowed && !driving
    LaunchedEffect(quickAllowed) { if (!quickAllowed) quickOpen = false }
    androidx.activity.compose.BackHandler(enabled = quickOpen) { quickOpen = false }
    // 行駛極簡頁／目的地大按鈕頁（純狀態機見 DriveFocusPolicy）
    val context = androidx.compose.ui.platform.LocalContext.current
    val focusPrefs = context.getSharedPreferences("map_preferences", android.content.Context.MODE_PRIVATE)
    val focusRevision by tw.fitcar.launcher.data.BackupStore.revision.collectAsState()
    var focus by remember(focusRevision, initiallyAutoFocus) { mutableStateOf(tw.fitcar.launcher.system.DriveFocusState(autoArmed = initiallyAutoFocus ?: focusPrefs.getBoolean("auto_drive_focus", true))) }
    val toggleAutoFocus: () -> Unit = {
        focus = tw.fitcar.launcher.system.DriveFocusPolicy.toggleAuto(focus)
        if (initiallyAutoFocus == null) focusPrefs.edit().putBoolean("auto_drive_focus", focus.autoArmed).apply()
    }
    var destinationsOpen by remember { mutableStateOf(false) }
    val focusVisible = tw.fitcar.launcher.system.DriveFocusPolicy.visible(focus, driving)
    LaunchedEffect(driving) {
        focus = tw.fitcar.launcher.system.DriveFocusPolicy.onDrivingChanged(focus, driving)
        if (driving && tw.fitcar.launcher.system.DriveFocusPolicy.visible(focus, true)) destinationsOpen = false
    }
    androidx.activity.compose.BackHandler(enabled = destinationsOpen) { destinationsOpen = false }
    androidx.activity.compose.BackHandler(enabled = focusVisible && !destinationsOpen) {
        focus = tw.fitcar.launcher.system.DriveFocusPolicy.exit(focus, driving)
    }
    val wallpaperStore = remember(context) { tw.fitcar.launcher.wallpaper.WallpaperRepository.get(context) }
    val wallpaperState by wallpaperStore.state.collectAsState()
    val wallpaper = wallpaperOverride ?: wallpaperState
    // 固定地圖內容的 composition identity，切換座艙／一般／極簡時只移動位置、保留地圖狀態。
    val latestMap by rememberUpdatedState(mapContent)
    val stableMap = remember { movableContentOf<GpsState, Modifier> { fix, modifier -> latestMap(fix, modifier) } }
    val mapPrefs = context.getSharedPreferences("map_preferences", android.content.Context.MODE_PRIVATE)
    val backupRevision by tw.fitcar.launcher.data.BackupStore.revision.collectAsState()
    val mapControls = remember(backupRevision) { MapPanelControls(mapPrefs.getBoolean("auto_zoom",true)) { mapPrefs.edit().putBoolean("auto_zoom",it).apply() } }
    LaunchedEffect(wallpaperStore) { if (wallpaperOverride == null) wallpaperStore.load() }
    BoxWithConstraints(Modifier.fillMaxSize().background(p.bg)) {
        val spec = remember(maxWidth, maxHeight) { AdaptiveLayout.of(maxWidth.value, maxHeight.value) }
        val gap = spec.gapDp.dp
        val cockpit = spec.arrangement == HomeArrangement.TWO_COLUMN && maxWidth >= 1200.dp && maxHeight >= 700.dp
        // Home artwork is restricted to right-side headers; do not draw behind the map.
        WallpaperLayer(wallpaper, p.isNight, Modifier.matchParentSize())
        val contentPalette = if (wallpaper.visible && !wallpaper.options.showArt) p.copy(characterArt = false) else p
        CompositionLocalProvider(LocalLayoutSpec provides spec, LocalDriving provides driving,
            LocalMapControls provides mapControls, LocalWallpaperActive provides wallpaper.visible, LocalFullThemeActive provides (!cockpit && p.characterArt && p.artworkStyle != VisualStyle.MECHA && LocalThemeAppearance.current.fullTheme), LocalPalette provides contentPalette) {
            // ZX09 的 62/38 寬版維持同一個 Row 和 NavPanel，只切資訊欄，導航狀態不被丟棄。
            if (cockpit || (focusVisible && maxWidth >= 900.dp)) {
                Row(Modifier.fillMaxSize()) {
                    NavPanel(nav, gps, actions, stableMap, hasHome, hasWork, Modifier.weight(.62f).fillMaxHeight(), media.permissionGranted, googleGuidanceOverride, googleGuidanceNow, favorites, quickAllowed, stationaryActionsAllowedNow)
                    if (focusVisible) {
                        DriveFocusPanel(gps, actions, media, music, recentPlayers, lyricsContent, speedAlertKmh,
                            autoArmed = focus.autoArmed,
                            onToggleAuto = toggleAutoFocus,
                            onOpenDestinations = { destinationsOpen = true },
                            onExit = { focus = tw.fitcar.launcher.system.DriveFocusPolicy.exit(focus, driving) },
                            modifier = Modifier.weight(.38f).fillMaxHeight())
                    } else Column(Modifier.weight(.38f).fillMaxHeight().background(p.surface).border(1.dp, p.line).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CockpitStatusBar(gps, actions, speedAlertKmh, if (quickAllowed) ({ if(stationaryActionsAllowedNow()) quickOpen = true }) else null, onEnterFocus = { focus = tw.fitcar.launcher.system.DriveFocusPolicy.enterManual(focus) }, onOpenDestinations = { destinationsOpen = true })
                        CompositionLocalProvider(LocalCockpitIntegrated provides true) {
                            MusicCard(music, media, actions, recentPlayers, Modifier.fillMaxWidth().weight(1f), lyricsContent)
                            ShortcutsCard(slots, actions, Modifier.fillMaxWidth().height(112.dp))
                        }
                    }
                }
            } else if (focusVisible) {
                Column(Modifier.fillMaxSize()) {
                    NavPanel(nav, gps, actions, stableMap, hasHome, hasWork, Modifier.fillMaxWidth().weight(1.2f), media.permissionGranted, googleGuidanceOverride, googleGuidanceNow, favorites, quickAllowed, stationaryActionsAllowedNow)
                    DriveFocusPanel(gps, actions, media, music, recentPlayers, lyricsContent, speedAlertKmh,
                        autoArmed = focus.autoArmed,
                        onToggleAuto = toggleAutoFocus,
                        onOpenDestinations = { destinationsOpen = true },
                        onExit = { focus = tw.fitcar.launcher.system.DriveFocusPolicy.exit(focus, driving) },
                        modifier = Modifier.fillMaxWidth().weight(1f))
                }
            } else Column(Modifier.fillMaxSize().padding(spec.outerDp.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
                StatusBar(shield, gps, actions, speedAlertKmh, onPullDown = if (quickAllowed) ({ if (stationaryActionsAllowedNow()) quickOpen = true }) else null, onEnterFocus = { focus = tw.fitcar.launcher.system.DriveFocusPolicy.enterManual(focus) }, onOpenDestinations = { destinationsOpen = true })
                when (spec.arrangement) {
                    HomeArrangement.TWO_COLUMN -> Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        NavPanel(nav, gps, actions, stableMap, hasHome, hasWork, Modifier.weight(spec.mapWeight).fillMaxHeight(), media.permissionGranted, googleGuidanceOverride, googleGuidanceNow, favorites, quickAllowed, stationaryActionsAllowedNow)
                        Column(Modifier.weight(spec.sideWeight).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            MusicCard(music, media, actions, recentPlayers, Modifier.fillMaxWidth().weight(if (spec.shortHeight) 1.5f else 2.2f), lyricsContent)
                            ShortcutsCard(slots, actions, Modifier.fillMaxWidth().weight(1f))
                        }
                    }
                    // 超寬螢幕：三欄，音樂與捷徑各自有完整高度
                    HomeArrangement.THREE_COLUMN -> Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        NavPanel(nav, gps, actions, stableMap, hasHome, hasWork, Modifier.weight(spec.mapWeight).fillMaxHeight(), media.permissionGranted, googleGuidanceOverride, googleGuidanceNow, favorites, quickAllowed, stationaryActionsAllowedNow)
                        MusicCard(music, media, actions, recentPlayers, Modifier.weight(spec.sideWeight).fillMaxHeight(), lyricsContent)
                        ShortcutsCard(slots, actions, Modifier.weight(spec.sideWeight * 0.8f).fillMaxHeight())
                    }
                    // 直向／正方形：地圖在上，音樂與捷徑並排在下
                    HomeArrangement.STACKED -> {
                        NavPanel(nav, gps, actions, stableMap, hasHome, hasWork, Modifier.fillMaxWidth().weight(spec.mapWeight), media.permissionGranted, googleGuidanceOverride, googleGuidanceNow, favorites, quickAllowed, stationaryActionsAllowedNow)
                        Row(Modifier.fillMaxWidth().weight(spec.sideWeight), horizontalArrangement = Arrangement.spacedBy(gap)) {
                            MusicCard(music, media, actions, recentPlayers, Modifier.weight(1f).fillMaxHeight(), lyricsContent)
                            ShortcutsCard(slots, actions, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
            QuickSettingsDrawer(quickOpen && quickAllowed, { quickOpen = false }, actions, stationaryActionsAllowedNow)
            if (destinationsOpen) DestinationPage(hasHome, hasWork, favorites, driving, actions,
                onClose = { destinationsOpen = false })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CockpitStatusBar(gps: GpsState, actions: HomeActions, speedAlertKmh: Int, onPullDown: (() -> Unit)?, onEnterFocus: () -> Unit = {}, onOpenDestinations: () -> Unit = {}) {
    val p = LocalPalette.current
    val pull = if (onPullDown == null) Modifier else Modifier.pointerInput(onPullDown) {
        var total = 0f
        detectVerticalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
            if (tw.fitcar.launcher.system.QuickSettingsGesture.opens(total / density)) onPullDown()
            total = 0f
        }, onDragCancel = { total = 0f }) { _, dy -> total += dy }
    }.pullHandle(p.textSoft.copy(alpha = .45f)).semantics { contentDescription = "狀態列，往下拉開啟快速設定" }
    Column(Modifier.fillMaxWidth().then(pull).padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Clock(Modifier.weight(1f), big = false)
            SpeedChip(gps, speedAlertKmh)
        }
        if (!LocalDriving.current) {
            StatusIndicatorRow()
            CurrentLocationCard(gps, Modifier.fillMaxWidth(), actions.requestLocation, compactRow = true)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            actions.voice?.let { SecondaryButton("語音", it) }
            SecondaryButton("極簡", onEnterFocus)
            SecondaryButton("目的地", onOpenDestinations)
            SecondaryButton("所有 App", actions.openAllApps)
            SecondaryButton("設定", actions.openSettings, enabled = !LocalDriving.current)
            WeatherChip()
            if (!LocalDriving.current) TripChip()
        }
    }
}

@Composable
fun Clock(modifier: Modifier = Modifier, big: Boolean = true) {
    val p = LocalPalette.current
    // 只顯示到分鐘：對齊整分更新，不必每秒重繪狀態列
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - now % 60_000L + 50L)
        }
    }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.TAIWAN) }
    val dateFormat = remember { SimpleDateFormat("M月d日 EEEE", Locale.TAIWAN) }
    val date = Date(now)
    val large = big && !LocalLayoutSpec.current.compactChrome
    val hasArt = p.characterArt && !LocalDriving.current && (large || !big)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(if (hasArt) Modifier.weight(1f) else Modifier) {
            // 0.4.41：大時鐘 42 sp（行高不變，狀態列與地圖高度不受影響）、等寬數字（換分鐘時不左右跳動）
            Text(timeFormat.format(date), color = p.text, fontSize = if (large) 42.sp else 30.sp, fontWeight = FontWeight.Medium, lineHeight = if (large) 44.sp else 34.sp, maxLines = 1,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum", letterSpacing = 0.5.sp))
            Text(dateFormat.format(date), color = p.textSoft, fontSize = if (large) 15.sp else 13.sp, maxLines = 1)
        }
        if (hasArt && LocalThemeAppearance.current.smallArt) ThemeArtwork(
            if (p.artworkStyle == VisualStyle.MECHA) { if (LocalDriving.current) 40.dp else 56.dp } else 64.dp,
            ThemeArtPose.CLOCK)
    }
}

@Composable
internal fun StatusBar(shield: AppEntry?, gps: GpsState, actions: HomeActions, speedAlertKmh: Int = 0, onPullDown: (() -> Unit)? = null, onEnterFocus: () -> Unit = {}, onOpenDestinations: () -> Unit = {}) {
    val p = LocalPalette.current
    val spec = LocalLayoutSpec.current
    val mecha = p.artworkStyle == VisualStyle.MECHA
    val shape = if (mecha) androidx.compose.foundation.shape.CutCornerShape(12.dp) else androidx.compose.foundation.shape.RoundedCornerShape(p.cardRadiusDp.dp)
    // 0.4.41：時段色只在跨越時段時改變（狀態值相同不重組）
    var part by remember { mutableStateOf(tw.fitcar.launcher.system.DayPart.of(tw.fitcar.launcher.system.BrightnessController.nowMinutes())) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); part = tw.fitcar.launcher.system.DayPart.of(tw.fitcar.launcher.system.BrightnessController.nowMinutes()) } }
    val pull = if (onPullDown == null) Modifier else Modifier.pointerInput(onPullDown) {
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = { if (tw.fitcar.launcher.system.QuickSettingsGesture.opens(total / density)) onPullDown(); total = 0f },
            onDragCancel = { total = 0f },
        ) { _, dy -> total += dy }
    }.pullHandle(p.textSoft.copy(alpha = .45f)).semantics { contentDescription = "狀態列，往下拉開啟快速設定" }
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (spec.compactChrome) 76.dp else 104.dp).softShadow(p, shape).clip(shape)
            .then(if (mecha) Modifier.background(p.surface).border(1.dp, p.line, shape)
                else Modifier.background(p.cardBrush(1f)).background(dayPartBrush(part, p.isNight)).border(1.dp, p.cardEdge(), shape))
            .then(pull)
            .padding(horizontal = if (spec.compactChrome) 12.dp else 18.dp, vertical = if (spec.compactChrome) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (spec.compactChrome) 8.dp else 12.dp),
    ) {
        // 時鐘下方放狀態小標籤，不另外佔用狀態列寬度
        Column(if (spec.compactChrome) Modifier.widthIn(min = 120.dp) else Modifier.width(264.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Clock()
            // 行車中隱藏狀態小標籤（離線、藍牙等），減少一瞥要看的東西
            if (!LocalDriving.current) StatusIndicatorRow()
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(if (spec.compactChrome) 8.dp else 12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            if (spec.showLocationCard) CurrentLocationCard(gps, Modifier.weight(1f), actions.requestLocation) else Spacer(Modifier.weight(1f))
            SpeedChip(gps, speedAlertKmh)
            // 0.4.41：本次行程（GPS 估算）；小螢幕不顯示，改在設定 → 導航查看
            if (!spec.compactChrome) TripChip()
        }
        WeatherChip()
        actions.voice?.let { SecondaryButton("語音", it) }
        SecondaryButton("極簡", onEnterFocus)
        SecondaryButton("目的地", onOpenDestinations)
        SecondaryButton("所有 App", actions.openAllApps, icon = { GlyphIcon(Glyph.GRID, size = 22.dp) })
        SecondaryButton("設定", actions.openSettings, enabled = !LocalDriving.current, icon = { GlyphIcon(Glyph.GEAR, size = 22.dp) })
    }
}

/**
 * GPS 車速（啟動器自行計算，明確標示來源）。自己的 1 秒計時只重算這個小區塊，不再讓整個狀態列每秒重組。
 * 行車中數字放大、只留單位；超過自訂門檻時底色變警示色。
 */
@Composable
private fun SpeedChip(gps: GpsState, alertKmh: Int) {
    val p = LocalPalette.current
    val driving = LocalDriving.current
    val compact = LocalLayoutSpec.current.compactChrome
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    val fresh = remember(tick, gps) { gps.isFresh() }
    var alert by remember { mutableStateOf(false) }
    LaunchedEffect(gps, fresh, alertKmh) { alert = tw.fitcar.launcher.system.SpeedAlert.next(alert, gps.speedKmh, fresh, alertKmh) }
    // 超速改用橘色警示，與品牌紅（主要按鈕、選取）區分
    val bg = if (alert) WarningOrange else p.surfaceStrong
    val fg = if (alert) contrastInk(WarningOrange) else p.text
    Row(
        Modifier.clip(RadiusMd).background(bg).border(1.dp, p.line, RadiusMd).padding(horizontal = 14.dp, vertical = 6.dp)
            .semantics { contentDescription = if (alert) "GPS 車速超過 $alertKmh 公里" else "GPS 車速" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            if (gps.permission && fresh) "%.0f".format(gps.speedKmh ?: 0f) else "—",
            color = fg, fontSize = if (driving) 44.sp else if (compact) 28.sp else 34.sp, fontWeight = FontWeight.Medium,
            lineHeight = if (driving) 48.sp else if (compact) 32.sp else 38.sp, maxLines = 1,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
        )
        CompassBadge(gps, fresh)
        Column {
            Text(if (driving) "km/h" else "GPS km/h", color = fg, fontSize = if (driving) 20.sp else if (compact) 13.sp else 15.sp, maxLines = 1)
            if (!driving) Text(
                when {
                    !gps.permission -> "未授權定位"
                    !gps.providerEnabled -> "GPS 已關閉"
                    fresh -> gps.accuracyM?.let { "精度 ±%.0f m".format(it) } ?: "已定位"
                    else -> "GPS 尚未定位"
                },
                color = if (alert) fg else p.textSoft, fontSize = TypeScale.NOTE.sp, maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NavPanel(nav: AppEntry?, gps: GpsState, actions: HomeActions, mapContent: @Composable (GpsState, Modifier) -> Unit, hasHome: Boolean, hasWork: Boolean, modifier: Modifier, notificationAccess: Boolean, guidanceOverride: tw.fitcar.launcher.nav.GoogleGuidanceState?, guidanceNow: Long?, favorites: List<tw.fitcar.launcher.nav.FavoritePlace> = emptyList(), parkingAllowed: Boolean = false, parkingAllowedNow: () -> Boolean = { false }) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val googleSelected = nav?.component?.packageName?.let { tw.fitcar.launcher.nav.NavNotificationRouter.supportsPackage(it) } == true
    CompositionLocalProvider(LocalFullThemeActive provides false, LocalWallpaperActive provides false) {
    Box(modifier) {
        val guidance by tw.fitcar.launcher.nav.GoogleGuidanceRepository.state.collectAsState()
        val currentGuidance = guidanceOverride ?: guidance
        var guidanceClock by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
        LaunchedEffect(googleSelected) {
            if (googleSelected) while (true) {
                guidanceClock = android.os.SystemClock.elapsedRealtime()
                delay(1000)
            }
        }
        val guidanceNowValue = guidanceNow ?: guidanceClock
        val visibleGuidance = NavigationPanelPolicy.visibleGuidance(
            googleSelected,
            notificationAccess,
            currentGuidance,
            guidanceNowValue,
            gps.speedKmh.takeIf { gps.isFresh() },
        )
        // Keep the same map composition during active/expired/removed notification updates.
        Box(Modifier.fillMaxSize()) {
            mapContent(gps, Modifier.fillMaxSize())
            // 縮放與回到定位改成浮在地圖右下角，不再佔用下方工具列與地圖高度
            MapFloatingControls(Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 84.dp))
        }
        // Only valid fresh text appears above the map; no reserved height, no map recreation.
        visibleGuidance?.let {
            val bg = when (LocalPalette.current.artworkStyle) {
                VisualStyle.POMPOMPURIN -> androidx.compose.ui.graphics.Color(0xFF3A2618)
                VisualStyle.SPIDERMAN -> androidx.compose.ui.graphics.Color(0xFF121924)
                else -> androidx.compose.ui.graphics.Color(0xFF141820)
            }
            val pp = LocalPalette.current
            CompositionLocalProvider(LocalPalette provides pp.copy(surfaceStrong = bg, text = androidx.compose.ui.graphics.Color.White,
                textSoft = androidx.compose.ui.graphics.Color(0xFFF2F4F8), accentStrong = androidx.compose.ui.graphics.Color.White,
                accentSoft = androidx.compose.ui.graphics.Color(0xFF263441), line = if (pp.artworkStyle == VisualStyle.SPIDERMAN) androidx.compose.ui.graphics.Color(0xFFE63946).copy(alpha = .25f) else androidx.compose.ui.graphics.Color.White.copy(alpha = .15f))) {
                Box(Modifier.align(Alignment.TopCenter).padding(12.dp).fillMaxWidth(.95f)
                    .height(guidanceStripHeight(androidx.compose.ui.platform.LocalDensity.current.fontScale).dp)) {
                    GoogleGuidanceStrip(it, actions.openNavFullscreen)
                }
            }
        }
        // 下方只留最常用的動作；其餘收進「更多」，避免換成兩排吃掉地圖高度
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(LocalPalette.current.surface.copy(alpha = .96f)).padding(8.dp).semantics { contentDescription = "地圖工具列" }, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            // 0.4.25：導航王與 Google 地圖固定並排，選定的那顆為主要按鈕；點另一顆即切換綁定並開啟
            val navButtons = NavShortcutPolicy.buttons(NavShortcutPolicy.selected(nav?.label, nav?.component?.packageName))
            navButtons.forEach { b ->
                val onClick = when (b.action) {
                    NavShortcutPolicy.Action.OPEN_CURRENT -> actions.openNavFullscreen
                    NavShortcutPolicy.Action.SELECT_APP -> actions.bindNav
                    NavShortcutPolicy.Action.KING -> actions.openKingNav ?: actions.bindNav
                    NavShortcutPolicy.Action.GOOGLE -> actions.openGoogleNav ?: { openGoogleNavigation(context) }
                }
                if (b.primary) PrimaryButton(b.label, onClick) else SecondaryButton(b.label, onClick)
            }
            // 回家／去公司：設定好地址才顯示（自 0.3.2 線移植）；小螢幕或三顆導航鍵時放進「更多」避免擠壓
            val inline = NavShortcutPolicy.placesInline(LocalLayoutSpec.current.compactChrome, navButtons.size)
            val home = actions.goHome.takeIf { hasHome }
            val work = actions.goWork.takeIf { hasWork }
            if (inline) home?.let { SecondaryButton("回家", it, icon = { GlyphIcon(Glyph.HOME, size = 22.dp) }) }
            if (inline) work?.let { SecondaryButton("去公司", it) }
            Spacer(Modifier.weight(1f))
            UpdateIndicator()
            MoreToolsButton(if (inline) null else home, if (inline) null else work, favorites, actions.goPlace, parkingAllowed, parkingAllowedNow)
        }
    }
}

}

/** 地圖右下角的浮動控制：行車中只留「回到目前位置」，停車時才可切換縮放模式。 */
@Composable
private fun MapFloatingControls(modifier: Modifier) {
    val controls = LocalMapControls.current
    val driving = LocalDriving.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!driving) MapPill(if (controls.autoZoom) "自動縮放" else "手動縮放") { controls.toggleZoom() }
        MapPill("回到目前位置") { controls.returnToPosition() }
    }
}

@Composable
private fun MapPill(text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Text(text,
        Modifier.heightIn(min = 56.dp).clip(RadiusMd).background(p.surfaceStrong.copy(alpha = .94f)).border(1.dp, p.line, RadiusMd)
            .combinedClickableCompat(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        color = p.text, fontSize = if (LocalDriving.current) DriveText.BUTTON.sp else 17.sp, maxLines = 1)
}

/** 不常用的工具集中在「更多」：系統分割、排列、桌面調暗（Google 地圖已移到工具列，與導航王並排）。 */
@Composable
private fun MoreToolsButton(goHome: (() -> Unit)? = null, goWork: (() -> Unit)? = null,
    favorites: List<tw.fitcar.launcher.nav.FavoritePlace> = emptyList(), goPlace: ((tw.fitcar.launcher.nav.FavoritePlace) -> Unit)? = null,
    parkingAllowed: Boolean = false, parkingAllowedNow: () -> Boolean = { false }) {
    var open by remember { mutableStateOf(false) }
    var arrange by remember { mutableStateOf(false) }
    val p = LocalPalette.current
    SecondaryButton("更多", { open = true })
    if (arrange) SplitArrangementPrefsDialog { arrange = false }
    if (open) androidx.compose.material3.AlertDialog(
        onDismissRequest = { open = false }, containerColor = p.surface,
        title = { Text("更多工具", color = p.text, fontSize = 22.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                goHome?.let { go -> SecondaryButton("回家", { open = false; go() }, Modifier.fillMaxWidth()) }
                goWork?.let { go -> SecondaryButton("去公司", { open = false; go() }, Modifier.fillMaxWidth()) }
                // 0.4.41：自訂常用目的地（設定 → 導航 → 常用目的地）
                if (goPlace != null) FavoritePlaceButtons(favorites) { f -> open = false; goPlace(f) }
                SystemSplitShortcut()
                // 先關閉「更多」再開排列指引，不讓對話框一層疊一層
                SecondaryButton("排列", { open = false; arrange = true }, Modifier.fillMaxWidth())
                if (parkingAllowed && !LocalDriving.current) ParkingMemoryCard(parkingAllowedNow)
                else Hint("停車後可查看歷史停車位置", size = 16, essential = true)
                DesktopDimShortcut()
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { open = false }) { Text("關閉", color = p.accentStrong, fontSize = 18.sp) } },
    )
}

/** 天氣（中央氣象署最近測站），點擊看 5 天紀錄；未啟用時不顯示。 */
@Composable
private fun WeatherChip() {
    val p = LocalPalette.current
    val w by tw.fitcar.launcher.weather.WeatherRepository.state.collectAsState()
    if (!w.enabled) return
    var open by remember { mutableStateOf(false) }
    val cur = w.current?.station
    val compact = LocalLayoutSpec.current.compactChrome
    Column(
        Modifier.clip(RadiusMd).background(p.surfaceStrong).border(1.dp, p.line, RadiusMd)
            .combinedClickableCompat(onClick = { open = true }).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            cur?.tempC?.let { "%.0f°".format(it) } ?: "—°",
            color = if (w.error != null && cur == null) p.danger else p.text, fontSize = 24.sp, fontWeight = FontWeight.Medium, maxLines = 1,
        )
        if (!LocalDriving.current) Text(
            when {
                w.offline -> "離線 · 保留上次資料"
                cur == null && w.error != null -> "天氣未更新"
                cur == null -> "讀取中…"
                compact -> cur.weather ?: cur.name
                else -> listOfNotNull(cur.weather, cur.name).joinToString(" · ")
            },
            color = p.textSoft, fontSize = TypeScale.NOTE.sp, maxLines = 1,
        )
    }
    if (open) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { open = false },
            containerColor = p.surface,
            title = { Text("天氣（中央氣象署）", color = p.text, fontSize = 22.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cur != null) {
                        Text(
                            "${cur.name} 測站" + (w.current?.distanceKm?.let { "（距離約 %.0f 公里）".format(it) } ?: "（未定位，使用桃園測站）"),
                            color = p.text, fontSize = 16.sp,
                        )
                        Hint("觀測時間 ${cur.obsTime.replace('T', ' ').take(16)}", size = 14)
                    }
                    if (w.offline) Hint("離線 · 保留上次資料", size = 14)
                    w.error?.let { Text(it, color = p.danger, fontSize = 14.sp) }
                    Text("近 5 天紀錄", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    if (w.history.isEmpty()) Hint("尚無紀錄", size = 14)
                    w.history.forEach { d ->
                        Text(
                            "${d.date.drop(5)}　" +
                                listOfNotNull(d.lowC?.let { "%.0f".format(it) }, d.highC?.let { "%.0f°".format(it) }).joinToString("～") +
                                (d.weather?.let { "　$it" } ?: "") + "　${d.station}",
                            color = p.text, fontSize = 15.sp,
                        )
                    }
                    Hint("資料來源：中央氣象署開放資料平臺", size = 14)
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { open = false }) { Text("關閉", color = p.accentStrong, fontSize = 17.sp) } },
        )
    }
}

/** 指南針：GPS 行進方向箭頭＋方位；停車或低速時顯示「—」。 */
@Composable
private fun CompassBadge(gps: GpsState, fresh: Boolean) {
    val p = LocalPalette.current
    val heading = if (fresh) tw.fitcar.launcher.system.Compass.heading(gps.bearing, gps.speedKmh) else null
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "▲",
            Modifier.rotate(heading ?: 0f),
            color = if (heading != null) p.accent else p.disabledContent,
            fontSize = 20.sp, lineHeight = 22.sp,
        )
        Text(heading?.let { tw.fitcar.launcher.system.Compass.cardinal(it) } ?: "—", color = p.textSoft, fontSize = 14.sp, maxLines = 1)
    }
}

/** Wi-Fi／行動網路／藍牙／USB／電池（有電池時）小標籤，參考 AGAMA 狀態列。 */
@Composable
private fun StatusIndicatorRow() {
    val p = LocalPalette.current
    val status by tw.fitcar.launcher.system.SystemStatusMonitor.state.collectAsState()
    val items = remember(status) { tw.fitcar.launcher.system.StatusIndicators.build(status) }
    val compact = LocalLayoutSpec.current.compactChrome
    // 放在時鐘下方一列：完整版最多 3 個，精簡版只留網路與藍牙
    val shown = if (compact) items.filter { it.kind == tw.fitcar.launcher.system.IndicatorKind.NETWORK || it.kind == tw.fitcar.launcher.system.IndicatorKind.BLUETOOTH }.take(2) else items.take(3)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        shown.forEach { item ->
            Text(
                item.label,
                Modifier.clip(RadiusSm).background(if (item.active) p.accentSoft else p.surfaceMuted).padding(horizontal = 6.dp, vertical = 2.dp),
                color = when { item.warning -> p.danger; item.active -> p.accentStrong; else -> p.textSoft },
                fontSize = TypeScale.NOTE.sp, maxLines = 1,
            )
        }
    }
}

private fun formatMs(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
internal fun MusicCard(music: AppEntry?, media: MediaUiState, actions: HomeActions, recentPlayers: List<Pair<String, String>>, modifier: Modifier, lyricsContent: (@Composable (MediaUiState) -> Unit)? = null, lyricsResultOverride: tw.fitcar.launcher.lyrics.LyricsResult? = null) {
    MechaPanelColors(MechaPanel.MUSIC) {
        MusicCardBody(music, media, actions, recentPlayers, modifier, lyricsContent, lyricsResultOverride)
    }
}

@Composable
private fun MusicCardBody(music: AppEntry?, media: MediaUiState, actions: HomeActions, recentPlayers: List<Pair<String, String>>, modifier: Modifier, lyricsContent: (@Composable (MediaUiState) -> Unit)?, lyricsResultOverride: tw.fitcar.launcher.lyrics.LyricsResult?) {
    val p = LocalPalette.current
    val driving = LocalDriving.current
    val cardGap = if (LocalCockpitIntegrated.current || LocalLayoutSpec.current.shortHeight) 4.dp else 8.dp
    val context = androidx.compose.ui.platform.LocalContext.current
    val lyricsEnabled by tw.fitcar.launcher.lyrics.LyricsRepository.enabled.collectAsState()
    val resumeHint by tw.fitcar.launcher.media.MusicAutoResume.hint.collectAsState()
    LaunchedEffect(context) { tw.fitcar.launcher.lyrics.LyricsRepository.initialize(context) }
    val coverFallback by tw.fitcar.launcher.lyrics.LyricsRepository.coverFallback.collectAsState()
    val lyricResult = lyricsResultOverride ?: if (lyricsEnabled && media.hasSession && media.permissionGranted && lyricsContent == null) rememberLyricsResult(media) else null
    val showCover = tw.fitcar.launcher.lyrics.shouldShowLyricsCover(coverFallback, lyricsEnabled,
        media.hasSession && media.permissionGranted, media.art != null, lyricResult)
    FitCard(modifier, padding = PaddingValues(if (LocalCockpitIntegrated.current) 8.dp else 14.dp),
        backgroundContent = if (showCover) ({ PlayerCoverBackground(media.art!!) }) else null) {
        // A short two-column pane can leave zero height for weighted metadata.
        // Keep player identity and song in the existing header height on these screens.
        val compactTitle = (LocalLayoutSpec.current.shortHeight || lyricsEnabled) && media.hasSession && media.permissionGranted
        if (compactTitle) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    if (!lyricsEnabled) Text(media.playerName ?: music?.label ?: "音樂", color = p.textSoft, fontSize = TypeScale.NOTE.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(media.title ?: "（App 未提供歌名）", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (lyricsEnabled) Text(media.artist ?: "（App 未提供歌手）", color = p.textSoft, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!lyricsEnabled) LyricsEnableButton()
                SecondaryButton("開啟", actions.openMusicApp)
            }
        } else CardTitle(media.playerName ?: music?.label ?: "音樂") {
            if (p.artworkStyle == VisualStyle.MECHA && !LocalDriving.current && LocalThemeAppearance.current.smallArt && !LocalLayoutSpec.current.shortHeight)
                ThemeArtwork(if (p.artworkStyle == VisualStyle.MECHA) 48.dp else 64.dp, ThemeArtPose.MUSIC)
            if (!lyricsEnabled) LyricsEnableButton()
            if (music != null || media.hasSession) SecondaryButton("開啟", actions.openMusicApp)
            else SecondaryButton("選擇音樂 App", actions.bindMusic)
        }
        // 快速切換最近播放器（跟隨模式，至少兩個時才顯示）
        val switchable = recentPlayers.filter { it.first != media.packageName }
        if (recentPlayers.size >= 2 && switchable.isNotEmpty() && !LocalLayoutSpec.current.shortHeight && !lyricsEnabled) actions.openPlayer?.let { open ->
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                switchable.take(2).forEach { (pkg, label) ->
                    Text(
                        label,
                        Modifier.weight(1f, fill = false).heightIn(min = 48.dp).clip(RadiusSm).background(p.surfaceMuted)
                            .combinedClickableCompat(onClick = { open(pkg) }).padding(horizontal = 12.dp, vertical = 12.dp)
                            .semantics { contentDescription = "切換到 $label" },
                        color = p.text, fontSize = if (driving) 20.sp else 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(cardGap))
        // Original lyrics area: opt-in independent lookup, with honest metadata fallback.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val spacious = maxHeight >= (if (LocalCockpitIntegrated.current) 160.dp else 240.dp) && !LocalLayoutSpec.current.shortHeight
        Column(
            Modifier.fillMaxSize().clip(RadiusMd)
                .background(p.surfaceStrong.copy(alpha = if (showCover || LocalFullThemeActive.current) 0f else 1f))
                .then(if (media.hasSession && media.permissionGranted && !lyricsEnabled && p.artworkStyle != VisualStyle.MECHA) Modifier else Modifier.border(1.dp, p.line, RadiusMd))
                .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = if (lyricsEnabled) 3.dp else 6.dp),
            verticalArrangement = Arrangement.spacedBy(if (lyricsEnabled) 4.dp else 6.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (resumeHint.isNotEmpty()) Text(resumeHint, color = p.textSoft, fontSize = 20.sp, textAlign = TextAlign.Center)
            when {
                !media.permissionGranted -> {
                    GlyphIcon(Glyph.MUSIC, size = 32.dp, tint = p.textSoft)
                    Text("尚未授權讀取播放資訊", color = p.text, fontSize = 20.sp, textAlign = TextAlign.Center)
                    Hint("請開啟 車機桌面的「通知存取」，以顯示歌曲與播放控制。", size = 14)
                    PrimaryButton("前往授權", actions.grantNotificationAccess)
                }
                !media.hasSession -> {
                    GlyphIcon(Glyph.MUSIC, size = 32.dp, tint = p.textSoft)
                    Text("播放器待連接", color = p.text, fontSize = 22.sp)
                    Hint("已記住上次播放器；按下方按鈕重新開啟。播放進度由播放器保留。", size = 14)
                    PrimaryButton("連接上次播放器", actions.playPause)
                }
                else -> {
                    val art = media.art
                    if (art != null && spacious && !lyricsEnabled) {
                        val img = remember(art) { art.asImageBitmap() }
                        Image(img, null, Modifier.size(if (LocalCockpitIntegrated.current) 112.dp else 96.dp).combinedClickableCompat(onClick = actions.openMusicApp, onLongClick = { recentPlayers.firstOrNull { it.first != media.packageName }?.let { actions.openPlayer?.invoke(it.first) } ?: actions.openMusicApp() }).softShadow(p, RadiusMd).clip(RadiusMd), contentScale = ContentScale.Crop)
                    }
                    if (!compactTitle) Text(media.title ?: "（App 未提供歌名）", color = p.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = if (spacious) 2 else 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 29.sp, modifier = Modifier.fillMaxWidth())
                    if (!lyricsEnabled) Text(listOfNotNull(media.artist, if (spacious && !lyricsEnabled && !driving) media.album else null).joinToString(" · ").ifEmpty { "（App 未提供歌手）" }, color = p.textSoft, fontSize = if (driving) 20.sp else 18.sp, maxLines = if (driving || lyricsEnabled) 1 else 2, overflow = TextOverflow.Ellipsis)
                    if (lyricsEnabled) { if (lyricsContent != null) lyricsContent(media) else LyricsLines(requireNotNull(lyricResult), media) }
                    else if (spacious) Hint("可在設定 → 音樂與音效 啟用桌面歌詞", size = 14)
                }
            }
        }
        }
        if (media.hasSession) {
            Spacer(Modifier.height(cardGap))
            Progress(media, actions, compact = lyricsEnabled)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                val prev = media.supports(android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                val next = media.supports(android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT)
                // 車用觸控目標：一般畫面播放鍵 64 dp、其他 56 dp；高度不足的小螢幕維持 48 dp
                val roomy = !LocalLayoutSpec.current.shortHeight
                val ctl = if (roomy) 56.dp else 48.dp
                ControlButton(Glyph.PREV, prev, actions.previous, ctl)
                if (media.canSeek) SeekButton("−15", -tw.fitcar.launcher.system.SeekStep.STEP_MS, media, actions, ctl)
                Box(
                    Modifier.size(if (roomy) 64.dp else 48.dp).softShadow(p, CircleShape).clip(CircleShape).background(p.accentBrush()).combinedClickableCompat(onClick = actions.playPause)
                        .semantics { contentDescription = "播放／暫停" },
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphIcon(if (media.isPlaying) Glyph.PAUSE else Glyph.PLAY, size = if (roomy) 32.dp else 24.dp, tint = p.onAccent)
                }
                if (media.canSeek) SeekButton("+15", tw.fitcar.launcher.system.SeekStep.STEP_MS, media, actions, ctl)
                ControlButton(Glyph.NEXT, next, actions.next, ctl)
                VolumeControl(ctl)
            }
        } else VolumeControl()
    }
}

@Composable
private fun ControlButton(glyph: Glyph, enabled: Boolean, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp = 48.dp) {
    val p = LocalPalette.current
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(size).background(p.surface, CircleShape)) {
        GlyphIcon(glyph, size = if (size > 48.dp) 28.dp else 24.dp, tint = if (enabled) p.text else p.disabledContent)
    }
}

/** 倒退／快進 15 秒：行車中比拖曳進度條好按。 */
@Composable
private fun SeekButton(label: String, deltaMs: Long, media: MediaUiState, actions: HomeActions, size: androidx.compose.ui.unit.Dp = 48.dp) {
    val p = LocalPalette.current
    IconButton(
        onClick = { actions.seekTo(tw.fitcar.launcher.system.SeekStep.target(media.livePosition(), deltaMs, media.durationMs)) },
        modifier = Modifier.size(size).semantics { contentDescription = if (deltaMs < 0) "倒退 15 秒" else "快進 15 秒" },
    ) {
        Text(label, color = p.text, fontSize = if (LocalDriving.current) DriveText.BUTTON.sp else 18.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun Progress(media: MediaUiState, actions: HomeActions, compact: Boolean = false) {
    val p = LocalPalette.current
    var position by remember { mutableLongStateOf(media.livePosition()) }
    LaunchedEffect(media) {
        // 只顯示到秒：播放中對齊下一秒更新，暫停時每秒檢查一次即可
        while (true) {
            position = media.livePosition()
            delay(if (media.isPlaying) (1000L - position % 1000L).coerceAtLeast(200L) else 1000L)
        }
    }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val duration = media.durationMs
    var adjust by remember { mutableStateOf(false) }
    val driving = LocalDriving.current
    // 進度條改成單純細條：不再出現 Material 滑桿的直條把手與尾端紅點（容易被看成錯誤標記）。
    // 可拖曳的播放器停車時點一下進度條開「調整播放進度」；行車中用 ±15 秒按鈕。
    val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val adjustable = media.canSeek && !driving
    if (duration > 0) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .combinedClickableCompat(onClick = { if (adjustable) adjust = true })
            .semantics { contentDescription = if (adjustable) "播放進度，點擊調整" else "播放進度" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!compact && !driving) Text(formatMs(position), color = p.textSoft, fontSize = 14.sp, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
            SimpleTrack(fraction, Modifier.weight(1f))
            if (!compact && !driving) Text(if (media.canSeek) formatMs(duration) else "${formatMs(duration)}（不支援拖曳）", color = p.textSoft, fontSize = 14.sp, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
        }
    }
    if (adjust) androidx.compose.material3.AlertDialog(
        onDismissRequest = { adjust = false }, title = { Text("調整播放進度") },
        text = { Slider(value = if (dragging) dragValue else (position.toFloat() / duration).coerceIn(0f, 1f),
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = { actions.seekTo((dragValue * duration).toLong()); dragging = false },
            modifier = Modifier.semantics { contentDescription = "調整播放進度滑桿" }) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { adjust = false }) { Text("關閉") } })

}

/** 無把手、無尾端停止點的細進度條。 */
@Composable
private fun SimpleTrack(fraction: Float, modifier: Modifier) {
    val p = LocalPalette.current
    Box(modifier.height(8.dp).clip(CircleShape).background(p.surfaceMuted)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(CircleShape)
            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(p.accent, p.accentStrong))))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ShortcutsCard(slots: List<SlotView>, actions: HomeActions, modifier: Modifier) {
    MechaPanelColors(MechaPanel.SHORTCUTS) { ShortcutsCardBody(slots, actions, modifier) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutsCardBody(slots: List<SlotView>, actions: HomeActions, modifier: Modifier) {
    val p = LocalPalette.current
    val pages = (slots.size / ShortcutSlots.PER_PAGE).coerceIn(1, ShortcutSlots.MAX_PAGES)
    val pager = rememberPagerState { pages }
    FitCard(modifier, padding = PaddingValues(if (LocalCockpitIntegrated.current) 8.dp else 14.dp)) {
        CardTitle("捷徑") {
            if (p.artworkStyle == VisualStyle.MECHA && !LocalDriving.current && LocalThemeAppearance.current.smallArt && !LocalLayoutSpec.current.shortHeight)
                ThemeArtwork(if (p.artworkStyle == VisualStyle.MECHA) 28.dp else 64.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(pages) { i ->
                    Box(Modifier.size(12.dp).clip(CircleShape).background(if (pager.currentPage == i) p.accent else p.disabledContent))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val oneRow = LocalCockpitIntegrated.current || (maxHeight < 106.dp && maxWidth >= 240.dp)
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val columns = if (oneRow) 4 else 2
                    val rows = if (oneRow) 1 else 2
                    for (row in 0 until rows) {
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (col in 0 until columns) {
                                val index = page * ShortcutSlots.PER_PAGE + row * columns + col
                                ShortcutTile(slots.getOrNull(index) ?: SlotView(null, null), index, actions, Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutTile(slot: SlotView, index: Int, actions: HomeActions, modifier: Modifier) {
    val p = LocalPalette.current
    BoxWithConstraints(modifier) {
    val iconSize = (maxHeight - 12.dp).coerceIn(24.dp, 52.dp)
    // 0.4.41：按下時輕微縮小，放開回彈（只影響繪製，不重組）
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val scale = rememberPressScale(interaction)
    Column(
        Modifier.fillMaxSize().pressScale(scale).clip(RadiusMd).background(if (slot.isEmpty) p.surfaceStrong.copy(alpha = .6f) else p.surfaceStrong)
            .then(if (slot.isEmpty) Modifier.dashedBorder(p.disabledContent, 16.dp) else Modifier.border(1.dp, p.line, RadiusMd))
            .semantics { contentDescription = when { slot.isEmpty -> "新增捷徑"; slot.isMissing -> "App 已移除，點擊重新選擇"; else -> slot.entry?.label.orEmpty() } }
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = {
                    when {
                        slot.isEmpty || slot.isMissing -> actions.pickSlot(index)
                        else -> actions.launchSlot(index)
                    }
                },
                onLongClick = { if (!slot.isEmpty) actions.editSlot(index) },
            )
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when {
            slot.isEmpty -> {
                // 空格：虛線框＋「＋」，一看就知道可以新增
                GlyphIcon(Glyph.PLUS, size = (iconSize * 0.7f), tint = p.disabledContent)
            }
            slot.isMissing -> {
                GlyphIcon(Glyph.PLUS, size = iconSize, tint = p.danger)
            }
            else -> {
                AppIcon(slot.entry?.icon, iconSize, component = slot.entry?.component)
            }
        }
    }
}
}

/** 統一的點擊／長按修飾子。 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.combinedClickableCompat(onClick: () -> Unit, onLongClick: (() -> Unit)? = null): Modifier =
    this.combinedClickable(onClick = onClick, onLongClick = onLongClick)

/** 虛線外框（空捷徑格用）。 */
private fun Modifier.dashedBorder(color: androidx.compose.ui.graphics.Color, radius: androidx.compose.ui.unit.Dp): Modifier = this.drawBehind {
    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx(),
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())))
    drawRoundRect(color = color, style = stroke, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.toPx(), radius.toPx()))
}

/**
 * 行駛極簡頁：只留導航（地圖＋轉向膠囊＋工具列）與音樂，右欄大字車速。
 * 不顯示捷徑、設定、天氣、插畫；退出與目的地皆為大熱區（≥64dp）。
 * 自動開關只在停車時顯示，避免行駛中多一個要讀的控制項。
 */
@Composable
private fun DriveFocusPanel(
    gps: GpsState, actions: HomeActions, media: MediaUiState, music: AppEntry?,
    recentPlayers: List<Pair<String, String>>,
    lyricsContent: (@Composable (MediaUiState) -> Unit)?,
    speedAlertKmh: Int,
    autoArmed: Boolean, onToggleAuto: () -> Unit, onOpenDestinations: () -> Unit,
    onExit: () -> Unit, modifier: Modifier,
) {
    val p = LocalPalette.current
    Column(modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(p.surfaceStrong, p.bgDeep))).border(p.borderWidthDp.dp, p.line).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Clock(Modifier.weight(1f), big = false)
            SpeedChip(gps, speedAlertKmh)
        }
        CompositionLocalProvider(LocalCockpitIntegrated provides true) {
            MusicCard(music, media, actions, recentPlayers, Modifier.fillMaxWidth().weight(1f), lyricsContent)
        }
        // GPS only controls presentation; passenger access is always available.
        SecondaryButton("所有 App", actions.openAllApps, Modifier.fillMaxWidth().heightIn(min = 56.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("目的地", onOpenDestinations, Modifier.weight(1f).heightIn(min = 64.dp))
            PrimaryButton("退出極簡", onExit, Modifier.weight(1f).heightIn(min = 64.dp))
        }
        if (!LocalDriving.current) {
            SecondaryButton(if (autoArmed) "行駛自動極簡：開" else "行駛自動極簡：關",
                onToggleAuto, Modifier.fillMaxWidth().heightIn(min = 56.dp))
        }
    }
}

/**
 * 目的地大按鈕頁：回家／公司／常用目的地，72dp 高、兩欄。
 * 派發沿用既有 goHome/goWork/goPlace（NavLauncher.openPlace → DestinationDispatcher：
 * Google 座標優先、導航王剪貼簿備援）。無目的地時友善空狀態；
 * 行駛中不引導輸入，只提示停車後設定。
 */
@Composable
private fun DestinationPage(
    hasHome: Boolean, hasWork: Boolean,
    favorites: List<tw.fitcar.launcher.nav.FavoritePlace>,
    driving: Boolean, actions: HomeActions, onClose: () -> Unit,
) {
    val p = LocalPalette.current
    val items = tw.fitcar.launcher.nav.DestinationPagePolicy.items(hasHome, hasWork, favorites)
    Column(
        Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(p.bg, p.bgDeep)))
            .combinedClickableCompat(onClick = {})
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("目的地", color = p.text, fontSize = TypeScale.DISPLAY.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, modifier = Modifier.weight(1f))
            SecondaryButton("關閉", onClose, Modifier.height(64.dp).widthIn(min = 120.dp))
        }
        if (items.isEmpty()) {
            Text("還沒設定常用目的地", color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(if (driving) "停車後再到設定填寫回家／公司／常用目的地。"
                 else "到 設定 → 導航與音樂 → 常用地點，填寫回家／公司／常用目的地後，這裡會出現大按鈕。",
                color = p.textSoft, fontSize = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!driving) PrimaryButton("去設定", { onClose(); actions.openSettings() },
                Modifier.height(72.dp).widthIn(min = 200.dp))
        } else {
            items.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { item ->
                        Column(
                            Modifier.weight(1f)
                                .heightIn(min = tw.fitcar.launcher.nav.DestinationPagePolicy.BUTTON_HEIGHT_DP.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(p.cardRadiusDp.dp)).background(p.cardBrush(1f)).border(maxOf(1.5f, p.borderWidthDp).dp, p.cardEdge(), androidx.compose.foundation.shape.RoundedCornerShape(p.cardRadiusDp.dp))
                                .combinedClickableCompat(onClick = {
                                    onClose()
                                    when (item.kind) {
                                        tw.fitcar.launcher.nav.DestinationKind.HOME -> actions.goHome?.invoke()
                                        tw.fitcar.launcher.nav.DestinationKind.WORK -> actions.goWork?.invoke()
                                        tw.fitcar.launcher.nav.DestinationKind.FAVORITE ->
                                            favorites.getOrNull(item.favoriteIndex)?.let { actions.goPlace?.invoke(it) }
                                    }
                                })
                                .semantics { contentDescription = "導航到 ${item.label}" }
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(item.label, color = p.text, fontSize = 28.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.subtitle, color = p.textSoft, fontSize = 17.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Text("點一下即開始導航", color = p.textSoft, fontSize = 18.sp, maxLines = 1)
        }
    }
}
