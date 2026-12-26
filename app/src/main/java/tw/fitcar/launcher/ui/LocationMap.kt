package tw.fitcar.launcher.ui

import android.content.Context
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMapOptions
import androidx.compose.ui.platform.LocalDensity
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import kotlinx.coroutines.delay
import tw.fitcar.launcher.system.GpsState
import tw.fitcar.launcher.system.MapDiagnostics

/** Keep useful Chinese text during lookups; label cached text instead of claiming an old road is current. */
@Composable
internal fun CurrentLocationCard(gps: GpsState, modifier: Modifier = Modifier, requestLocation: (() -> Unit)? = null, compactRow: Boolean = false) {
    val context = LocalContext.current
    val latest by rememberUpdatedState(gps)
    var address by remember { mutableStateOf<String?>(null) }
    var resolvedPosition by remember { mutableStateOf<LatLng?>(null) }
    var resolvedAt by remember { mutableLongStateOf(0L) }
    var querying by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    // This clock must continue even while the geocoder is waiting for a network response.
    // 地址新鮮度門檻是 120 秒，5 秒更新一次就夠，不必每秒重組。
    LaunchedEffect(Unit) { while (true) { now = SystemClock.elapsedRealtime(); delay(5_000) } }
    LaunchedEffect(context) {
        var requestedAt = 0L
        var lookupPosition: LatLng? = null
        while (true) {
            val fix = latest
            val elapsed = SystemClock.elapsedRealtime()
            if (fix.hasRecentPosition(elapsed)) {
                val point = LatLng(fix.latitude!!, fix.longitude!!)
                val old = lookupPosition
                val moved = FloatArray(1)
                if (old != null) Location.distanceBetween(old.latitude, old.longitude, point.latitude, point.longitude, moved)
                if (tw.fitcar.launcher.system.NetworkAvailability.isOnline(context) && tw.fitcar.launcher.system.RoadLookupPolicy.shouldLookup(old != null, elapsed - requestedAt, moved[0])) {
                    requestedAt = elapsed
                    lookupPosition = point
                    querying = true
                    MapDiagnostics.address("查詢中（保留上次中文位置）")
                    val result = tw.fitcar.launcher.system.RoadGeocoder.lookup(context, point.latitude, point.longitude)
                    querying = false
                    if (result != null) {
                        address = result
                        resolvedPosition = point
                        resolvedAt = SystemClock.elapsedRealtime()
                    }
                    MapDiagnostics.address(if (result == null) "地址查詢暫不可用，保留上次位置供參考" else "地址查詢成功（道路名稱不等於導航道路比對）")
                }
            }
            delay(2_000)
        }
    }
    val p = LocalPalette.current
    val moved = FloatArray(1)
    resolvedPosition?.let { old ->
        if (gps.latitude != null && gps.longitude != null)
            Location.distanceBetween(old.latitude, old.longitude, gps.latitude, gps.longitude, moved)
    }
    val observedNow = maxOf(now, SystemClock.elapsedRealtime())
    val freshAddress = gps.hasRecentPosition(observedNow) && observedNow - resolvedAt in 0 until 120_000 && moved[0] < 300
    val label = when {
        !gps.permission -> "尚未授權定位"
        !gps.providerEnabled -> "GPS 已關閉"
        address != null && freshAddress -> address!!
        address != null -> "上次位置：$address"
        gps.hasRecentPosition(observedNow) -> if (querying) "正在查詢中文位置…" else "中文路段暫不可用"
        else -> "等待 GPS 定位…"
    }
    // 未授權時縮成一行提示，點一下直接請求定位，不再佔一大塊
    if (!gps.permission && requestLocation != null) {
        Text("目前位置：尚未授權定位 · 點此允許",
            modifier.clip(RadiusMd).background(p.surfaceStrong).border(1.dp, p.line, RadiusMd)
                .clickable(onClick = requestLocation).heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 14.dp),
            color = p.text, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    if (compactRow) {
        Row(modifier.clip(RadiusMd).background(p.surfaceStrong).border(1.dp, p.line, RadiusMd)
            .padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("目前位置", color = p.textSoft, fontSize = TypeScale.NOTE.sp)
            Text(if (address != null && freshAddress) "附近地址：$label" else label, modifier = Modifier.weight(1f),
                color = p.text, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    Column(modifier.clip(RadiusMd).background(p.surfaceStrong).border(1.dp, p.line, RadiusMd)
        .padding(horizontal = 14.dp, vertical = 8.dp)) {
        val driving = LocalDriving.current
        if (!driving) Text("目前位置", color = p.textSoft, fontSize = TypeScale.NOTE.sp)
        Text(if (address != null && freshAddress) "附近地址：$label" else label, color = p.text, fontSize = if (driving) 20.sp else 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

internal fun openGoogleNavigation(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/"))
            .setPackage("com.google.android.apps.maps").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(context, "無法開啟 Google 地圖，請確認已安裝並啟用", Toast.LENGTH_LONG).show()
    }
}

@Composable
internal fun FreeMapPanel(gps: GpsState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = remember(context) {
        MapLibre.getInstance(context.applicationContext)
        MapView(context, MapLibreMapOptions.createFromAttributes(context).localIdeographFontFamily("sans-serif")).apply {
            onCreate(null)
            // 0.4.41 地圖省電：最高 30 FPS（行車跟隨每秒動畫一次已足夠順，GPU 工作約減半）；onCreate 之後才能設定
            runCatching { setMaximumFps(tw.fitcar.launcher.system.MapPower.MAX_FPS) }
        }
    }
    var map by remember(view) { mutableStateOf<MapLibreMap?>(null) }
    var marker by remember(view) { mutableStateOf<Marker?>(null) }
    val controls = LocalMapControls.current
    var loaded by remember(view) { mutableStateOf(false) }
    var slow by remember(view) { mutableStateOf(false) }
    var failed by remember(view) { mutableStateOf(false) }
    var retry by remember(view) { mutableIntStateOf(0) }

    var zoom by remember(view) { mutableStateOf(16.0) }
    var centered by remember(view) { mutableStateOf(false) }
    var handledRecenter by remember(view) { mutableIntStateOf(-1) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(view) { while (true) { now = SystemClock.elapsedRealtime(); delay(2_000) } }
    val fontScale = LocalDensity.current.fontScale
    val night = LocalPalette.current.isNight
    var nightFailed by remember(view) { mutableStateOf(false) }
    val styleUrl = tw.fitcar.launcher.system.MapStyles.forTheme(night, nightFailed)
    val currentStyle by rememberUpdatedState(styleUrl)
    // 網路狀態：離線造成的載入失敗不應永久放棄深色底圖；恢復連線時自動重試
    val netStatus by tw.fitcar.launcher.system.SystemStatusMonitor.state.collectAsState()
    val online = netStatus.internet
    val currentOnline by rememberUpdatedState(online)
    // 日夜切換時重新允許深色底圖（例如前一晚曾失敗）
    LaunchedEffect(night) { nightFailed = false }
    val currentNight by rememberUpdatedState(night)
    val currentFontScale by rememberUpdatedState(fontScale)
    val homeVisible = LocalHomeVisible.current
    // MapView 的 onResume／onPause 只能成對呼叫；設定頁或所有 App 蓋住主畫面時暫停繪製，返回時恢復
    val run = remember(view) { MapRun(view) }
    LaunchedEffect(homeVisible, run) {
        run.visible = homeVisible
        if (homeVisible && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) run.resume() else if (!homeVisible) run.pause()
    }
    // A GPS callback can be newer than the last UI timer tick. Never compare it to that older tick.
    val observedNow = maxOf(now, SystemClock.elapsedRealtime())
    val hasPosition = gps.hasRecentPosition(observedNow)
    val canHold = tw.fitcar.launcher.system.MapFollowPolicy.canHold(gps, observedNow)
    DisposableEffect(view, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> if (run.visible) run.resume()
                Lifecycle.Event.ON_PAUSE -> run.pause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        var disposed = false
        val failureListener = MapView.OnDidFailLoadingMapListener {
            if (!disposed) {
                // 深色樣式失敗時先退回亮色，不讓地圖整片空白
                // 只有在有網路時深色樣式仍失敗，才判定是樣式問題並暫時改用亮色；離線失敗保留深色、等網路恢復再試
                if (currentStyle.contains("/dark") && currentOnline) { nightFailed = true; MapDiagnostics.base("深色底圖載入失敗，暫時改用亮色") }
                else { failed = true; MapDiagnostics.base(if (currentOnline) "底圖載入失敗" else "離線：底圖載入失敗，網路恢復後自動重試") }
            }
        }
        view.addOnDidFailLoadingMapListener(failureListener)
        view.getMapAsync { ready ->
            if (!disposed) {
                map = ready
                ready.uiSettings.isAttributionEnabled = true
                ready.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(23.7, 121.0), 7.0))
                ready.addOnCameraMoveStartedListener { reason ->
                    if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) controls.following = false
                }

            }
        }
        onDispose {
            disposed = true
            view.removeOnDidFailLoadingMapListener(failureListener)
            lifecycle.removeObserver(observer)
            run.pause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }
    LaunchedEffect(map, retry, styleUrl, fontScale) {
        loaded = false
        failed = false
        slow = false
        // 換樣式前先移除舊標記，載入後由下方定位流程重新加
        marker?.let { old -> map?.removeMarker(old) }
        marker = null
        MapDiagnostics.base("底圖載入中")
        map?.setStyle(styleUrl) { style ->
            val labels = tw.fitcar.launcher.system.MapReadability.apply(style, currentNight, currentFontScale)
            loaded = true; failed = false
            MapDiagnostics.base("${if (currentNight) "夜間高對比" else "日間"}樣式已載入；中文道路標籤圖層 $labels（實際路名／圖磚需目視確認）")
        }
        delay(20_000)
        if (!loaded) { slow = true; MapDiagnostics.base("底圖載入逾時") }
    }
    LaunchedEffect(map, loaded, gps.fixElapsed, gps.providerEnabled, gps.permission, controls.following, hasPosition, canHold, controls.autoZoom, controls.recenter, gps.bearing, gps.speedKmh) {
        val ready = map
        if (handledRecenter != controls.recenter) { centered = false; handledRecenter = controls.recenter }
        if (ready != null && loaded && canHold) {
            val point = LatLng(gps.latitude!!, gps.longitude!!)
            if (marker == null) marker = ready.addMarker(MarkerOptions().position(point).title("目前位置"))
            else marker?.position = point
            marker?.title = if (hasPosition) "目前位置" else "上次定位（訊號較弱）"
            if (controls.following && hasPosition) {
                val target = if (controls.autoZoom) tw.fitcar.launcher.system.MapFollowPolicy.zoom(gps.speedKmh.takeIf { gps.isFresh() }) else ready.cameraPosition.zoom
                zoom = if (centered && controls.autoZoom) tw.fitcar.launcher.system.MapFollowPolicy.smoothZoom(zoom, target) else target
                // Retain the last camera bearing at a stop or with stale/invalid direction.
                // Manual browsing remains untouched until following is explicitly resumed.
                val bearing = tw.fitcar.launcher.system.MapFollowPolicy.bearing(ready.cameraPosition.bearing, gps, observedNow)
                val update = CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(ready.cameraPosition)
                    .target(point).zoom(zoom).bearing(bearing).build())
                if (!centered) { ready.moveCamera(update); centered = true }
                else ready.animateCamera(update, 750, null)
            }
        } else {
            marker?.let { old -> ready?.removeMarker(old) }
            marker = null
        }
    }
    LaunchedEffect(online) { if (online && (failed || slow && !loaded)) { nightFailed = false; marker = null; retry++ } }
    Column(modifier) {
        // Let the map use the full panel height. Only exceptional GPS states need a label;
        // overlay it so neither normal following nor trip statistics reserve a header row.
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
            val gpsWarning = when {
                !gps.permission -> "請先允許定位"
                !gps.providerEnabled -> "GPS 已關閉"
                !hasPosition && canHold -> "訊號較弱 · 上次位置"
                !hasPosition -> "等待 GPS 定位…"
                else -> null
            }
            if (gpsWarning != null) Box(Modifier
                .align(androidx.compose.ui.Alignment.TopStart)
                .background(LocalPalette.current.surface)
                .padding(horizontal = 8.dp, vertical = 4.dp)) {
                Hint(gpsWarning, size = 14, essential = true)
            }
        }
        if (failed || slow && !loaded) {
            Hint("底圖暫時無法載入，請確認網路後重試；GPS 與外部導航仍可使用。", size = 14)
            SecondaryButton("重試載入", { nightFailed = false; marker = null; retry++ })
        }
        // 地圖版權由 MapLibre 地圖右下角的 ⓘ 顯示，不再於主畫面常駐一行小字
    }
}

/** 追蹤 MapView 是否已 onResume，確保 onResume／onPause 成對且不重複呼叫。 */
private class MapRun(private val view: MapView) {
    var visible = true
    private var resumed = false
    fun resume() { if (!resumed) { view.onResume(); resumed = true } }
    fun pause() { if (resumed) { view.onPause(); resumed = false } }
}
