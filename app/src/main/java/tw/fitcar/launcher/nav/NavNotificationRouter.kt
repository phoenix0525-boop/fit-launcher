package tw.fitcar.launcher.nav

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.StatusBarNotification
import tw.fitcar.launcher.data.Prefs

object NavNotificationRouter {
    fun supportsPackage(packageName: String?): Boolean =
        packageName == GoogleNavigation.PACKAGE || packageName == NavigationKingShortcut.VERIFIED_PACKAGE
    fun selectedPackage(context: Context): String? = Prefs.get(context).state.value.bindings.navigation
        ?.let { ComponentName.unflattenFromString(it)?.packageName }?.takeIf(::supportsPackage)
    fun isSelected(context: Context) = selectedPackage(context) != null
    internal fun read(context: Context, sbn: StatusBarNotification): NavBannerState? {
        val pkg = sbn.packageName
        // Before even inspecting the notification category or extras, fail closed.
        if (pkg != selectedPackage(context)) return null
        val n = sbn.notification
        val navigationCategory = n.category == Notification.CATEGORY_NAVIGATION
        if (!sbn.isOngoing && !navigationCategory) return null
        val extras = n.extras
        // Read only navigation text used by parsers; full diagnostics stay opt-in.
        @Suppress("DEPRECATION")
        fun text(key: String): String? = try { (extras?.get(key) as? CharSequence)?.toString() } catch (_: RuntimeException) { null }
        @Suppress("DEPRECATION")
        val lines = try { (extras?.get(Notification.EXTRA_TEXT_LINES) as? Array<*>)
            ?.take(8)?.mapNotNull { (it as? CharSequence)?.toString() }.orEmpty() } catch (_: RuntimeException) { emptyList() }
        val bodies = (listOfNotNull(text(Notification.EXTRA_BIG_TEXT), text(Notification.EXTRA_TEXT)) + lines)
            .map(String::trim).filter(String::isNotBlank).distinct().joinToString(" · ")
        val title = text(Notification.EXTRA_TITLE)?.takeIf(String::isNotBlank) ?: text(Notification.EXTRA_TITLE_BIG)
        val subText = text(Notification.EXTRA_SUB_TEXT)
        return when(pkg) {
            GoogleNavigation.PACKAGE -> GoogleMapsNavParser.parse(title, bodies, subText, navigationCategory)
            NavigationKingShortcut.VERIFIED_PACKAGE -> NaviKingNavParser.parse(title, bodies, subText, navigationCategory)
            else -> null
        }
    }
}
