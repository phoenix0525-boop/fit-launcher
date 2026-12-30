package tw.fitcar.launcher.system

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class ForegroundEvent(val packageName: String, val timestampMs: Long)

/** Strictly process-memory, bounded, never records activity class names or screen contents. */
class ForegroundHistoryStore {
    private val lock = Any()
    private val events = ArrayDeque<ForegroundEvent>()
    private val mutable = MutableStateFlow<List<ForegroundEvent>>(emptyList())
    val state = mutable.asStateFlow()
    private val enabledState = MutableStateFlow(false)
    val enabled = enabledState.asStateFlow()
    fun setEnabled(value: Boolean) = synchronized(lock) {
        enabledState.value = value
        if (!value) { events.clear(); mutable.value = emptyList() }
    }

    fun record(packageName: String, timestampMs: Long) = synchronized(lock) {
        if (!enabledState.value || packageName.isBlank() || timestampMs <= 0 || events.lastOrNull()?.packageName == packageName) return@synchronized
        if (events.size == 10) events.removeFirst()
        events.addLast(ForegroundEvent(packageName, timestampMs))
        mutable.value = events.toList()
    }
    fun clear() = synchronized(lock) { events.clear(); mutable.value = emptyList() }
    fun snapshot(): List<ForegroundEvent> = synchronized(lock) { events.toList() }
    fun snapshotArray(): JSONArray = JSONArray().apply {
        snapshot().forEach { put(JSONObject().put("packageName", it.packageName).put("timestampMs", it.timestampMs)) }
    }
    companion object { val shared = ForegroundHistoryStore() }
}
