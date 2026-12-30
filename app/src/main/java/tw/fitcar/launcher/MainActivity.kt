package tw.fitcar.launcher

import android.Manifest
import android.app.TimePickerDialog
import android.speech.RecognizerIntent
import tw.fitcar.launcher.nav.GoogleNavigation
import tw.fitcar.launcher.media.MediaListenerService
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.view.KeyEvent
import android.view.MotionEvent
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import androidx.lifecycle.lifecycleScope
import tw.fitcar.launcher.check.AutoChecks
import tw.fitcar.launcher.check.CheckStore
import tw.fitcar.launcher.check.Fix
import tw.fitcar.launcher.check.FixKind
import tw.fitcar.launcher.check.KeyLog
import tw.fitcar.launcher.data.AppEntry
import tw.fitcar.launcher.data.NavOpenMode
import tw.fitcar.launcher.data.AppCatalog
import tw.fitcar.launcher.data.AppRepository
import tw.fitcar.launcher.data.Prefs
import tw.fitcar.launcher.data.Schedule
import tw.fitcar.launcher.data.ShortcutSlots
import tw.fitcar.launcher.media.MediaRepository
import tw.fitcar.launcher.nav.LaunchResult
import tw.fitcar.launcher.nav.NavLauncher
import tw.fitcar.launcher.system.BrightnessController
import tw.fitcar.launcher.system.GpsSpeed
import tw.fitcar.launcher.system.SystemStatusMonitor
import tw.fitcar.launcher.ui.BindingTarget
import tw.fitcar.launcher.ui.CheckerActions
import tw.fitcar.launcher.ui.CheckerScreen
import tw.fitcar.launcher.ui.FitTheme
import tw.fitcar.launcher.ui.FullScreenAppList
import tw.fitcar.launcher.ui.AppGridPolicy
import tw.fitcar.launcher.ui.HomeActions
import tw.fitcar.launcher.ui.HomeScreen
import tw.fitcar.launcher.ui.SettingsActions
import tw.fitcar.launcher.ui.SettingsData
import tw.fitcar.launcher.ui.SettingsScreen
import tw.fitcar.launcher.ui.ShortcutEditDialog
import tw.fitcar.launcher.ui.SlotView
import tw.fitcar.launcher.ui.paletteFor

/** 畫面層級：桌面 → 所有 App／設定／選擇 App（皆為全螢幕）。 */
sealed interface Screen {
    data object Home : Screen
    data object AllApps : Screen
    data object Settings : Screen
    data object Checker : Screen
    data class PickForSlot(val index: Int) : Screen
    data class PickForBinding(val target: BindingTarget, val returnToSettings: Boolean) : Screen
}

class MainActivity : ComponentActivity() {

    private val prefs by lazy { Prefs.get(this) }
    /** 每次 onResume 遞增，讓畫面重新讀取 App 清單與權限狀態。 */
    private var activityResumed by mutableStateOf(false)
    private var resumeTick by mutableIntStateOf(0)
    private var screen by mutableStateOf<Screen>(Screen.Home)
    /** 設定分類與捲動位置；從子畫面返回設定時保留，從桌面開啟時重設。 */
    private val settingsNav = tw.fitcar.launcher.ui.SettingsNavState()
    /** 「所有 App」上方的系統小工具；必須在 onCreate 前註冊 Activity 結果。 */
    private val widgets = tw.fitcar.launcher.ui.DesktopWidgets(this)

    /** 0.4.41 睡眠／勿擾：最後一次觸控或按鍵的時間（不是 Compose 狀態，避免每次觸控都重組）。 */
    private var lastInteraction = SystemClock.elapsedRealtime()
    private var sleeping by mutableStateOf(false)
    /** 喚醒用的那一次觸控整段吃掉（按下到放開），不讓它點到睡眠畫面底下的按鈕。 */
    private var swallowWakeGesture = false
    private var deferredStartup: kotlinx.coroutines.Job? = null

