package tw.fitcar.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tw.fitcar.launcher.DeviceSupport
import tw.fitcar.launcher.data.AppEntry
import tw.fitcar.launcher.data.DisplaySettings
import tw.fitcar.launcher.data.LauncherState
import tw.fitcar.launcher.data.NavOpenMode
import tw.fitcar.launcher.data.Period
import tw.fitcar.launcher.data.Schedule
import tw.fitcar.launcher.data.ThemeChoice

enum class BindingTarget(val label: String) { NAVIGATION("導航 App"), MUSIC("音樂 App"), SHIELD("測速 App") }

class SettingsData(
    val state: LauncherState,
    val nav: AppEntry?,
    val music: AppEntry?,
    val shield: AppEntry?,
    val canWriteBrightness: Boolean,
    val currentBrightness: Int?,
    val notificationGranted: Boolean,
    val locationGranted: Boolean,
    val bluetoothGranted: Boolean = true,
    val otherHomes: List<AppEntry>,
    val diagnostics: List<Pair<String, String>>,
    val versionName: String,
    val startupStatus: String = "尚無開機啟動紀錄",
)

class SettingsActions(
    val back: () -> Unit,
    val requestBluetooth: (() -> Unit)? = null,
    val setShortcutPages: ((Int) -> Unit)? = null,
    val setAccent: ((AccentTheme) -> Unit)? = null,
    val setStyle: ((VisualStyle) -> Unit)? = null,
    val setCharacterThemesUnlocked: ((Boolean) -> Unit)? = null,
    val updateDisplay: ((DisplaySettings) -> DisplaySettings) -> Unit,
    val setManualBrightness: (Int) -> Unit,
    val restoreAuto: () -> Unit,
    val applyNow: () -> Unit,
    val pickTime: (periodIndex: Int, isStart: Boolean) -> Unit,
    val requestWriteSettings: () -> Unit,
    val requestNotificationAccess: () -> Unit,
    val requestLocation: () -> Unit,
    val bind: (BindingTarget) -> Unit,
    val clearBinding: (BindingTarget) -> Unit,
    val setNavMode: (NavOpenMode) -> Unit,
    val setMediaMode: (tw.fitcar.launcher.data.MediaMode) -> Unit,
    val testSplit: () -> Unit,
    val openOtherHome: (AppEntry) -> Unit,
    val openHomeSettings: () -> Unit,
    val openChecker: () -> Unit,
    /** 儲存回家／公司地址（null = 不提供此設定）。 */
    val savePlaces: ((String, String) -> Unit)? = null,
    val setSpeedAlert: ((Int) -> Unit)? = null,
    val setStartOnBoot: ((Boolean) -> Unit)? = null,
    val openTestTab: ((Int) -> Unit)? = null,
    /** 0.4.41：儲存 3 組自訂常用目的地（null = 不提供此設定）。 */
    val saveFavorites: ((List<tw.fitcar.launcher.nav.FavoritePlace?>) -> Unit)? = null,
    /** 0.4.41：睡眠／勿擾分鐘數（0 = 關閉）。 */
    val setSleepMinutes: ((Int) -> Unit)? = null,
    val savePlaceCoordinates: ((Double?, Double?, Double?, Double?) -> Unit)? = null,
    val setNavigationClipboardCompatibility: ((Boolean) -> Unit)? = null,
)

/**
 * 設定頁的導覽狀態，由 Activity 持有：進入檢測、選 App 等子畫面再返回時，分類、捲動位置與尚未儲存的
 * 天氣授權碼草稿都保留；從桌面重新開啟設定時才重設。切換分類時捲動歸零。
 * 授權碼草稿只在記憶體中，不寫入 SavedState／檔案。
 */
class SettingsNavState {
    var section by mutableStateOf(SETTINGS_SECTIONS.first())
        private set
    var scroll by mutableStateOf(androidx.compose.foundation.ScrollState(0))
        private set
    var weatherKeyDraft by mutableStateOf("")
    fun select(name: String) {
        val target = SettingsSections.resolve(name) ?: return
        if (target == section) return
        section = target; scroll = androidx.compose.foundation.ScrollState(0)
    }
    fun reset() { section = SETTINGS_SECTIONS.first(); scroll = androidx.compose.foundation.ScrollState(0); weatherKeyDraft = "" }
}

// 分類與群組見 SettingsSections（日常 → 初次設定 → 維護 → 診斷）
internal val SETTINGS_SECTIONS get() = SettingsSections.ALL
private val SECTIONS get() = SettingsSections.ALL

