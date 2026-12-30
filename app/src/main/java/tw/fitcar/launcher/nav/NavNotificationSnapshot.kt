package tw.fitcar.launcher.nav

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Text only: no Notification, Bundle, Icon, Bitmap or PendingIntent is retained. */
data class NavNotificationSnapshot(
    val packageName: String,
    val notificationId: Int,
    val tag: String?,
    val channelId: String?,
    val category: String?,
    val isOngoing: Boolean,
    val postTime: Long,
    val capturedAtMs: Long,
    val title: String?,
    val titleBig: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val infoText: String?,
    val summaryText: String?,
    val textLines: List<String>,
    val tickerText: String?,
    val actionTitles: List<String>,
    val extraKeys: List<String>,
) {
    internal fun json() = JSONObject().apply {
        put("packageName", packageName)
        put("notificationId", notificationId)
        put("tag", tag ?: JSONObject.NULL)
        put("channelId", channelId ?: JSONObject.NULL)
        put("category", category ?: JSONObject.NULL)
        put("isOngoing", isOngoing)
        put("postTime", postTime)
        put("capturedAtMs", capturedAtMs)
        put("title", title ?: JSONObject.NULL)
        put("titleBig", titleBig ?: JSONObject.NULL)
        put("text", text ?: JSONObject.NULL)
        put("bigText", bigText ?: JSONObject.NULL)
        put("subText", subText ?: JSONObject.NULL)
        put("infoText", infoText ?: JSONObject.NULL)
        put("summaryText", summaryText ?: JSONObject.NULL)
        put("textLines", JSONArray(textLines))
        put("tickerText", tickerText ?: JSONObject.NULL)
        put("actionTitles", JSONArray(actionTitles))
        put("extraKeys", JSONArray(extraKeys))
    }
}

/** Only status (not notification text) flows into Compose. The buffer lives solely in this process. */
class NavNotificationSnapshotStore {
    data class Status(val enabled: Boolean = false, val count: Int = 0)
    private val lock = Any()
    private val buffers = LinkedHashMap<String, ArrayDeque<NavNotificationSnapshot>>()
    private val mutableStatus = MutableStateFlow(Status())
    val status = mutableStatus.asStateFlow()
    val isEnabled: Boolean get() = status.value.enabled

    fun setEnabled(enabled: Boolean) = synchronized(lock) {
        // 停用即清除暫存：關閉開關代表停止蒐集，不保留舊快照供複製／匯出。
        if (!enabled) buffers.clear()
        mutableStatus.value = Status(enabled, if (enabled) buffers.values.sumOf { it.size } else 0)
    }

    /** Capture is lazy and only invoked after the enabled and bound-package gates. */
    fun record(packageName: String, boundNavigationPackages: Set<String>, capture: () -> NavNotificationSnapshot?) = synchronized(lock) {
        if (!isEnabled || packageName !in boundNavigationPackages) return@synchronized
        val snapshot = try { capture() } catch (_: RuntimeException) { null } ?: return@synchronized
        if (snapshot.packageName != packageName) return@synchronized
        val queue = buffers.remove(packageName) ?: ArrayDeque()
        // Bound the total number of distinct packages too, even if bindings are changed repeatedly.
        if (buffers.size >= MAX_PACKAGES) buffers.remove(buffers.keys.first())
        if (queue.size == CAPACITY_PER_PACKAGE) queue.removeFirst()
        queue.addLast(snapshot.copy(textLines = snapshot.textLines.toList(), actionTitles = snapshot.actionTitles.toList(),
            extraKeys = snapshot.extraKeys.toList()))
        buffers[packageName] = queue
        mutableStatus.value = Status(isEnabled, buffers.values.sumOf { it.size })
    }

    fun clear() = synchronized(lock) {
        buffers.clear()
        mutableStatus.value = Status(isEnabled, 0)
    }

    /** An atomic snapshot; the report and clipboard both use exactly the same JSON field. */
    fun snapshotArray(): JSONArray = synchronized(lock) {
        JSONArray().apply { buffers.values.forEach { queue -> queue.forEach { put(it.json()) } } }
    }

    fun snapshotJson(): String = JSONObject().put("navNotificationSnapshots", snapshotArray()).toString(2)

    companion object {
        const val CAPACITY_PER_PACKAGE = 5
        private const val MAX_PACKAGES = 8
        val shared = NavNotificationSnapshotStore()
    }
}
