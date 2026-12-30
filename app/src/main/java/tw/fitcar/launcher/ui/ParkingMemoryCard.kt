package tw.fitcar.launcher.ui

import android.content.ClipboardManager
import android.content.ClipData
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import tw.fitcar.launcher.nav.LaunchResult
import tw.fitcar.launcher.nav.NavLauncher
import tw.fitcar.launcher.nav.PlaceCoordinates
import tw.fitcar.launcher.parking.ParkingMemoryController

/** Only the latest stop is shown. Position history remains in private on-device storage. */
@Composable
fun ParkingMemoryCard(stationaryNow: () -> Boolean) {
    val context = LocalContext.current
    val items by ParkingMemoryController.items.collectAsState()
    LaunchedEffect(Unit) { ParkingMemoryController.initialize(context) }
    var selectedTimestamp by remember { mutableStateOf<Long?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    val entry = items.find { it.timestampMs == selectedTimestamp } ?: items.lastOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("上次停車位置", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (items.size > 1) TextButton(onClick = { if (stationaryNow()) showHistory = !showHistory },
                modifier = Modifier.heightIn(min = 48.dp)) { Text(if (showHistory) "收合" else "最近 ${items.size} 筆") }
        }
        if (showHistory) items.asReversed().forEach { item ->
            val date = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(item.timestampMs))
            TextButton(onClick = { if (stationaryNow()) { selectedTimestamp = item.timestampMs; showHistory = false } },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(date) }
        }
        if (entry == null) Text("尚無可靠的停車定位紀錄。")
        else {
            val coordinates = PlaceCoordinates.from(entry.lat, entry.lng)?.text().orEmpty()
            Text(entry.nearbyAddress ?: coordinates)
            Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(entry.timestampMs)))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(onClick = {
                    if (!stationaryNow()) return@Button
                    val result = NavLauncher.openPlace(context, null, entry.lat, entry.lng)
                    val message = when (result) {
                        LaunchResult.Ok -> null
                        is LaunchResult.Failed -> result.reason
                        else -> "請先綁定 Google 地圖或支援的導航 App。"
                    }
                    if (message != null) Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("一鍵帶路") }
                OutlinedButton(onClick = {
                    if (!stationaryNow()) return@OutlinedButton
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("停車座標", coordinates).apply { description.extras = android.os.PersistableBundle().apply { putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true) } })
                    Toast.makeText(context, "已複製座標", Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("複製座標") }
            }
            Text("GPS 估算停車位置，不代表已確認排檔。僅存本機，可清除。", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = {
                if (!stationaryNow()) return@TextButton
                ParkingMemoryController.clearAll(context)
                selectedTimestamp = null; showHistory = false
                Toast.makeText(context, "已清除停車紀錄", Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.heightIn(min = 48.dp)) { Text("清除停車紀錄") }
        }
    }
}