@Composable
fun SettingsScreen(data: SettingsData, actions: SettingsActions, nav: SettingsNavState = remember { SettingsNavState() }) {
    val p = LocalPalette.current
    val section = SECTIONS.indexOf(nav.section).coerceAtLeast(0)
    val context = androidx.compose.ui.platform.LocalContext.current
    val characterTaps = remember { HiddenCharacterThemeTaps() }
    // 桌面接管、權限、導航浮動鍵、最近使用共用同一份狀態；回到前景時重讀
    val takeover = rememberTakeoverStatus()
    ThemePageFrame(ThemePage.SETTINGS) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("設定", color = p.text, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            PrimaryButton("返回桌面", actions.back, Modifier.heightIn(min = 72.dp), icon = {
                GlyphIcon(Glyph.HOME, size = 26.dp, tint = p.onAccent)
            })
        }
        Spacer(Modifier.height(16.dp))
        SectionNavLayout(SECTIONS, section, { chosen ->
            if (SECTIONS[chosen] == SettingsSections.CHARACTER_UNLOCK && !CharacterThemeAccess.isUnlocked(data.state.characterThemesUnlocked, data.state.visualStyle)) {
                if (characterTaps.onTap(android.os.SystemClock.elapsedRealtime())) {
                    actions.setCharacterThemesUnlocked?.invoke(true)
                    android.widget.Toast.makeText(context, "角色主題已開啟", android.widget.Toast.LENGTH_SHORT).show()
                }
            } else characterTaps.reset()
            nav.select(SECTIONS[chosen])
        }, contentScrollState = nav.scroll, groupLabels = SettingsSections.GROUP_LABELS, footer = {
            if (p.characterArt && LocalThemeAppearance.current.smallArt) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { ThemeArtwork(112.dp, ThemeArtPose.MUSIC) }
        }) {
                key(SECTIONS.getOrNull(section)) {
                // 以名稱對應，之後調整順序不會接錯頁
                when (SECTIONS.getOrNull(section)) {
                    SettingsSections.APPEARANCE -> AppearanceSection(data, actions)
                    SettingsSections.DISPLAY -> DisplaySection(data, actions)
                    SettingsSections.NAV -> {
                        NavBindingSection(data, actions)
                        NavSection(data, actions)
                        NavOverlaySettings(takeover)
                    }
                    SettingsSections.MUSIC -> {
                        MusicBindingSection(data, actions)
                        AudioIntegrationSection(actions)
                    }
                    SettingsSections.APPS -> {
                        ShortcutSection(data, actions)
                        UsageAndWidgetSettings(takeover)
                        SleepSettings(data, actions)
                    }
                    SettingsSections.WEATHER -> WeatherSettings(nav)
                    SettingsSections.TAKEOVER -> {
                        CompatibilityNotice()
                        StartupSection(data, actions)
                        ShizukuSetupSection(takeover)
                        DesktopTakeoverSettings(takeover)
                        FactoryHomeSection(data, actions)
                        FactoryDisableSection(takeover)
                    }
                    SettingsSections.PERMISSIONS -> {
                        PermissionSection(data, actions)
                        BatterySettings(takeover)
                        AccessibilityCard(takeover.status)
                    }
                    SettingsSections.MAINTENANCE -> {
                        BackupSection()
                        UpdateSection()
                    }
                    SettingsSections.CHECKER -> {
                        CheckerEntrySection(actions)
                        DiagnosticsSection(data)
                    }
                    else -> AboutSection(data)
                }
                val test = when (SECTIONS.getOrNull(section)) {
                    SettingsSections.DISPLAY -> "測試亮度" to CheckerTabs.index(CheckerTabs.BRIGHTNESS)
                    SettingsSections.NAV -> "測試導航與播放器" to CheckerTabs.index(CheckerTabs.MANUAL)
                    SettingsSections.PERMISSIONS -> "重新檢測權限與功能" to CheckerTabs.index("全部結果")
                    SettingsSections.TAKEOVER -> "測試桌面接管與喚醒" to CheckerTabs.index(CheckerTabs.MANUAL)
                    SettingsSections.CHECKER -> "開啟功能測試按鈕" to CheckerTabs.index(CheckerTabs.MANUAL)
                    else -> null
                }
                if (test != null && actions.openTestTab != null) {
                    SecondaryButton(test.first, { actions.openTestTab.invoke(test.second) })
                }
                }
            }
    }
    }
}

@Composable
private fun ToggleRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontSize = 17.sp)
            Hint(desc, size = 14)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.surfaceStrong, uncheckedTrackColor = p.surfaceMuted),
        )
    }
}


