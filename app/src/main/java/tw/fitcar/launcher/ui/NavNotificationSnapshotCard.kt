package tw.fitcar.launcher.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tw.fitcar.launcher.nav.NavNotificationSnapshotStore

@Composable
internal fun NavNotificationSnapshotCard(onExport: () -> Unit, store: NavNotificationSnapshotStore = NavNotificationSnapshotStore.shared) {
    val ctx = LocalContext.current
    val status by store.status.collectAsState()
    Section("導航通知原始文字快照（僅供除錯）", Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("記錄已綁定導航 App 的原始通知", Modifier.weight(1f), color = LocalPalette.current.text, fontSize = 17.sp)
            Switch(checked = status.enabled, onCheckedChange = { store.setEnabled(it) }, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "記錄已綁定導航 App 的原始通知開關" })
        }
        Hint(if (status.count == 0) "尚未記錄到導航通知" else "已暫存 ${status.count} 筆", size = 16, essential = true)
        Hint("每個已綁定導航 App 僅在記憶體保留最新 5 筆，程序結束自動清空。停用後停止記錄；不會記錄 LINE、簡訊或其他私人通知。", size = 15, essential = true)
        Hint("請停車操作。快照可能包含路名、目的地；只有手動複製或匯出才離開暫存，分享前請先核對內容。", size = 15, essential = true)
        SecondaryButton("複製快照 JSON", {
            try {
                val clip = ClipData.newPlainText("導航通知快照", store.snapshotJson())
                clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                Toast.makeText(ctx, "已複製快照 JSON", Toast.LENGTH_SHORT).show()
            } catch (_: RuntimeException) {
                Toast.makeText(ctx, "無法複製快照", Toast.LENGTH_SHORT).show()
            }
        }, Modifier.fillMaxWidth(), enabled = status.count > 0)
        PrimaryButton("匯出／併入診斷報告", onExport, Modifier.fillMaxWidth(), enabled = status.count > 0)
        SecondaryButton("清除暫存", { store.clear() }, Modifier.fillMaxWidth(), enabled = status.count > 0)
    }
}
