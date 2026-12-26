package tw.fitcar.launcher.media

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import tw.fitcar.launcher.nav.GoogleGuidanceRepository
import tw.fitcar.launcher.nav.NavNotificationSnapshotCapture
import tw.fitcar.launcher.nav.NavNotificationSnapshotStore

/** MediaSession access plus selected verified navigation provider notifications; never persisted. */
class MediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        live = this
        GoogleGuidanceRepository.connection(true)
        GoogleGuidanceRepository.rescan(this)
        MediaRepository.refresh(applicationContext)
    }
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (NavNotificationSnapshotStore.shared.isEnabled) NavNotificationSnapshotCapture.record(applicationContext, sbn)
        // Preserve the original parser; a malformed parcel must not crash the notification service.
        try { GoogleGuidanceRepository.posted(applicationContext, sbn) } catch (_: RuntimeException) { }
    }
    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        GoogleGuidanceRepository.removed(this, sbn)
    }
    override fun onListenerDisconnected() {
        live = null
        GoogleGuidanceRepository.connection(false)
        super.onListenerDisconnected()
        MediaRepository.refresh(applicationContext)
    }
    override fun onDestroy() {
        if (live === this) { live = null; GoogleGuidanceRepository.connection(false) }
        super.onDestroy()
    }
    companion object {
        private var live: MediaListenerService? = null
        fun rescanNavigation() {
            val service = live
            if (service == null) GoogleGuidanceRepository.connection(false)
            else GoogleGuidanceRepository.rescan(service)
        }
    }
}