@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun WeatherSettings(nav: SettingsNavState) {
    val p = LocalPalette.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val w by tw.fitcar.launcher.weather.WeatherRepository.state.collectAsState()
    var draft by nav::weatherKeyDraft
    Section("天氣（中央氣象署開放資料）") {
        ToggleRow("狀態列顯示天氣", "依 GPS 選最近的氣象署測站，30 分鐘更新一次，保留 5 天紀錄", w.enabled) { v ->
            tw.fitcar.launcher.weather.WeatherRepository.setEnabled(ctx, v)
        }
        Hint("需要自己到 opendata.cwa.gov.tw 註冊會員，在「取得授權碼」複製後貼在下方（免費）。授權碼只存在車機，不寫入任何專案檔案；只向氣象署下載測站資料，不上傳位置。", size = 14)
        StatusLine(w.hasKey, "已填寫授權碼", "尚未填寫授權碼")
        androidx.compose.material3.OutlinedTextField(
            draft, { draft = it }, Modifier.fillMaxWidth(),
            label = { Text(if (w.hasKey) "更換授權碼" else "授權碼") }, singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
        )
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("儲存授權碼", { tw.fitcar.launcher.weather.WeatherRepository.setKey(ctx, draft); draft = "" }, enabled = draft.isNotBlank())
            SecondaryButton("立即更新", { tw.fitcar.launcher.weather.WeatherRepository.refresh(ctx, force = true) }, enabled = w.enabled && w.hasKey && !w.loading)
        }
        if (w.offline) Hint("離線 · 保留上次資料", size = 14)
        w.error?.let { Text(it, color = p.danger, fontSize = 14.sp) }
        w.current?.station?.let { s -> Hint("目前：${s.name} ${s.tempC?.let { "%.1f°C".format(it) } ?: ""} ${s.weather ?: ""}", size = 14, color = p.text) }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSection(data: SettingsData, actions: SettingsActions) {
    val p = LocalPalette.current
    actions.setStyle?.let { setStyle ->
        Section("主題選擇") {
            val unlocked = CharacterThemeAccess.isUnlocked(data.state.characterThemesUnlocked, data.state.visualStyle)
            var confirmHide by remember { mutableStateOf(false) }
            Hint("選一套主題即可套用外觀與建議配色。想微調時，再展開下方「主題細節」；螢幕明暗另到「亮度與日夜」。", size = 14)
            val current = VisualStyle.fromId(data.state.visualStyle)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CharacterThemeAccess.visibleStyles(data.state.characterThemesUnlocked, data.state.visualStyle).forEach { style ->
                    val preview = styledBase(p.isNight, style)
                    Column(
                        Modifier.clip(RadiusMd).background(preview.surface)
                            .border(if (style == current) 2.dp else 1.dp, if (style == current) p.accent else p.line, RadiusMd)
                            .clickable {
                                setStyle(style)
                                actions.setAccent?.invoke(style.defaultAccent)
                            }.padding(16.dp),
                    ) {
                        if (preview.characterArt) CompositionLocalProvider(LocalPalette provides preview) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ThemeArtPose.entries.forEach { pose -> ThemeArtwork(56.dp, pose) }
                            }
                        }
                        Text((if (style == current) "✓ " else "") + style.label, color = preview.text, fontSize = 18.sp)
                        Text(style.description, color = preview.textSoft, fontSize = 14.sp)
                    }
                }
            }
            if (unlocked && actions.setCharacterThemesUnlocked != null) {
                SecondaryButton("隱藏角色主題", {
                    if (CharacterThemeAccess.isCharacter(data.state.visualStyle)) confirmHide = true
                    else actions.setCharacterThemesUnlocked.invoke(false)
                })
            }
            if (confirmHide) androidx.compose.material3.AlertDialog(
                onDismissRequest = { confirmHide = false },
                title = { Text("隱藏角色主題？") },
                text = { Text("目前正在使用角色風格。隱藏後會切回一般風格，其他顯示設定保留。") },
                confirmButton = { PrimaryButton("切回並隱藏", { actions.setCharacterThemesUnlocked?.invoke(false); confirmHide = false }) },
                dismissButton = { SecondaryButton("取消", { confirmHide = false }) },
                containerColor = p.surface,
            )
        }
    }
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }
    Section("主題細節") {
        SecondaryButton(if (detailsExpanded) "收起主題細節" else "調整配色、插畫與透明度", { detailsExpanded = !detailsExpanded })
        if (!detailsExpanded) Hint("已套用主題即可正常使用，這些微調項目可以不設定。", size = 14)
        if (detailsExpanded) {
            actions.setAccent?.let { setAccent ->
                Section("配色") {
                    Hint("按鈕、選取項目與進度條的顏色；日間與夜間會自動調整亮度，文字對比都符合 4.5:1。", size = 14)
                    val current = AccentTheme.fromId(data.state.accentTheme)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccentTheme.entries.forEach { t ->
                            val swatch = androidx.compose.ui.graphics.Color(if (p.isNight) t.night.accent else t.day.accent)
                            Row(
                                Modifier.clip(RadiusMd).background(if (t == current) p.accentSoft else p.surface)
                                    .border(if (t == current) 2.dp else 1.dp, if (t == current) p.accent else p.line, RadiusMd)
                                    .clickable { setAccent(t) }.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                androidx.compose.foundation.layout.Box(Modifier.size(28.dp).clip(RadiusSm).background(swatch))
                                Text(t.label, color = p.text, fontSize = 17.sp)
                            }
                        }
                    }
                }
            }
            ThemeAppearanceSettings()
            Section("自訂桌布") { WallpaperSettings() }
        }
    }
    Hint("想調整螢幕明暗或自動切換時間，請到「亮度與日夜」。", size = 14)
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SleepSettings(data: SettingsData, actions: SettingsActions) {
    actions.setSleepMinutes?.let { setSleep ->
        Section("睡眠／勿擾") {
            Hint("停車（GPS 未達行車速度）且這段時間沒有觸控，桌面換成低亮度大時鐘，並暫停地圖與能量柱。點一下螢幕或開始行車就喚醒。只調本桌面視窗亮度，不寫系統背光。快速設定（狀態列往下拉）也可以立即進入。", size = 14)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tw.fitcar.launcher.system.SleepPolicy.CHOICES.forEach { m ->
                    val label = tw.fitcar.launcher.system.SleepPolicy.label(m)
                    if (data.state.sleepMinutes == m) PrimaryButton(label, {}) else SecondaryButton(label, { setSleep(m) })
                }
            }
        }
    }
}
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DisplaySection(data: SettingsData, actions: SettingsActions) {
    val p = LocalPalette.current
    val d = data.state.display
    Section("系統背光權限") {
        StatusLine(data.canWriteBrightness, "已允許修改系統亮度", "尚未允許：亮度排程不會生效")
        Hint("App 主題（日／夜配色）與系統背光是兩件事。背光只透過 Android「修改系統設定」授權調整，不用黑色遮罩冒充。若原廠車燈調光會覆蓋設定，請到 設定 → 實機檢測 記錄。", size = 14)
        if (!data.canWriteBrightness) PrimaryButton("前往允許", actions.requestWriteSettings)
        data.currentBrightness?.let { Hint("目前系統亮度約 $it%", size = 14) }
    }
    DesktopDimSettings()
    Section("自動排程") {
        ToggleRow("亮度自動排程", "依下列時段調整系統背光", d.autoSchedule) { v -> actions.updateDisplay { it.copy(autoSchedule = v) } }
        ToggleRow("日夜主題自動切換", "夜間時段使用夜間配色", d.autoTheme) { v -> actions.updateDisplay { it.copy(autoTheme = v) } }
        if (!d.autoTheme) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ThemeChoice.entries.forEach { t ->
                    val selected = d.manualTheme == t
                    val label = if (t == ThemeChoice.DAY) "日間配色" else "夜間配色"
                    if (selected) PrimaryButton(label, {}) else SecondaryButton(label, { actions.updateDisplay { it.copy(manualTheme = t) } })
                }
            }
        }
        ToggleRow("平滑漸變", "切換亮度時約 1.5 秒漸變", d.smoothTransition) { v -> actions.updateDisplay { it.copy(smoothTransition = v) } }
    }
    Section("時段") {
        d.periods.forEachIndexed { index, period -> PeriodRow(index, period, actions) }
        Hint("時段可跨日（例如 18:30 → 07:00）。區間邊界、開機與系統時間變更時會重新計算。", size = 14)
    }
    Section("手動亮度") {
        val active = Schedule.activePeriod(d, tw.fitcar.launcher.system.BrightnessController.nowMinutes())
        Text(
            if (data.state.manualOverride) "目前：手動 ${d.manualBrightness}%（到下一個時段邊界自動恢復）"
            else if (d.autoSchedule) "目前：自動（${active?.label ?: "—"} ${active?.brightness ?: d.manualBrightness}%）"
            else "目前：排程關閉，使用手動 ${d.manualBrightness}%",
            color = p.text, fontSize = 16.sp,
        )
        var temp by remember(d.manualBrightness) { mutableFloatStateOf(d.manualBrightness.toFloat()) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("${temp.toInt()}%", color = p.text, fontSize = 18.sp, modifier = Modifier.width(80.dp))
            Slider(
                value = temp, onValueChange = { temp = it }, valueRange = 1f..100f,
                onValueChangeFinished = { actions.setManualBrightness(temp.toInt()) },
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.surfaceMuted),
            )
            SecondaryButton("恢復自動", actions.restoreAuto, enabled = data.state.manualOverride || !d.autoSchedule)
        }
        SecondaryButton("立即套用目前排程", actions.applyNow, enabled = data.canWriteBrightness)
    }
}

