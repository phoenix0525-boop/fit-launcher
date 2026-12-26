package tw.fitcar.launcher.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Unknown or unvalidated internet is unavailable to external services. */
object NetworkAvailability {
    fun isOnline(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        cm?.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }.getOrDefault(false)
}

object RoadLookupPolicy {
    fun shouldLookup(hadRequest: Boolean, elapsedMs: Long, movedMeters: Float): Boolean =
        !hadRequest || (elapsedMs >= 15_000L && movedMeters.isFinite() && movedMeters > 50f)
}
