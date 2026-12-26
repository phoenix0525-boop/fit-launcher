package tw.fitcar.launcher.nav

import android.os.Handler
import android.os.Looper
import android.content.Context
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GoogleGuidanceState(
    val connected: Boolean = false,
    val activeNavigation: Boolean = false,
    val guidance: GoogleGuidance? = null,
    val receivedElapsed: Long = 0,
    val notificationKey: String? = null,
    val postedAt: Long = 0,
) {
    /** [speedKmh] 只傳有效 GPS 車速；未知時採最保守的 30 秒。 */
    fun fresh(now: Long = SystemClock.elapsedRealtime(), speedKmh: Float? = null) = guidance != null &&
        GuidanceFreshness.isFresh(receivedElapsed, now, connected, GuidanceFreshness.distanceMeters(guidance.distance), speedKmh)
}

/** Compatible state API now serving only the selected, verified navigation provider. */
object GoogleGuidanceRepository {
    private val mutable = MutableStateFlow(GoogleGuidanceState())
    val state = mutable.asStateFlow()
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val throttler = NavUpdateThrottler()
    private var pending: GoogleGuidanceState? = null
    private var selected: String? = null
    private val publishPending = Runnable {
        synchronized(this) {
            val value = pending
            pending = null
            if (value != null && value.guidance != null && value.fresh() && value.postedAt >= mutable.value.postedAt)
                publish(value, SystemClock.elapsedRealtime())
        }
    }

    @Synchronized
    fun connection(connected: Boolean) {
        if (connected) mutable.value = mutable.value.copy(connected = true)
        else {
            clear()
            mutable.value = GoogleGuidanceState()
            selected = null
        }
    }
    @Synchronized
    fun clear() {
        handler.removeCallbacks(publishPending)
        pending = null
        throttler.clear()
        mutable.value = GoogleGuidanceState(connected = mutable.value.connected)
    }

    private fun selectedProvider(context: Context): String? {
        val next = NavNotificationRouter.selectedPackage(context)
        if (selected != next) {
            clear()
            selected = next
        }
        return next
    }

    private fun read(context: Context, sbn: StatusBarNotification): GoogleGuidanceState? {
        val banner = NavNotificationRouter.read(context, sbn) ?: return null
        val age = System.currentTimeMillis() - sbn.postTime
        val received = if (age < -5000) 0L
            else (SystemClock.elapsedRealtime() - age.coerceAtLeast(0)).coerceAtLeast(1)
        return GoogleGuidanceState(mutable.value.connected, true, banner.asGuidance(), received, sbn.key, sbn.postTime)
    }
    private fun publish(next: GoogleGuidanceState, now: Long) {
        mutable.value = next
        next.guidance?.let { throttler.published(NavBannerState.from(it), now) }
    }
    private fun accept(next: GoogleGuidanceState, authoritative: Boolean = false) {
        val banner = next.guidance?.let { NavBannerState.from(it) } ?: return
        if (next.postedAt < maxOf(mutable.value.postedAt, pending?.postedAt ?: 0L)) return
        // Rescans and duplicates never refresh old text. A replacement key cannot inherit an old turn.
        if (mutable.value.notificationKey != next.notificationKey) {
            pending = null
            handler.removeCallbacks(publishPending)
            throttler.clear()
        }
        val now = SystemClock.elapsedRealtime()
        when (throttler.decide(banner, now)) {
            NavUpdateThrottler.Decision.PUBLISH -> {
                handler.removeCallbacks(publishPending)
                pending = null
                publish(next, now)
            }
            NavUpdateThrottler.Decision.DEFER -> {
                handler.removeCallbacks(publishPending)
                // A complete service snapshot is authoritative: reconcile immediately; the
                // 600 ms throttle still applies to frequent incremental notification posts.
                if (authoritative) {
                    pending = null
                    publish(next, now)
                } else {
                    pending = next
                    handler.postDelayed(publishPending, throttler.remainingMs(now))
                }
            }
            NavUpdateThrottler.Decision.IGNORE -> {
                // If a distance returns to the displayed value before the delay ends, discard older queued distance.
                handler.removeCallbacks(publishPending)
                pending = null
            }
        }
    }

    @Synchronized
    fun posted(context: Context, sbn: StatusBarNotification) {
        if (sbn.packageName != selectedProvider(context)) return
        val next = read(context, sbn) ?: return
        accept(next)
    }

    @Synchronized
    internal fun replaceSnapshot(context: Context, notifications: List<StatusBarNotification>) {
        val pkg = selectedProvider(context)
        if (pkg == null) { clear(); return }
        val candidates = notifications.asSequence().filter { it.packageName == pkg }.mapNotNull {
            try { read(context, it) } catch (_: RuntimeException) { null }
        }.toList()
        val next = NavStateArbiter.latest(candidates)
        if (next == null) clear() else accept(next, authoritative = true)
    }

    fun rescan(service: NotificationListenerService, excludedKey: String? = null) {
        if (!NavNotificationRouter.isSelected(service)) { clear(); return }
        val notifications = try { service.activeNotifications } catch (_: SecurityException) { connection(false); return }
        replaceSnapshot(service, notifications.orEmpty().filter { it.key != excludedKey })
    }

    @Synchronized
    fun removed(service: NotificationListenerService, sbn: StatusBarNotification) {
        if (sbn.key == mutable.value.notificationKey || sbn.key == pending?.notificationKey) {
            clear()
            rescan(service, sbn.key)
        }
    }
}