@Composable
private fun PeriodRow(index: Int, period: Period, actions: SettingsActions) {
    val p = LocalPalette.current
    var temp by remember(period.brightness) { mutableFloatStateOf(period.brightness.toFloat()) }
    val times: @Composable () -> Unit = {
        Text(period.label, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(80.dp))
        SecondaryButton(Schedule.formatMinutes(period.startMinutes), { actions.pickTime(index, true) })
        Text("→", color = p.textSoft, fontSize = 18.sp)
        SecondaryButton(Schedule.formatMinutes(period.endMinutes), { actions.pickTime(index, false) })
    }
    val slider: @Composable (Modifier) -> Unit = { m ->
        Slider(
            value = temp, onValueChange = { temp = it }, valueRange = 1f..100f,
            onValueChangeFinished = {
                val v = temp.toInt()
                actions.updateDisplay { ds -> ds.copy(periods = ds.periods.mapIndexed { i, pr -> if (i == index) pr.copy(brightness = v) else pr }) }
            },
            modifier = m,
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.surfaceMuted),
        )
    }
    // 窄畫面分兩行，避免亮度滑桿被擠到無法操作
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RadiusMd).background(p.surface).padding(12.dp)) {
        if (maxWidth >= 640.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                times()
                Text("${temp.toInt()}%", color = p.text, fontSize = 17.sp, modifier = Modifier.width(80.dp))
                slider(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { times() }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${temp.toInt()}%", color = p.text, fontSize = 17.sp, modifier = Modifier.width(64.dp))
                    slider(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BindingRow(target: BindingTarget, entry: AppEntry?, key: String?, actions: SettingsActions, note: String) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RadiusMd).background(p.surface).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AppIcon(entry?.icon, 56.dp, component = entry?.component)
        Column(Modifier.weight(1f)) {
            Text(target.label, color = p.textSoft, fontSize = 14.sp)
            Text(
                when {
                    entry != null -> entry.label
                    key != null -> "已綁定的 App 找不到（可能已移除）"
                    else -> "尚未選擇"
                },
                color = if (key != null && entry == null) p.danger else p.text, fontSize = 18.sp,
            )
            Hint(note, size = 14)
        }
        PrimaryButton(if (key == null) "選擇" else "更換", { actions.bind(target) })
        if (key != null) SecondaryButton("清除", { actions.clearBinding(target) })
    }
}

@Composable
private fun NavBindingSection(data: SettingsData, actions: SettingsActions) {
    val b = data.state.bindings
    Section("導航 App 與神盾") {
        Hint("請從車機實際安裝清單選擇。", size = 14)
        BindingRow(BindingTarget.NAVIGATION, data.nav, b.navigation, actions, "左側導航區的開啟對象")
        BindingRow(BindingTarget.SHIELD, data.shield, b.shield, actions, "狀態列入口；警示由神盾官方浮動窗顯示")
        StatusLine(data.locationGranted, "定位已允許：顯示 GPS 車速與目前位置", "定位未允許：不顯示車速與目前位置")
        if (!data.locationGranted) SecondaryButton("允許定位", actions.requestLocation)
        if (data.nav?.component?.packageName == "com.google.android.apps.maps")
            StatusLine(data.notificationGranted, "通知存取已開啟：可顯示 Google 轉彎提示", "通知存取未開啟：不顯示 Google 轉彎提示")
    }
}

@Composable
private fun MusicBindingSection(data: SettingsData, actions: SettingsActions) {
    val b = data.state.bindings
    Section("播放器") {
        Hint("請從實際安裝清單選擇。官方 YT Music 與 Morphe Music 視為不同 App。", size = 14)
        BindingRow(BindingTarget.MUSIC, data.music, b.music, actions, "固定模式只控制此 App；跟隨模式記住最後實際播放的 App")
        tw.fitcar.launcher.data.MediaMode.entries.forEach { mode ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = data.state.mediaMode == mode, onClick = { actions.setMediaMode(mode) })
                Text(if (mode == tw.fitcar.launcher.data.MediaMode.FIXED) "固定播放器" else "跟隨目前播放", color = LocalPalette.current.text, fontSize = 17.sp)
            }
        }
        Hint("跟隨模式：記住最後實際播放的 App，喚醒或重開桌面時優先連接；其他 App 開始播放時可跟隨切換。若播放器已被系統關閉，可用「連接上次播放器」重新開啟。", size = 14)
        StatusLine(data.notificationGranted, "通知存取已開啟：可顯示歌曲與控制播放", "通知存取未開啟：無法顯示歌曲與控制播放")
        if (!data.notificationGranted) SecondaryButton("開啟通知存取", actions.requestNotificationAccess)
        MusicAutoResumeSetting()
        LyricsSetting()
    }
}