    private fun startVoice() {
        for (action in listOf(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE, Intent.ACTION_VOICE_COMMAND)) {
            try {
                startActivity(Intent(action).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-TW"))
                return
            } catch (_: ActivityNotFoundException) {
                // Public documented fallback only.
            } catch (_: SecurityException) {
                // Try the other standard voice entry before showing the unavailable message.
            }
        }
        toast("車機未提供可用的系統語音服務，請先安裝或啟用語音引擎。")
    }

    private fun selectGoogleNavigation() {
        val app = AppCatalog.apps.value.ifEmpty { AppRepository.launchableApps(this) }
            .firstOrNull { it.component.packageName == GoogleNavigation.PACKAGE }
        if (app == null) { toast("找不到可啟動的 Google 地圖，請先安裝並啟用。 "); return }
        setBinding(BindingTarget.NAVIGATION, app.key)
        handleNav(NavLauncher.open(this, forceFullscreen = true))
    }

    private fun selectNavigationKing() {
        val apps = AppRepository.launchableApps(this).filter {
            tw.fitcar.launcher.nav.NavigationKingShortcut.matches(it.label, it.component.packageName)
        }.distinctBy { it.key }
        fun select(app: tw.fitcar.launcher.data.AppEntry) {
            if (AppRepository.resolve(this, app.key) == null) { toast("導航王已無法啟動，請確認安裝狀態。"); return }
            setBinding(BindingTarget.NAVIGATION, app.key)
            handleNav(NavLauncher.open(this, forceFullscreen = true))
        }
        when {
            apps.isEmpty() -> toast("找不到可啟動的導航王，請先安裝或啟用。")
            apps.size == 1 && apps[0].component.packageName == tw.fitcar.launcher.nav.NavigationKingShortcut.VERIFIED_PACKAGE -> select(apps[0])
            else -> android.app.AlertDialog.Builder(this).setTitle("選擇要切換的導航王")
                .setItems(apps.map { "${it.label}\n${it.component.packageName}" }.toTypedArray()) { _, index -> select(apps[index]) }
                .setNegativeButton("取消", null).show()
        }
    }

    private var parkingCollectJob: kotlinx.coroutines.Job? = null
    private val parkingReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SHUTDOWN || intent.action == Intent.ACTION_SCREEN_OFF) {
                tw.fitcar.launcher.parking.ParkingMemoryController.capture(this@MainActivity, idle = false)
            }
        }
    }

    private fun captureIdleParking() {
        val entry = tw.fitcar.launcher.parking.ParkingMemoryController.capture(this, idle = true) ?: return
        // Nearby address is optional; location remains a reliable coordinate if geocoder is offline.
        lifecycleScope.launch {
            tw.fitcar.launcher.system.RoadGeocoder.lookup(this@MainActivity, entry.lat, entry.lng)?.let {
                tw.fitcar.launcher.parking.ParkingMemoryController.updateAddress(entry.timestampMs, it)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tw.fitcar.launcher.parking.ParkingMemoryController.initialize(this)
        androidx.core.content.ContextCompat.registerReceiver(this, parkingReceiver,
            android.content.IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SHUTDOWN) },
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            tw.fitcar.launcher.update.AppUpdates.cleanupExpired(this@MainActivity)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applyImmersiveMode()
        tw.fitcar.launcher.ui.DesktopDimStore.initialize(this)
        BrightnessController.scheduleNext(this)
        widgets.load()
        setContent { Root() }
    }

    override fun onResume() {
        super.onResume()
        activityResumed=true
        // 回到桌面時直接重新套用桌面調暗；不依賴暫停期間是否剛好發生過重組（避免導航王返回後不再調暗）
        applyDesktopDim()
        resumeTick++
        // 回到桌面就算一次操作；睡眠畫面不會在剛返回時馬上出現
        lastInteraction = SystemClock.elapsedRealtime()
        sleeping = false
        // 第一個畫面需要的：App 清單（背景載入）、播放資訊、GPS、狀態列
        AppCatalog.start(this)
        MediaRepository.refresh(this)
        GpsSpeed.start(this)
        SystemStatusMonitor.start(this)
        MediaListenerService.rescanNavigation()
        // 只延後次要工作；導航提示優先恢復。
        deferredStartup?.cancel()
        deferredStartup = lifecycleScope.launch {
            delay(tw.fitcar.launcher.system.StartupTiming.DEFERRED_MS)
            if (!activityResumed) return@launch
            tw.fitcar.launcher.weather.WeatherRepository.refresh(this@MainActivity)
            CheckStore.load(this@MainActivity)
            tw.fitcar.launcher.system.SecureSettingsHeal.ensureAccessibility(this@MainActivity)
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        lastInteraction = SystemClock.elapsedRealtime()
        if (sleeping && ev.actionMasked == MotionEvent.ACTION_DOWN) {
            sleeping = false
            swallowWakeGesture = true
        }
        if (swallowWakeGesture) {
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) swallowWakeGesture = false
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveMode()
            tw.fitcar.launcher.system.DesktopStartup.confirm(this, intent)
        }
    }

    /** Only this launcher window is immersive; apps opened from it retain their own system-bar policy. */
    private fun applyImmersiveMode() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /** 依目前設定計算並套用本視窗亮度；只影響車機桌面自己的視窗，不寫系統亮度。 */
    private fun applyDesktopDim() {
        val opts = tw.fitcar.launcher.ui.DesktopDimStore.state.value
        val night = tw.fitcar.launcher.system.DesktopDimming.night(prefs.state.value.display, BrightnessController.nowMinutes())
        val dimmed = tw.fitcar.launcher.system.DesktopDimming.window(activityResumed, opts.auto, tw.fitcar.launcher.ui.DesktopDimStore.manual.value, night, opts.percent)
        // 睡眠中只調低本視窗亮度，不寫系統亮度；喚醒後回到原本的桌面調暗結果
        val value = if (sleeping && activityResumed) tw.fitcar.launcher.system.SleepPolicy.WINDOW_BRIGHTNESS else dimmed
        window.attributes = window.attributes.apply { screenBrightness = value }
        tw.fitcar.launcher.ui.DesktopDimStore.active.value = dimmed >= 0f
    }

    override fun onPause() {
        activityResumed=false
        deferredStartup?.cancel()
        deferredStartup = null
        swallowWakeGesture = false
        sleeping=false
        tw.fitcar.launcher.ui.DesktopDimStore.active.value=false
        window.attributes=window.attributes.apply { screenBrightness=-1f }
        super.onPause()
    }

    override fun onStart() {
        super.onStart()
        widgets.start()
        parkingCollectJob?.cancel()
        parkingCollectJob = lifecycleScope.launch {
            GpsSpeed.state.collect {
                if (activityResumed && SystemClock.elapsedRealtime() - lastInteraction >= 180_000L) captureIdleParking()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        parkingCollectJob?.cancel()
        parkingCollectJob = null
        tw.fitcar.launcher.weather.WeatherRepository.stop()
        widgets.stop()
        GpsSpeed.stop()
        SystemStatusMonitor.stop()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(parkingReceiver) }
        super.onDestroy()
    }

    /** 已在桌面時再按 Home：關閉所有覆蓋畫面回到主畫面。 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasExtra(tw.fitcar.launcher.system.DesktopStartup.EXTRA_REQUEST)) {
            setIntent(intent)
            screen = Screen.Home
        }
        if (intent.hasCategory(Intent.CATEGORY_HOME)) screen = Screen.Home
    }

    /** 實機檢測的按鍵測試：使用公開 Activity 回呼記錄後照常交給系統處理。 */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        KeyLog.onKey(event)
        lastInteraction = SystemClock.elapsedRealtime()
        if (sleeping) sleeping = false
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        KeyLog.onKey(event)
        return super.onKeyUp(keyCode, event)
    }

    private fun runChecks() {
        CheckStore.load(this)
        CheckStore.put(this, AutoChecks.run(this), persist = false)
    }

    private fun applyFix(fix: Fix) {
        when (fix.kind) {
            FixKind.NAV_FULLSCREEN -> prefs.update { it.copy(navOpenMode = NavOpenMode.FULLSCREEN) }
            FixKind.NAV_SPLIT -> prefs.update { it.copy(navOpenMode = NavOpenMode.SPLIT_FIRST) }
            FixKind.DISABLE_BRIGHTNESS_SCHEDULE -> {
                prefs.update { it.copy(display = it.display.copy(autoSchedule = false), manualOverride = false) }
                BrightnessController.scheduleNext(this)
            }
            FixKind.BIND_NAV -> setBinding(BindingTarget.NAVIGATION, fix.arg)
            FixKind.BIND_MUSIC -> setBinding(BindingTarget.MUSIC, fix.arg)
            FixKind.BIND_SHIELD -> setBinding(BindingTarget.SHIELD, fix.arg)
            FixKind.OPEN_NOTIFICATION_ACCESS -> openNotificationAccess()
            FixKind.OPEN_WRITE_SETTINGS -> safeStart(BrightnessController.permissionIntent(this), "車機沒有提供修改系統設定頁")
            FixKind.REQUEST_LOCATION -> locationRequest?.invoke()
            FixKind.OPEN_OVERLAY_SETTINGS -> {
                val pkg = fix.arg
                if (pkg == null) toast("找不到神盾") else
                    safeStart(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$pkg")), "車機沒有提供浮動視窗設定頁")
            }
        }
        if (fix.kind != FixKind.OPEN_NOTIFICATION_ACCESS && fix.kind != FixKind.OPEN_WRITE_SETTINGS &&
            fix.kind != FixKind.REQUEST_LOCATION && fix.kind != FixKind.OPEN_OVERLAY_SETTINGS) {
            toast("已套用：${fix.label}")
        }
        runChecks()
    }

    /** 由 Compose 設定的定位權限請求（ActivityResult launcher 只能在 Compose 內建立）。 */
    private var locationRequest: (() -> Unit)? = null

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun safeStart(intent: Intent, fail: String) {
        try { startActivity(intent) } catch (e: ActivityNotFoundException) { toast(fail) } catch (e: SecurityException) { toast(fail) }
    }

    private fun launchKey(key: String?, missing: () -> Unit) {
        val entry = AppRepository.resolve(this, key)
        if (entry == null) { missing(); return }
        safeStart(AppRepository.launchIntent(entry.component), "無法啟動 ${entry.label}")
    }

    private fun showPlaceChoice(place: LaunchResult.PlaceChoice) {
        val label = place.packageName?.let { pkg ->
            runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
        } ?: "導航 App"
        val capability = if (place.acceptsGeo) "有宣告接收地圖搜尋，但尚未驗證會設定目的地。" else "沒有可接收通用地址的入口。"
        val choices = mutableListOf("複製地址並開啟 $label", "使用 Google 導航", "選擇其他地圖 App")
        if (place.acceptsGeo) choices += "測試傳送地址給 $label"
        android.app.AlertDialog.Builder(this)
            .setTitle("回家／公司地址")
            .setItems(choices.toTypedArray()) { _, which ->
                when (which) {
                    0 -> {
                        val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("導航地址", place.address).apply { description.extras = android.os.PersistableBundle().apply { putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true) } })
                        toast("已複製地址；請在導航 App 內搜尋，或使用它的回家／公司快捷鍵。")
                        handleNav(NavLauncher.open(this, forceFullscreen = true))
                    }
                    1 -> safeStart(GoogleNavigation.destinationIntent(place.address), "找不到 Google 地圖，請安裝或選其他 App。")
                    2 -> safeStart(Intent.createChooser(NavLauncher.placeIntent(place.address), "選擇地圖搜尋 App"), "沒有可以接收地址的地圖 App。")
                    3 -> safeStart(NavLauncher.placeIntent(place.address, place.packageName), "導航 App 未接受這個地址。")
                }
            }
            .setNegativeButton("取消", null)
            .setNeutralButton("原因") { _, _ ->
                android.app.AlertDialog.Builder(this).setTitle("地址傳送檢查")
                    .setMessage("$label：$capability\n車機桌面與導航王的常用地點各自儲存，不會自動同步。請在導航王的選單 → 設定 → 樂客會員內設定住家／公司。\n檢查套件：${place.packageName ?: "尚未綁定"}\n通用 geo 接收：${place.acceptsGeo}\n此檢查只確認入口，不能證明已開始導航。")
                    .setPositiveButton("知道了", null).show()
            }.show()
    }

    private fun handleNav(result: LaunchResult) {
        when (result) {
            LaunchResult.Ok -> Unit
            is LaunchResult.PlaceChoice -> showPlaceChoice(result)
            LaunchResult.NotBound -> screen = Screen.PickForBinding(BindingTarget.NAVIGATION, false)
            is LaunchResult.Failed -> toast(result.reason)
        }
    }

    private fun notificationAccessIntent(): Intent =
        if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, MediaRepository.listenerComponent(this).flattenToString())
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }

    private fun openNotificationAccess() {
        try { startActivity(notificationAccessIntent()) }
        catch (e: Exception) { safeStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), "車機沒有提供通知存取設定頁") }
    }

    private fun afterDisplayChange() {
        BrightnessController.scheduleNext(this)
        BrightnessController.applyScheduled(this)
    }

    private fun pickTime(periodIndex: Int, isStart: Boolean) {
        val period = prefs.state.value.display.periods.getOrNull(periodIndex) ?: return
        val current = if (isStart) period.startMinutes else period.endMinutes
        TimePickerDialog(this, { _, h, m ->
            val v = h * 60 + m
            prefs.update { s ->
                s.copy(display = s.display.copy(periods = s.display.periods.mapIndexed { i, p ->
                    if (i != periodIndex) p else if (isStart) p.copy(startMinutes = v) else p.copy(endMinutes = v)
                }))
            }
            afterDisplayChange()
        }, current / 60, current % 60, true).show()
    }

    private fun setBinding(target: BindingTarget, key: String?) {
        prefs.update { s ->
            s.copy(bindings = when (target) {
                BindingTarget.NAVIGATION -> s.bindings.copy(navigation = key)
                BindingTarget.MUSIC -> s.bindings.copy(music = key)
                BindingTarget.SHIELD -> s.bindings.copy(shield = key)
            })
        }
        if (target == BindingTarget.MUSIC) MediaRepository.refresh(this)
        if (target == BindingTarget.NAVIGATION) MediaListenerService.rescanNavigation()
    }

    @Composable
    private fun Root() {
        val state by prefs.state.collectAsState()
        // 0.4.41：播放資訊與 GPS 不在這一層讀取。每秒的 GPS／播放更新只重組用到它們的區塊（HomeHost、睡眠判斷），
        // 不再讓整個桌面、覆蓋畫面與設定頁跟著重組。
        val tick = resumeTick

        // 每 30 秒重新計算日／夜主題（跨日與系統時間變更都會反映）
        var minute by remember { mutableIntStateOf(BrightnessController.nowMinutes()) }
        LaunchedEffect(Unit) { while (true) { minute = BrightnessController.nowMinutes(); delay(30_000) } }
        val dim by tw.fitcar.launcher.ui.DesktopDimStore.state.collectAsState()
        val manualDim by tw.fitcar.launcher.ui.DesktopDimStore.manual.collectAsState()
        val dimNight=tw.fitcar.launcher.system.DesktopDimming.night(state.display,minute)
        var previousDimNight by remember { mutableStateOf(dimNight) }
        LaunchedEffect(dimNight) {
            if(previousDimNight!=dimNight) tw.fitcar.launcher.ui.DesktopDimStore.manual.value=null
            previousDimNight=dimNight
        }
        val dimValue=tw.fitcar.launcher.system.DesktopDimming.window(activityResumed,dim.auto,manualDim,dimNight,dim.percent)
        LaunchedEffect(dimValue, activityResumed, sleeping) { applyDesktopDim() }
        val palette = paletteFor(Schedule.themeFor(state.display, minute), tw.fitcar.launcher.ui.AccentTheme.fromId(state.accentTheme), tw.fitcar.launcher.ui.VisualStyle.fromId(state.visualStyle))
        LaunchedEffect(palette) {
            window.statusBarColor = palette.bg.toArgb()
            window.navigationBarColor = palette.bg.toArgb()
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !palette.isNight
                isAppearanceLightNavigationBars = !palette.isNight
            }
        }

        // App 清單在背景載入並快取（AppCatalog），切換畫面不再於主執行緒重讀
        val apps by AppCatalog.apps.collectAsState()
        val nav = remember(tick, apps, state.bindings.navigation) { AppCatalog.resolve(this, state.bindings.navigation) }
        val music = remember(tick, apps, state.bindings.music) { AppCatalog.resolve(this, state.bindings.music) }
        val shield = remember(tick, apps, state.bindings.shield) { AppCatalog.resolve(this, state.bindings.shield) }
        val slots = remember(tick, apps, state.shortcuts, state.shortcutPages) {
            ShortcutSlots.visible(state.shortcuts, state.shortcutPages).map { SlotView(it, AppCatalog.resolve(this, it)) }
        }
        var editing by remember { mutableStateOf<Int?>(null) }
        var checkerInitialTab by remember { mutableIntStateOf(0) }

        val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            GpsSpeed.start(this)
            resumeTick++
            if (screen == Screen.Checker) runChecks()
        }
        // 天氣：前景時每 5 分鐘檢查一次是否超過 30 分鐘需要更新
        LaunchedEffect(activityResumed) { while (activityResumed) { delay(5 * 60_000L); if (activityResumed) tw.fitcar.launcher.weather.WeatherRepository.refresh(this@MainActivity) } }
        val bluetoothPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            SystemStatusMonitor.start(this)
            resumeTick++
        }
        locationRequest = {
            locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
        LaunchedEffect(screen, tick) { if (screen == Screen.Checker) runChecks() }
        // 行駛安全閘門：起步後自動離開設定／檢測／選 App 等深度操作畫面，回到主畫面。
        // 以 flow 收集判斷，不在 Root 收集 GPS，避免每秒重組整棵樹。
        LaunchedEffect(Unit) {
            var driving = false
            kotlinx.coroutines.flow.combine(GpsSpeed.state, androidx.compose.runtime.snapshotFlow { screen to activityResumed }) { gps, selection -> gps to selection }
                .collect { (gps, selection) ->
                val now = android.os.SystemClock.elapsedRealtime()
                driving = tw.fitcar.launcher.system.DrivingMode.next(
                    driving, gps.speedKmh, gps.isFresh(now),
                    if (gps.fixElapsed > 0) now - gps.fixElapsed else Long.MAX_VALUE,
                )
                if (driving && selection.second && selection.first != Screen.Home && selection.first != Screen.AllApps && screen == selection.first) {
                    screen = Screen.Home
                    toast("行駛中已返回桌面，停車後再設定")
                }
            }
        }

        BackHandler(enabled = screen != Screen.Home) {
            screen = when (val s = screen) {
                is Screen.PickForBinding -> if (s.returnToSettings) Screen.Settings else Screen.Home
                Screen.Checker -> Screen.Settings
                else -> Screen.Home
            }
        }

        // 主畫面動作只建立一次（裡面讀的都是最新狀態），GPS／播放狀態更新時音樂卡與捷徑卡可以跳過重組
        val homeActions = remember {
            HomeActions(
                openAllApps = { screen = Screen.AllApps },
                openSettings = { settingsNav.reset(); screen = Screen.Settings },
                openNav = { handleNav(NavLauncher.open(this@MainActivity)) },
                openNavFullscreen = { handleNav(NavLauncher.open(this@MainActivity, forceFullscreen = true)) },
                bindNav = { screen = Screen.PickForBinding(BindingTarget.NAVIGATION, false) },
                openMusicApp = {
                    tw.fitcar.launcher.media.MusicAutoResume.manualControl()
                    val active = MediaRepository.resumePackage(this@MainActivity)
                    val intent = active?.let { packageManager.getLaunchIntentForPackage(it) }
                    if (intent != null) startActivity(intent)
                    else launchKey(state.bindings.music) { screen = Screen.PickForBinding(BindingTarget.MUSIC, false) }
                },
                bindMusic = { screen = Screen.PickForBinding(BindingTarget.MUSIC, false) },
                grantNotificationAccess = { openNotificationAccess() },
                playPause = {
                    tw.fitcar.launcher.media.MusicAutoResume.manualControl()
                    if (MediaRepository.state.value.hasSession) MediaRepository.playPause()
                    else {
                        val target = MediaRepository.resumePackage(this@MainActivity)
                        val intent = target?.let { packageManager.getLaunchIntentForPackage(it) }
                        if (intent != null) safeStart(intent, "無法開啟上次播放器")
                        else screen = Screen.PickForBinding(BindingTarget.MUSIC, false)
                    }
                },
                next = { MediaRepository.next() },
                previous = { MediaRepository.previous() },
                seekTo = { MediaRepository.seekTo(it) },
                openShield = { launchKey(state.bindings.shield) { screen = Screen.PickForBinding(BindingTarget.SHIELD, false) } },
                launchSlot = { i -> launchKey(state.shortcuts.getOrNull(i)) { screen = Screen.PickForSlot(i) } },
                pickSlot = { i -> screen = Screen.PickForSlot(i) },
                editSlot = { i -> editing = i },
                voice = { startVoice() },
                openGoogleNav = { selectGoogleNavigation() },
                openKingNav = { selectNavigationKing() },
                requestLocation = { locationRequest?.invoke() },
                goHome = { val st = prefs.state.value; handleNav(NavLauncher.openPlace(this@MainActivity, st.homeAddress, st.homeLat, st.homeLng)) },
                goWork = { val st = prefs.state.value; handleNav(NavLauncher.openPlace(this@MainActivity, st.workAddress, st.workLat, st.workLng)) },
                goPlace = { place -> handleNav(NavLauncher.openPlace(this@MainActivity, place.address, place.lat, place.lng)) },
                setBrightness = { v ->
                    if (!BrightnessController.canWrite(this@MainActivity)) {
                        toast("請先允許修改系統設定，才能在這裡調整背光。")
                        safeStart(BrightnessController.permissionIntent(this@MainActivity), "車機沒有提供修改系統設定頁")
                    } else {
                        val value = Schedule.clampBrightness(v)
                        prefs.update { st -> st.copy(display = st.display.copy(manualBrightness = value), manualOverride = true) }
                        BrightnessController.apply(this@MainActivity, value, smooth = false)
                        BrightnessController.scheduleNext(this@MainActivity)
                    }
                },
                openSystemSettings = { safeStart(Intent(Settings.ACTION_SETTINGS), "無法開啟系統設定") },
                sleepNow = { if (activityResumed && GpsSpeed.state.value.allowsStationaryFeatures()) {
                    tw.fitcar.launcher.parking.ParkingMemoryController.capture(this@MainActivity, idle = false)
                    sleeping = true
                } },
                openPlayer = { pkg ->
                    tw.fitcar.launcher.media.MusicAutoResume.manualControl()
                    val intent = packageManager.getLaunchIntentForPackage(pkg)
                    if (intent != null) safeStart(intent, "無法開啟播放器") else Toast.makeText(this@MainActivity, "找不到這個播放器", Toast.LENGTH_SHORT).show()
                },
            )
        }
        FitTheme(palette) {
            tw.fitcar.launcher.ui.AutoUpdateNotice()
            Box(Modifier.fillMaxSize()) {
                val overlayOpen = screen != Screen.Home
                // 睡眠判斷：自己讀 GPS，只有這個小區塊每秒重組
                SleepController(state.sleepMinutes, homeVisible = !overlayOpen)
                // 主畫面常駐：切到設定／所有 App 時不銷毀地圖與播放卡，返回時不必重新載入
                Box(if (overlayOpen || sleeping) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize()) {
                    // 睡眠中也視為「看不到主畫面」：地圖暫停繪製、能量柱停止
                    CompositionLocalProvider(tw.fitcar.launcher.ui.LocalHomeVisible provides (!overlayOpen && !sleeping)) {
                    HomeHost(state, nav, music, shield, slots, homeActions, tick)
                    }
                }
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                    contentKey = { it::class },
                    label = "screen",
                ) { target ->
                // 覆蓋畫面攔下所有觸控，避免點到底下的主畫面
                if (target != Screen.Home) Box(
                    Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                ) {
                when (val s = target) {
                    Screen.Home -> Unit
                    Screen.AllApps -> CompositionLocalProvider(tw.fitcar.launcher.ui.LocalDriving provides rememberDrivingFromGps()) {
                        // 最近使用只存在車機；行車中自動隱藏搜尋框
                        val recentApps = if (AppGridPolicy.ALL_APPS.showRecent) remember(tick, screen, apps) {
                            // 自己的紀錄在前；已允許使用情況存取時以系統紀錄補足（只讀、只存在車機）
                            tw.fitcar.launcher.data.AppUsagePolicy.merge(tw.fitcar.launcher.data.AppUsage.recent(this@MainActivity),
                                tw.fitcar.launcher.system.LauncherPermissions.recentPackages(this@MainActivity)) { pkg ->
                                apps.firstOrNull { it.component.packageName == pkg }?.key
                            }
                        } else emptyList()
                        FullScreenAppList(
                            title = "所有 App",
                            subtitle = "共 ${apps.size} 個可啟動的 App",
                            apps = apps,
                            backLabel = "返回桌面",
                            onBack = { screen = Screen.Home },
                            onSelect = { app ->
                                tw.fitcar.launcher.data.AppUsage.record(this@MainActivity, app.key)
                                safeStart(AppRepository.launchIntent(app.component), "無法啟動 ${app.label}")
                            },
                            recentKeys = if (AppGridPolicy.ALL_APPS.showRecent) recentApps else emptyList(),
                            searchable = AppGridPolicy.ALL_APPS.searchable,
                            fixedColumns = AppGridPolicy.ALL_APPS.fixedColumns,
                            header = if (AppGridPolicy.ALL_APPS.showHeader) ({ widgets.Panel() }) else null,
                        )
                    }
                    is Screen.PickForSlot -> FullScreenAppList(
                        title = "選擇捷徑 App",
                        subtitle = "第 ${s.index / ShortcutSlots.PER_PAGE + 1} 頁・第 ${s.index % ShortcutSlots.PER_PAGE + 1} 格",
                        apps = apps,
                        backLabel = "取消",
                        selectedKey = state.shortcuts.getOrNull(s.index),
                        onBack = { screen = Screen.Home },
                        onSelect = { app ->
                            prefs.update { st -> st.copy(shortcuts = ShortcutSlots.replace(st.shortcuts, s.index, app.key)) }
                            screen = Screen.Home
                        },
                    )
                    is Screen.PickForBinding -> FullScreenAppList(
                        title = "選擇${s.target.label}",
                        subtitle = "從車機實際安裝的 App 中選擇",
                        apps = apps,
                        backLabel = "取消",
                        selectedKey = when (s.target) {
                            BindingTarget.NAVIGATION -> state.bindings.navigation
                            BindingTarget.MUSIC -> state.bindings.music
                            BindingTarget.SHIELD -> state.bindings.shield
                        },
                        onBack = { screen = if (s.returnToSettings) Screen.Settings else Screen.Home },
                        onSelect = { app: AppEntry ->
                            setBinding(s.target, app.key)
                            screen = if (s.returnToSettings) Screen.Settings else Screen.Home
                        },
                    )
                    Screen.Checker -> CheckerScreen(
                        CheckerActions(
                            back = { screen = Screen.Settings },
                            rerun = { runChecks() },
                            applyFix = { applyFix(it) },
                            startSplitTest = {
                                if (state.bindings.navigation == null) {
                                    toast("請先綁定導航 App")
                                } else {
                                    prefs.update { st -> st.copy(navOpenMode = NavOpenMode.SPLIT_FIRST) }
                                    handleNav(NavLauncher.open(this@MainActivity))
                                }
                            },
                            requestLocation = { locationRequest?.invoke() },
                            requestWriteSettings = { safeStart(BrightnessController.permissionIntent(this@MainActivity), "車機沒有提供修改系統設定頁") },
                            runManualAction = { action ->
                                fun launchTest(intent: Intent?): String? {
                                    if (intent == null) return "找不到對應 App；請先安裝，或到設定的「導航」或「音樂與音效」選擇，測試仍待確認。"
                                    return try { startActivity(intent); null }
                                    catch (_: Exception) { "開啟失敗；請檢查 App 與系統限制，測試仍待確認。" }
                                }
                                fun bound(key: String?): String? = launchTest(AppRepository.resolve(this@MainActivity, key)?.let { AppRepository.launchIntent(it.component) })
                                when (action) {
                                    "navigation" -> bound(state.bindings.navigation)
                                    "music_kkbox", "music_yt", "music_morphe" -> {
                                        val expected = when (action) {
                                            "music_kkbox" -> "com.skysoft.kkbox.android"
                                            "music_yt" -> "com.google.android.apps.youtube.music"
                                            else -> "app.morphe.android.apps.youtube.music"
                                        }
                                        val actual = AppRepository.resolve(this@MainActivity, state.bindings.music)
                                        if (actual?.component?.packageName != expected)
                                            "目前綁定播放器不符合本項；請先到設定 → 音樂與音效 選擇對應播放器，不會自動更改你的設定。"
                                        else bound(state.bindings.music)
                                    }
                                    "shield" -> bound(state.bindings.shield)
                                    "google" -> {
                                        val selected = AppRepository.resolve(this@MainActivity, state.bindings.navigation)?.component?.packageName
                                        if (selected != tw.fitcar.launcher.nav.GoogleNavigation.PACKAGE)
                                            "請先在導航設定選擇 Google 地圖，再測試通知提示；不會自動更改你的導航綁定。"
                                        else launchTest(packageManager.getLaunchIntentForPackage(tw.fitcar.launcher.nav.GoogleNavigation.PACKAGE))
                                    }
                                    "king" -> launchTest(packageManager.getLaunchIntentForPackage(tw.fitcar.launcher.nav.NavigationKingShortcut.VERIFIED_PACKAGE))
                                    "system_settings" -> launchTest(Intent(Settings.ACTION_SETTINGS))
                                    "desktop" -> { screen = Screen.Home; null }
                                    "all_apps" -> { screen = Screen.AllApps; null }
                                    "voice" -> { startVoice(); "已請求語音入口；是否有服務、收音與控制正確，仍需實際確認。" }
                                    else -> "沒有對應測試操作，請依說明手動測試。"
                                }
                            },
                        ),
                        initialTab = checkerInitialTab,
                    )
                    Screen.Settings -> {
                        val media by MediaRepository.state.collectAsState()
                        val gps by GpsSpeed.state.collectAsState()
                        // Preserve the existing diagnostic refresh cadence; observe the flow only on this settings screen.
                        val data = remember(tick, state, media.permissionGranted) {
                            SettingsData(
                                state = state, nav = nav, music = music, shield = shield,
                                canWriteBrightness = BrightnessController.canWrite(this@MainActivity),
                                currentBrightness = BrightnessController.currentPercent(this@MainActivity),
                                notificationGranted = MediaRepository.isPermissionGranted(this@MainActivity),
                                locationGranted = GpsSpeed.hasPermission(this@MainActivity),
                                bluetoothGranted = SystemStatusMonitor.canReadBluetoothConnection(this@MainActivity),
                                otherHomes = AppRepository.otherHomeApps(this@MainActivity),
                                diagnostics = Diagnostics.collect(this@MainActivity, state, media, gps),
                                versionName = BuildInfo.versionName(this@MainActivity),
                                startupStatus = tw.fitcar.launcher.system.DesktopStartup.statusText(this@MainActivity),
                            )
                        }
                        SettingsScreen(
                            nav = settingsNav,
                            data = data,
                            actions =
                            SettingsActions(
                                back = { screen = Screen.Home },
                                setStartOnBoot = { enabled -> prefs.update { it.copy(startOnBoot = enabled) } },
                                setAccent = { t -> prefs.update { st -> st.copy(accentTheme = t.id) } },
                                setStyle = { t -> prefs.update { st -> st.copy(visualStyle = t.id) } },
                                setCharacterThemesUnlocked = { unlocked -> prefs.update { st ->
                                    st.copy(
                                        visualStyle = if (!unlocked && tw.fitcar.launcher.ui.CharacterThemeAccess.isCharacter(st.visualStyle)) "original" else st.visualStyle,
                                        characterThemesUnlocked = unlocked,
                                    )
                                } },
                                setShortcutPages = { n -> prefs.update { st -> st.copy(shortcutPages = ShortcutSlots.clampPages(n)) } },
                                requestBluetooth = if (android.os.Build.VERSION.SDK_INT >= 31) {
                                    { bluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT) }
                                } else null,
                                updateDisplay = { f -> prefs.update { st -> st.copy(display = f(st.display)) }; afterDisplayChange() },
                                setManualBrightness = { v ->
                                    prefs.update { st -> st.copy(display = st.display.copy(manualBrightness = v), manualOverride = true) }
                                    BrightnessController.apply(this@MainActivity, v, smooth = false)
                                    BrightnessController.scheduleNext(this@MainActivity)
                                },
                                restoreAuto = {
                                    prefs.update { st -> st.copy(manualOverride = false, display = st.display.copy(autoSchedule = true)) }
                                    afterDisplayChange()
                                },
                                applyNow = { afterDisplayChange() },
                                pickTime = { i, start -> pickTime(i, start) },
                                requestWriteSettings = { safeStart(BrightnessController.permissionIntent(this@MainActivity), "車機沒有提供修改系統設定頁") },
                                requestNotificationAccess = { openNotificationAccess() },
                                requestLocation = {
                                    locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                },
                                bind = { t -> screen = Screen.PickForBinding(t, true) },
                                clearBinding = { t -> setBinding(t, null) },
                                setNavMode = { m -> prefs.update { st -> st.copy(navOpenMode = m) } },
                                setMediaMode = { m -> prefs.update { st -> st.copy(mediaMode = m) }; MediaRepository.refresh(this@MainActivity) },
                                testSplit = {
                                    prefs.update { st -> st.copy(navOpenMode = tw.fitcar.launcher.data.NavOpenMode.SPLIT_FIRST, lastSplitResult = null) }
                                    handleNav(NavLauncher.open(this@MainActivity))
                                },
                                openOtherHome = { home ->
                                    // 使用者主動開原廠桌面：暫停自動切回 10 分鐘
                                    tw.fitcar.launcher.system.DesktopGuard.pause(this@MainActivity)
                                    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                                        .setComponent(home.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    safeStart(i, "無法開啟 ${home.label}")
                                },
                                openChecker = { checkerInitialTab = 0; screen = Screen.Checker },
                                openTestTab = { target -> checkerInitialTab = target; screen = Screen.Checker },
                                saveFavorites = { list ->
                                    prefs.update { st -> st.copy(favorites = tw.fitcar.launcher.nav.FavoritePlaces.normalize(list)) }
                                    Toast.makeText(this@MainActivity, "已儲存常用目的地", Toast.LENGTH_SHORT).show()
                                },
                                setSleepMinutes = { m -> prefs.update { st -> st.copy(sleepMinutes = tw.fitcar.launcher.system.SleepPolicy.clamp(m)) } },
                                savePlaces = { home, work ->
                                    prefs.update { st ->
                                        val h = tw.fitcar.launcher.nav.Places.clean(home); val w = tw.fitcar.launcher.nav.Places.clean(work)
                                        st.copy(homeAddress = h, workAddress = w,
                                            homeLat = st.homeLat.takeIf { h == st.homeAddress }, homeLng = st.homeLng.takeIf { h == st.homeAddress },
                                            workLat = st.workLat.takeIf { w == st.workAddress }, workLng = st.workLng.takeIf { w == st.workAddress })
                                    }
                                    Toast.makeText(this@MainActivity, "已儲存常用地點", Toast.LENGTH_SHORT).show()
                                },
                                savePlaceCoordinates = { homeLat, homeLng, workLat, workLng ->
                                    val home = tw.fitcar.launcher.nav.PlaceCoordinates.from(homeLat, homeLng)
                                    val work = tw.fitcar.launcher.nav.PlaceCoordinates.from(workLat, workLng)
                                    prefs.update { it.copy(homeLat = home?.lat, homeLng = home?.lng,
                                        workLat = work?.lat, workLng = work?.lng) }
                                },
                                setNavigationClipboardCompatibility = { enabled ->
                                    prefs.update { it.copy(navigationClipboardCompatibility = enabled) }
                                },
                                setSpeedAlert = { v -> prefs.update { st -> st.copy(speedAlertKmh = tw.fitcar.launcher.system.SpeedAlert.clampThreshold(v)) } },
                                openHomeSettings = {
                                    try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                                    catch (e: Exception) { safeStart(Intent(Settings.ACTION_SETTINGS), "無法開啟系統設定") }
                                },
                            ),
                        )
                    }
                }
                }
                }

                editing?.let { index ->
                    val slot = slots.getOrNull(index)
                    ShortcutEditDialog(
                        label = slot?.entry?.label ?: "App 已移除",
                        canMoveBack = index > 0,
                        canMoveForward = index < ShortcutSlots.visibleCount(state.shortcutPages) - 1,
                        onReplace = { editing = null; screen = Screen.PickForSlot(index) },
                        onRemove = {
                            prefs.update { st -> st.copy(shortcuts = ShortcutSlots.replace(st.shortcuts, index, null)) }
                            editing = null
                        },
                        onMoveBack = {
                            prefs.update { st -> st.copy(shortcuts = ShortcutSlots.move(st.shortcuts, index, index - 1)) }
                            editing = index - 1
                        },
                        onMoveForward = {
                            prefs.update { st -> st.copy(shortcuts = ShortcutSlots.move(st.shortcuts, index, index + 1)) }
                            editing = index + 1
                        },
                        onDismiss = { editing = null },
                    )
                }
                if (sleeping) tw.fitcar.launcher.ui.SleepScreen()
            }
        }
    }

    /** 桌面主畫面：播放資訊與 GPS 在這裡讀取，更新時不會讓 Root 與覆蓋畫面重組。 */
    @Composable
    private fun HomeHost(
        state: tw.fitcar.launcher.data.LauncherState,
        nav: AppEntry?, music: AppEntry?, shield: AppEntry?,
        slots: List<SlotView>, actions: HomeActions, tick: Int,
    ) {
        val media by MediaRepository.state.collectAsState()
        val gps by GpsSpeed.state.collectAsState()
        var stationaryClock by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
        LaunchedEffect(gps.stoppedSinceElapsed, gps.fixElapsed) {
            val fix = gps.fixElapsed
            if (gps.stoppedSinceElapsed != null && fix > 0L) {
                delay((fix + tw.fitcar.launcher.system.StationaryGuard.MAX_FIX_AGE_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                stationaryClock = SystemClock.elapsedRealtime()
            }
        }
        // 最近播放器（跟隨模式才提供快速切換）
        val recentPlayers = remember(media.packageName, state.mediaMode, tick) {
            if (state.mediaMode == tw.fitcar.launcher.data.MediaMode.FIXED) emptyList()
            else MediaRepository.recentPlayers(this).mapNotNull { pkg ->
                runCatching { pkg to packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
            }
        }
        val favorites = remember(state.favorites) { tw.fitcar.launcher.nav.FavoritePlaces.present(state.favorites) }
        HomeScreen(
            nav = nav,
            navModeLabel = if (state.navOpenMode == tw.fitcar.launcher.data.NavOpenMode.SPLIT_FIRST) "分割畫面優先" else "全螢幕",
            splitResult = state.lastSplitResult,
            music = music, shield = shield, media = media, gps = gps, slots = slots,
            actions = actions,
            recentPlayers = recentPlayers,
            hasHome = state.homeAddress != null || tw.fitcar.launcher.nav.PlaceCoordinates.from(state.homeLat, state.homeLng) != null,
            hasWork = state.workAddress != null || tw.fitcar.launcher.nav.PlaceCoordinates.from(state.workLat, state.workLng) != null,
            speedAlertKmh = state.speedAlertKmh,
            favorites = favorites,
            stationaryActionsAllowed = activityResumed && gps.allowsStationaryFeatures(
                now = maxOf(stationaryClock, SystemClock.elapsedRealtime())
            ),
            stationaryActionsAllowedNow = { activityResumed && GpsSpeed.state.value.allowsStationaryFeatures() },
        )
    }

    @Composable
    private fun rememberDrivingFromGps(): Boolean {
        val gps by GpsSpeed.state.collectAsState()
        return tw.fitcar.launcher.ui.rememberDriving(gps)
    }

    /**
     * 睡眠／勿擾判斷：每 10 秒檢查一次「停車且 N 分鐘未操作」；開始行車就自動喚醒。
     * 設定為關閉時不啟動任何計時。
     */
    @Composable
    private fun SleepController(minutes: Int, homeVisible: Boolean) {
        val gps by GpsSpeed.state.collectAsState()
        val policy = tw.fitcar.launcher.system.SleepPolicy
        // GPS 車速與靜止時間僅為保守條件，不代表已進 P 檔。
        if (minutes > policy.OFF || sleeping) LaunchedEffect(minutes, homeVisible, activityResumed, sleeping, gps) {
            while (activityResumed && homeVisible) {
                val now = SystemClock.elapsedRealtime()
                val fix = GpsSpeed.state.value
                if (policy.shouldWake(sleeping, fix.allowsStationaryFeatures(now))) {
                    sleeping = false
                    lastInteraction = now
                    break
                }
                val requiredStopMs = minutes * 60_000L
                if (!sleeping && policy.shouldSleep(minutes, now - lastInteraction,
                        fix.allowsStationaryFeatures(now, requiredStopMs), homeVisible, activityResumed)) {
                    tw.fitcar.launcher.parking.ParkingMemoryController.capture(this@MainActivity, idle = false)
                    sleeping = true
                    break
                }
                delay(if (sleeping) 500L else 1_000L)
            }
        }
    }
}
