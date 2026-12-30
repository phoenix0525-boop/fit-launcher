package tw.fitcar.launcher.nav

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

class NavNotificationSnapshotStoreTest {
    private val maps = "com.google.android.apps.maps"
    private val king = NavigationKingShortcut.VERIFIED_PACKAGE
    private val line = "jp.naver.line.android"
    private val allowed = setOf(maps, king)
    private fun sample(pkg: String = maps, id: Int = 1) = NavNotificationSnapshot(
        pkg, id, "tag", "channel", "navigation", true, 100L, 200L,
        "左轉", "大標", "中山路", "詳細", "副標", "資訊", null,
        listOf("第一行", "第二行"), "ticker", listOf("結束導航"), listOf("android.title", "android.text"),
    )

    @Test fun retainsFivePerPackageInFifoOrder() {
        val store = NavNotificationSnapshotStore()
        store.setEnabled(true)
        for (i in 1..6) store.record(maps, allowed) { sample(maps, i) }
        for (i in 1..6) store.record(king, allowed) { sample(king, i) }
        val snapshot = store.snapshotArray()
        assertEquals(10, snapshot.length())
        for ((index, packageName) in listOf(maps, king).withIndex()) {
            for (i in 0..4) {
                val row = snapshot.getJSONObject(index * 5 + i)
                assertEquals(packageName, row.getString("packageName"))
                assertEquals(i + 2, row.getInt("notificationId"))
            }
        }
    }

    @Test fun disabledNeverInvokesExtractionAndClearsPreviouslyCaptured() {
        val store = NavNotificationSnapshotStore()
        assertFalse(store.isEnabled)
        store.record(maps, allowed) { error("must not extract") }
        assertEquals(0, store.status.value.count)
        store.setEnabled(true)
        store.record(maps, allowed) { sample() }
        store.setEnabled(false)
        store.record(maps, allowed) { error("must not extract") }
        assertEquals(0, store.status.value.count)
    }

    @Test fun nonBoundPackageAndMismatchedSnapshotNeverRecorded() {
        val store = NavNotificationSnapshotStore()
        store.setEnabled(true)
        store.record(line, allowed) { error("must not inspect private notification") }
        store.record(king, setOf(maps)) { error("unbound known app") }
        store.record(maps, allowed) { sample(line) }
        assertEquals(0, store.snapshotArray().length())
    }

    @Test fun jsonHasEveryFieldIncludingNullAndArraysAndClearUpdatesCount() {
        val store = NavNotificationSnapshotStore()
        store.setEnabled(true)
        store.record(maps, allowed) { sample() }
        val row = JSONObject(store.snapshotJson()).getJSONArray("navNotificationSnapshots").getJSONObject(0)
        val fields = setOf("packageName", "notificationId", "tag", "channelId", "category", "isOngoing", "postTime",
            "capturedAtMs", "title", "titleBig", "text", "bigText", "subText", "infoText", "summaryText", "textLines",
            "tickerText", "actionTitles", "extraKeys")
        assertEquals(fields, row.keys().asSequence().toSet())
        assertTrue(row.isNull("summaryText")); assertEquals(100L, row.getLong("postTime"))
        assertEquals(200L, row.getLong("capturedAtMs")); assertEquals("左轉", row.getString("title"))
        assertEquals("第二行", row.getJSONArray("textLines").getString(1)); assertTrue(row.getBoolean("isOngoing"))
        assertEquals("結束導航", row.getJSONArray("actionTitles").getString(0))
        store.clear()
        assertEquals(0, store.status.value.count); assertTrue(store.isEnabled)
        assertEquals(0, JSONObject(store.snapshotJson()).getJSONArray("navNotificationSnapshots").length())
    }

    @Test fun malformedExtractionDoesNotCrashOrRetainData() {
        val store = NavNotificationSnapshotStore()
        store.setEnabled(true)
        store.record(maps, allowed) { throw ClassCastException("malformed") }
        assertEquals(0, store.status.value.count)
    }

    @Test fun concurrentRecordsRemainBoundedAndConsistent() {
        val store = NavNotificationSnapshotStore(); store.setEnabled(true)
        val start = CountDownLatch(1)
        val threads = (1..12).map { i -> thread { start.await(); repeat(30) { store.record(maps, allowed) { sample(id = i * 100 + it) } } } }
        start.countDown(); threads.forEach { it.join() }
        assertEquals(5, store.status.value.count); assertEquals(5, store.snapshotArray().length())
    }

    @Test fun knownButUnboundAndAccidentallyBoundPrivateAppsFailClosed() {
        assertFalse(NavSnapshotPolicy.allowed(maps, king, "navigation") { error("not needed") })
        assertFalse(NavSnapshotPolicy.allowed(line, line, "navigation") { true })
        assertFalse(NavSnapshotPolicy.allowed("com.google.android.apps.messaging", "com.google.android.apps.messaging", "navigation") { true })
        assertFalse(NavSnapshotPolicy.allowed(maps, maps, null) { error("known bound app") })
        assertTrue(NavSnapshotPolicy.allowed(maps, maps, "navigation") { error("known bound app") })
        assertTrue(NavSnapshotPolicy.allowed(maps, maps, null, isOngoing = true) { error("known bound app") })
        assertTrue(NavSnapshotPolicy.allowed(king, king, "navigation") { error("known bound app") })
    }

    @Test fun unknownBoundAppRequiresNavigationCategoryAndPublicIntentCapability() {
        val custom = "test.nav.other"
        assertFalse(NavSnapshotPolicy.allowed(custom, custom, "msg") { error("must not probe") })
        assertFalse(NavSnapshotPolicy.allowed(custom, custom, "navigation") { false })
        assertTrue(NavSnapshotPolicy.allowed(custom, custom, "navigation") { true })
    }
}