@Composable
private fun MusicAutoResumeSetting() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var autoConnect by remember { mutableStateOf(tw.fitcar.launcher.media.MusicAutoResume.autoConnectEnabled(context)) }
    var enabled by remember { mutableStateOf(tw.fitcar.launcher.media.MusicAutoResume.enabled(context)) }
    TakeoverToggle("開機自動連接上次播放器", autoConnect) {
        autoConnect = it
        tw.fitcar.launcher.media.MusicAutoResume.setAutoConnectEnabled(context, it)
    }
    TakeoverToggle("開機自動續播", enabled) {
        enabled = it
        tw.fitcar.launcher.media.MusicAutoResume.setEnabled(context, it)
    }
    Hint("預設：自動連接開啟、自動續播開啟、來源為上次播放器、等待 3 秒。冷開機或螢幕喚醒後只嘗試一次；手動暫停不續播。", size = 14)
    Hint("跟隨模式支援輪流使用 KKBOX、Spotify、YouTube Music；實際續播依播放器支援。熄火前在播放、發動後會自動續播（熄火時車機自動暫停不算手動暫停）。播放器被系統關閉或 60 秒內未就緒時，請手動按播放／連接上次播放器；不自動切換畫面，也不需要開啟系統服務。", size = 14)
}

@Composable
private fun ShortcutSection(data: SettingsData, actions: SettingsActions) {
    actions.setShortcutPages?.let { setPages ->
        val pages = data.state.shortcutPages
        Section("主畫面捷徑") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("－", { setPages(pages - 1) }, enabled = pages > tw.fitcar.launcher.data.ShortcutSlots.MIN_PAGES)
                Text("$pages 頁（${pages * tw.fitcar.launcher.data.ShortcutSlots.PER_PAGE} 格）", color = LocalPalette.current.text, fontSize = 18.sp)
                SecondaryButton("＋", { setPages(pages + 1) }, enabled = pages < tw.fitcar.launcher.data.ShortcutSlots.MAX_PAGES)
            }
            Hint("最多 6 頁 24 格，在主畫面左右滑動換頁。減少頁數時，後面的捷徑只是隱藏，不會刪除。長按捷徑可更換、移除或調整順序。", size = 14)
            if (tw.fitcar.launcher.system.ShortcutPagesAdvice.warn(pages))
                Hint("超過 3 頁時行車中要多次滑動，建議把常用 App 放前 2 頁。", color = LocalPalette.current.danger, size = 14)
        }
    }
}

private fun coordinatePairValid(lat: String, lng: String): Boolean =
    (lat.isBlank() && lng.isBlank()) || tw.fitcar.launcher.nav.PlaceCoordinates.from(lat.toDoubleOrNull(), lng.toDoubleOrNull()) != null

@Composable
private fun CoordinateFields(label: String, lat: String, lng: String, changeLat: (String) -> Unit, changeLng: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(lat, changeLat, Modifier.weight(1f), label = { Text("$label 緯度（選填）") }, singleLine = true)
        OutlinedTextField(lng, changeLng, Modifier.weight(1f), label = { Text("$label 經度（選填）") }, singleLine = true)
    }
}

