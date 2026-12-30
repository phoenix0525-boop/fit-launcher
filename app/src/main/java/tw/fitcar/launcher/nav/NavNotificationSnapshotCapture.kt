package tw.fitcar.launcher.nav

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.service.notification.StatusBarNotification
import tw.fitcar.launcher.data.Prefs

/** Binding picker accepts arbitrary apps, so binding alone must never authorize private notifications. */
internal object NavSnapshotPolicy {
    private val known = setOf("com.google.android.apps.maps", NavigationKingShortcut.VERIFIED_PACKAGE)
    private val privatePackages = setOf("jp.naver.line.android", "com.android.mms", "com.google.android.apps.messaging",
        "com.samsung.android.messaging", "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.facebook.orca")

    fun allowed(packageName: String, boundPackage: String?, category: String?, isOngoing: Boolean = false, supportsNavigation: () -> Boolean): Boolean {
        if (packageName != boundPackage || packageName in privatePackages) return false
        // 已知導航 App 也只記導航類通知，避免位置分享／評論等非導航內容入快照。
        if (packageName in known) return category == "navigation" || isOngoing
        // Unknown apps fail closed: require an actual navigation intent handler AND a navigation notification.
        return category == "navigation" && supportsNavigation()
    }
}

internal object NavNotificationSnapshotCapture {
    fun record(context: Context, sbn: StatusBarNotification, store: NavNotificationSnapshotStore = NavNotificationSnapshotStore.shared) {
        if (!store.isEnabled) return
        // Do not even inspect the notification extras until the privacy gates pass.
        try {
            val bound = Prefs.get(context).state.value.bindings.navigation
                ?.let { ComponentName.unflattenFromString(it)?.packageName }
            val pkg = sbn.packageName
            if (pkg != bound) return
            val n = sbn.notification
            if (!NavSnapshotPolicy.allowed(pkg, bound, n.category, (n.flags and Notification.FLAG_ONGOING_EVENT) != 0) {
                    Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=0,0"))
                        .setPackage(pkg).resolveActivity(context.packageManager) != null
                }) return
            store.record(pkg, setOf(pkg)) { read(sbn, n) }
        } catch (_: RuntimeException) {
            // A malformed notification must never disrupt the existing listener.
        }
    }

    private inline fun <T> safe(default: T, read: () -> T): T = try { read() } catch (_: RuntimeException) { default }

    @Suppress("DEPRECATION") // Raw Bundle#get with explicit type checks; never coerce arbitrary Parcelable objects.
    private fun text(extras: Bundle?, key: String): String? = safe(null as String?) {
        (extras?.get(key) as? CharSequence)?.toString()
    }

    @Suppress("DEPRECATION")
    private fun lines(extras: Bundle?): List<String> = safe(emptyList()) {
        (extras?.get(Notification.EXTRA_TEXT_LINES) as? Array<*>)
            ?.mapNotNull { item -> safe(null as String?) { (item as? CharSequence)?.toString() } }.orEmpty()
    }

    fun read(sbn: StatusBarNotification, n: Notification): NavNotificationSnapshot {
        val e = safe(null as Bundle?) { n.extras }
        return NavNotificationSnapshot(
            packageName = sbn.packageName, notificationId = sbn.id, tag = sbn.tag,
            channelId = safe(null as String?) { n.channelId }, category = n.category,
            isOngoing = sbn.isOngoing, postTime = sbn.postTime, capturedAtMs = System.currentTimeMillis(),
            title = text(e, Notification.EXTRA_TITLE), titleBig = text(e, Notification.EXTRA_TITLE_BIG),
            text = text(e, Notification.EXTRA_TEXT), bigText = text(e, Notification.EXTRA_BIG_TEXT),
            subText = text(e, Notification.EXTRA_SUB_TEXT), infoText = text(e, Notification.EXTRA_INFO_TEXT),
            summaryText = text(e, Notification.EXTRA_SUMMARY_TEXT), textLines = lines(e),
            tickerText = safe(null as String?) { n.tickerText?.toString() },
            actionTitles = safe(emptyList()) { n.actions.orEmpty().mapNotNull { a -> safe(null as String?) { a.title?.toString() } } },
            extraKeys = safe(emptyList()) { e?.keySet()?.sorted().orEmpty() },
        )
    }
}