@Composable
private fun NavSection(data: SettingsData, actions: SettingsActions) {
    val p = LocalPalette.current
    actions.savePlaces?.let { save ->
        Section("常用地點（回家／去公司）") {
            Hint("常用地點只存在車機。Google 地圖優先使用有效座標；導航王會複製地址或座標，開啟後請貼上搜尋。", size = 14)
            var home by remember(data.state.homeAddress) { mutableStateOf(data.state.homeAddress.orEmpty()) }
            var work by remember(data.state.workAddress) { mutableStateOf(data.state.workAddress.orEmpty()) }
            OutlinedTextField(home, { home = it }, Modifier.fillMaxWidth(), label = { Text("住家地址") }, singleLine = true)
            OutlinedTextField(work, { work = it }, Modifier.fillMaxWidth(), label = { Text("公司地址") }, singleLine = true)
            PrimaryButton("儲存", { save(home, work) })
            actions.savePlaceCoordinates?.let { saveCoords ->
                var hLat by remember(data.state.homeLat) { mutableStateOf(data.state.homeLat?.toString().orEmpty()) }
                var hLng by remember(data.state.homeLng) { mutableStateOf(data.state.homeLng?.toString().orEmpty()) }
                var wLat by remember(data.state.workLat) { mutableStateOf(data.state.workLat?.toString().orEmpty()) }
                var wLng by remember(data.state.workLng) { mutableStateOf(data.state.workLng?.toString().orEmpty()) }
                CoordinateFields("住家", hLat, hLng, { hLat = it }, { hLng = it })
                CoordinateFields("公司", wLat, wLng, { wLat = it }, { wLng = it })
                val valid = coordinatePairValid(hLat, hLng) && coordinatePairValid(wLat, wLng)
                if (!valid) Hint("請輸入有效成對座標，或將兩欄留空。", essential = true)
                PrimaryButton("儲存選用座標", { saveCoords(hLat.toDoubleOrNull(), hLng.toDoubleOrNull(), wLat.toDoubleOrNull(), wLng.toDoubleOrNull()) }, enabled = valid)
            }
        }
    }
    actions.saveFavorites?.let { save ->
        Section("常用目的地（另外 3 組）") {
            Hint("回家／去公司之外，再存 3 個常去的地方；主畫面地圖下方「更多」裡一鍵導航，流程與回家／去公司相同。只存在車機。名稱最多 ${tw.fitcar.launcher.nav.FavoritePlaces.LABEL_MAX} 字；地址及座標都清空即刪除該格。", size = 14)
            val saved = data.state.favorites
            val labels = remember(saved) { androidx.compose.runtime.mutableStateListOf(*Array(tw.fitcar.launcher.nav.FavoritePlaces.MAX) { saved.getOrNull(it)?.label.orEmpty() }) }
            val latitudes = remember(saved) { androidx.compose.runtime.mutableStateListOf(*Array(tw.fitcar.launcher.nav.FavoritePlaces.MAX) { saved.getOrNull(it)?.lat?.toString().orEmpty() }) }
            val longitudes = remember(saved) { androidx.compose.runtime.mutableStateListOf(*Array(tw.fitcar.launcher.nav.FavoritePlaces.MAX) { saved.getOrNull(it)?.lng?.toString().orEmpty() }) }
            val addresses = remember(saved) { androidx.compose.runtime.mutableStateListOf(*Array(tw.fitcar.launcher.nav.FavoritePlaces.MAX) { saved.getOrNull(it)?.address.orEmpty() }) }
            repeat(tw.fitcar.launcher.nav.FavoritePlaces.MAX) { i ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(labels[i], { labels[i] = it.take(tw.fitcar.launcher.nav.FavoritePlaces.LABEL_MAX) }, Modifier.weight(1f),
                        label = { Text("名稱 ${i + 1}") }, singleLine = true)
                    OutlinedTextField(addresses[i], { addresses[i] = it }, Modifier.weight(2.4f), label = { Text("地址 ${i + 1}") }, singleLine = true)
                }
                CoordinateFields("目的地 ${i + 1}", latitudes[i], longitudes[i], { latitudes[i] = it }, { longitudes[i] = it })
            }
            val validCoords = latitudes.indices.all { coordinatePairValid(latitudes[it], longitudes[it]) }
            if (!validCoords) Hint("請輸入有效成對座標，或將兩欄留空。", essential = true)
            PrimaryButton("儲存目的地", {
                save(List(tw.fitcar.launcher.nav.FavoritePlaces.MAX) { i -> tw.fitcar.launcher.nav.FavoritePlaces.clean(labels[i], addresses[i], i, latitudes[i].toDoubleOrNull(), longitudes[i].toDoubleOrNull()) })
            }, enabled = validCoords)
        }
    }
    actions.setNavigationClipboardCompatibility?.let { set ->
        Section("導航王剪貼簿備援") {
            ToggleRow("相容模式", "開啟導航 App 前複製目的地，請自行貼上搜尋。", data.state.navigationClipboardCompatibility, set)
        }
    }
    actions.setSpeedAlert?.let { setAlert ->
        val kmh = data.state.speedAlertKmh
        Section("自訂超速提醒") {
            Hint("只比對 GPS 車速與你自訂的門檻，超過時主畫面車速變警示色。不是測速照相或道路速限資料。", size = 14)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("－10", { setAlert(if (kmh <= tw.fitcar.launcher.system.SpeedAlert.MIN) 0 else kmh - 10) }, enabled = kmh > 0)
                Text(if (kmh <= 0) "關閉" else "$kmh km/h", color = p.text, fontSize = 18.sp)
                SecondaryButton("＋10", { setAlert(if (kmh <= 0) 100 else kmh + 10) }, enabled = kmh < tw.fitcar.launcher.system.SpeedAlert.MAX)
            }
        }
    }
    Section("本次行程") {
        val trip by tw.fitcar.launcher.system.TripMeter.state.collectAsState()
        Text(tw.fitcar.launcher.system.Trip.format(trip), color = p.text, fontSize = 18.sp)
        tw.fitcar.launcher.system.Trip.averageKmh(trip)?.let { Text("平均 %.0f km/h · 最高 %.0f km/h".format(it, trip.maxKmh), color = p.textSoft, fontSize = 16.sp) }
        Hint("以 GPS 估算行駛里程、時間與車速，只存在記憶體；停車超過 30 分鐘後再出發會自動重新計算。主畫面狀態列在里程超過 0.1 km 後顯示，點一下看明細。", size = 14)
        SecondaryButton("歸零", { tw.fitcar.launcher.system.TripMeter.reset() })
    }
    SplitArrangementSettings()
    Section("導航全螢幕／實驗功能") {
        NavOpenMode.entries.forEach { mode ->
            Row(
                Modifier.fillMaxWidth().clip(RadiusMd).clickable { actions.setNavMode(mode) }.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = data.state.navOpenMode == mode, onClick = { actions.setNavMode(mode) }, colors = RadioButtonDefaults.colors(selectedColor = p.accent))
                Column {
                    Text(if (mode == NavOpenMode.SPLIT_FIRST) "實驗功能：嘗試左右視窗" else "一律全螢幕", color = p.text, fontSize = 17.sp)
                    Hint(
                        if (mode == NavOpenMode.SPLIT_FIRST) "目標為左側導航、右側音樂與捷徑；系統決定視窗位置，可能需在系統分割列交換左右。"
                        else "直接以全螢幕開啟導航王，按 Home 回到本桌面。",
                        size = 13,
                    )
                }
            }
        }
    }
    Section("實驗功能：左右視窗實測") {
        Text(
            when (data.state.lastSplitResult) {
                true -> "最近一次：偵測到左右側欄尺寸，仍需目視確認"
                false -> "最近一次：未進入分割畫面（已退回全螢幕）"
                null -> "尚未測試"
            },
            color = p.text, fontSize = 16.sp,
        )
        Hint("需先綁定導航 App。測試會開啟側欄並嘗試把導航王開在旁邊，約 2 秒後記錄結果。", size = 14)
        PrimaryButton("測試分割畫面", actions.testSplit, enabled = data.state.bindings.navigation != null)
    }
}

@Composable
private fun PermissionSection(data: SettingsData, actions: SettingsActions) {
    Section("通知存取（音樂資訊）") {
        StatusLine(data.notificationGranted, "已開啟", "未開啟：無法讀取 KKBOX 播放資訊")
        Hint("用於 Android MediaSession 讀取歌曲與控制播放；選定 Google 地圖時也會讀取導航通知文字，只留在記憶體，不保存或上傳。", size = 14)
        SecondaryButton("開啟系統設定", actions.requestNotificationAccess)
    }
    Section("語音控制") {
        Hint("主畫面點「語音」後，使用車機的 Android 語音辨識。支援開啟導航／音樂／神盾、播放／暫停、切歌及亮度調整。", size = 14)
        Hint("Google 地圖可用「導航到某地」，辨識後先確認目的地。語音服務可能需要網路與麥克風權限；本程式不會持續監聽或保存辨識內容。", size = 14)
    }
    Section("定位（GPS 車速）") {
        StatusLine(data.locationGranted, "已允許", "未允許：狀態列不顯示車速")
        Hint("車速由本桌面以 GPS 計算並標示「GPS 車速」，不是神盾的資料。", size = 14)
        if (!data.locationGranted) SecondaryButton("允許定位", actions.requestLocation)
    }
    Section("附近裝置（藍牙連線狀態）") {
        StatusLine(data.bluetoothGranted, "已允許", "未允許：狀態列只顯示藍牙開關")
        Hint("只用來判斷手機是否已用藍牙連上車機，顯示在狀態列；不掃描、不連線其他裝置。", size = 14)
        if (!data.bluetoothGranted) actions.requestBluetooth?.let { SecondaryButton("允許", it) }
    }
    Section("修改系統設定（背光）") {
        StatusLine(data.canWriteBrightness, "已允許", "未允許：亮度排程不會生效")
        SecondaryButton("開啟系統設定", actions.requestWriteSettings)
    }
}

@Composable
private fun StartupSection(data: SettingsData, actions: SettingsActions) {
    Section("開機啟動") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("開機時嘗試開啟車機桌面", color = LocalPalette.current.text, fontSize = 18.sp, modifier = Modifier.weight(1f))
            Switch(checked = data.state.startOnBoot, onCheckedChange = actions.setStartOnBoot,
                modifier = Modifier.semantics { contentDescription = "開機時嘗試開啟車機桌面" })
        }
        Hint("開機時開啟一次，預設關閉。開啟系統服務後，若開機請求被系統擋下，會在開機 3 分鐘內補開一次；倒車畫面出現時一律不開啟。熄火喚醒請用下方「螢幕喚醒時開啟」。", size = 16)
        Hint(data.startupStatus, size = 16)
        Hint("此選項不會改變預設桌面；預設桌面請用下方「設為預設桌面」。", size = 16)
    }
}

@Composable
private fun FactoryHomeSection(data: SettingsData, actions: SettingsActions) {
    Section("開啟原廠桌面") {
        Hint("要使用原廠桌面內的功能時從這裡開啟，自動切回會暫停 10 分鐘。若要永久改回原廠桌面，請用上方「設為預設桌面」在系統視窗中選擇原廠桌面。", size = 14)
        if (data.otherHomes.isEmpty()) Hint("找不到其他桌面。", size = 15)
        data.otherHomes.forEach { home ->
            SecondaryButton("開啟 ${home.label}", { actions.openOtherHome(home) }, Modifier.fillMaxWidth(), icon = { AppIcon(home.icon, 32.dp, component = home.component) })
        }
    }
}

/** 桌面接管最依賴原廠系統：不在已回報實測機型上時，先顯示相容性提醒。 */
@Composable
private fun CompatibilityNotice() {
    val tested = remember { DeviceSupport.isTested(android.os.Build.DEVICE, android.os.Build.VERSION.SDK_INT) }
    Section(if (tested) "測試機型" else "相容性提醒") {
        Hint(DeviceSupport.COMPATIBILITY_NOTE, size = 16, color = if (tested) null else LocalPalette.current.danger)
        if (!tested) Hint("目前裝置（${android.os.Build.MODEL}／${android.os.Build.DEVICE}／Android ${android.os.Build.VERSION.RELEASE}）不在實測清單。", size = 16)
    }
}

@Composable
private fun CheckerEntrySection(actions: SettingsActions) {
    Section("實機檢測") {
        Hint("自動檢查車機硬體、螢幕、權限、KKBOX、分割畫面、亮度與 GPS，並提供手勢、按鍵、背光等互動測試與手動檢查清單，整理出「可改進的地方」。部分建議可一鍵套用，也可匯出報告交給 AI。", size = 14)
        Hint("檢測不會修改系統設定；只有背光測試會暫時調整亮度 4 秒並自動恢復。", size = 14)
        PrimaryButton("開啟實機檢測", actions.openChecker)
    }
}

@Composable
private fun DiagnosticsSection(data: SettingsData) {
    val p = LocalPalette.current
    Section("實機資訊") {
        data.diagnostics.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth()) {
                Text(k, color = p.textSoft, fontSize = 14.sp, modifier = Modifier.width(220.dp))
                Text(v, color = p.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun AboutSection(data: SettingsData) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val installedCode = remember(context) { tw.fitcar.launcher.BuildInfo.versionCode(context) }
    Section("關於") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Hint("個人化啟動器", size = 20, color = LocalPalette.current.text)
                Hint("版本 ${data.versionName}（版本代碼 $installedCode，讀自已安裝套件）", size = 16)
            }
            if (LocalPalette.current.characterArt && LocalThemeAppearance.current.smallArt) ThemeArtwork(120.dp, ThemeArtPose.SHORTCUTS)
        }
        val ink = LocalPalette.current.text
        Hint("測試機型與相容性", size = 18, color = ink)
        Hint(DeviceSupport.COMPATIBILITY_NOTE, size = 16, color = LocalPalette.current.danger)
        Hint("適用條件", size = 18, color = ink)
        Hint(DeviceSupport.basics(), size = 16)
        Hint("已回報實測機型", size = 18, color = ink)
        DeviceSupport.TESTED.forEach { d -> Hint("• ${d.name}：${d.detail}（裝置代號 ${d.device}）。", size = 16) }
        Hint("此機型曾安裝並回報實機檢測；各功能是否通過，以「實機檢測」中本版結果為準。同晶片或同車款的其他車機尚未驗證，不代表支援。", size = 16)
        Hint("待驗證功能（本版未通過實車驗收）", size = 18, color = ink)
        DeviceSupport.PENDING.forEach { Hint("• $it", size = 16) }
        Hint("不提供，改用原廠功能", size = 18, color = ink)
        DeviceSupport.NOT_PROVIDED.forEach { Hint("• $it", size = 16) }
        Hint("綁定 App 或 Android 數值正常，不等於實際功能已通過。手機互聯、倒車影像、DSP／EQ 等仍由原廠 App 提供。", size = 16)
        Hint(DeviceSupport.current(android.os.Build.MANUFACTURER, android.os.Build.MODEL, android.os.Build.DEVICE,
            android.os.Build.VERSION.SDK_INT, android.os.Build.VERSION.RELEASE), size = 14)
        val text = ink
        Hint("最近改版", size = 18, color = text)
        Hint("• 0.4.42：實機檢測新增導航通知除錯快照，預設關閉；僅保留已綁定導航 App 的最新五筆文字，可複製、匯出與清除。原導航提示維持原規則。介面採平面材質、清晰資訊層級，導航列適應 125% 字級。", size = 16)
        Hint("• 0.4.41：主畫面更順（GPS／播放更新不再整頁重組、地圖最高 30 FPS、開啟與喚醒時延後次要工作）；卡片、狀態列、音樂卡與所有 App 圖示改版；新增本次行程小卡、3 組常用目的地、睡眠／勿擾、快速設定抽屜。", size = 16)
        Hint("• 0.4.35：Shizuku 一鍵授權、可停用／還原原廠桌面；修正冷開機可能沒開到桌面、喚醒時把導航拉走。", size = 16)
        Hint("• 0.4.34：設定改為「日常／初次設定／維護／診斷」四群 11 類；主畫面音量改為說明與原廠入口，不再送出音量指令。", size = 16)
        Hint("• 0.4.31：設定返回時保留分類與捲動、狀態字在所有風格清楚、音量檢測以聽感判定、原廠 DSP 入口先檢查是否可開啟。", size = 16)
        Hint("• 0.4.30：設定依用途分頁，新增運動風與動感風、原廠音效入口，以及版本代碼與適用機型說明。", size = 16)
        Hint("• 0.4.29：實機檢測結果依版本與情境保留歷史，增加功能測試入口。", size = 16)
        Hint("• 0.4.27：新增桌面接管：預設桌面確認、adb 指令、原廠桌面切回、喚醒開啟、浮動回桌面鍵、桌面小工具。", size = 16)
        Hint("• 0.4.26：Google 導航提示不再頻繁顯示已過期；等紅燈時保留提示，行駛中久未更新才過期。", size = 16)
        Hint("• 0.4.25：導航王與Google地圖並排在工具列，點一下即切換；音量檢測加記系統音量廣播與設定值變化。", size = 16)
        Hint("• 0.4.24：Google導航時定位地圖常駐、提示區固定；減少通知重掃閃爍，新增導航王快捷鍵。", size = 16)
        Hint("• 0.4.23：新增單次系統目前音量測試、靜音與播放干擾記錄；桌面實際調音仍待驗證。", size = 16)
        Hint("• 0.4.22：新增音量對照檢測與手動聲音回報；未宣稱修復原廠音量或接通原廠語音。", size = 16)
        Hint("• 0.4.21：無 Google 導航通知時回到定位地圖；新增開機嘗試開啟選項，實際效果待車機驗證。", size = 16)
        Hint("• 0.4.20：Google 導航通知支援距離與路名；不從圖示猜方向，舊提示仍會過期。", size = 16)
        Hint("• 0.4.19：「更多」裡的排列不再疊兩層視窗；側欄位置判斷更準、更省電。", size = 16)
        Hint("• 0.4.18：角色主題可隱藏（實機資訊連點五下再開啟）。", size = 16)
        Hint("• 0.4.17：側欄直接回車機桌面、左右排列指引與側欄位置觀察；實體 Home 及原廠音量仍未解。", size = 16)
        var older by remember { mutableStateOf(false) }
        SecondaryButton(if (older) "收起更早版本" else "更早版本", { older = !older })
        if (older) {
            Hint("• 0.4.16：地圖下方按鈕精簡、播放鍵加大、夜間畫面較不刺眼、所有 App 可搜尋並列出最近使用。", size = 14)
            Hint("• 0.4.15：可以匯出／匯入設定；行車時卡片自動變清楚；夜間可只把桌面調暗。", size = 14)
            Hint("• 0.4.14：淺色蜘蛛人主題、各頁插畫、夜間地圖路名更清楚。", size = 14)
            Hint("• 0.4.13：沒有歌詞時以淡化專輯封面當播放卡底圖；選 Google 導航時顯示導航提示，地圖行進方向朝上。", size = 14)
            Hint("• 0.4.12：可自訂桌布、夜間圖片變暗。", size = 14)
            Hint("• 0.4.8–0.4.11：布丁狗、蜘蛛人主題與插畫。", size = 14)
            Hint("• 0.4.7：夜間深色地圖、行車大字、歌詞大字、倒退／快進 15 秒、回家／去公司、超速提醒、本次行程。", size = 14)
            Hint("• 0.4.6 以前：自動檢查新版、附近門牌、記住播放器、桌面歌詞。", size = 14)
        }
    }
}
