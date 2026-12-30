package tw.fitcar.launcher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import tw.fitcar.launcher.nav.NavNotificationSnapshot
import tw.fitcar.launcher.nav.NavNotificationSnapshotStore

class NavNotificationSnapshotLayoutTest {
    @get:Rule val compose = createComposeRule()

    private fun screenshot(name: String) {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val file = java.io.File(instrument.targetContext.getExternalFilesDir(null), "$name.png")
        file.outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        instrument.uiAutomation.executeShellCommand("mkdir -p /sdcard/Download/fit-ui").use {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes()
        }
        instrument.uiAutomation.executeShellCommand("cp ${file.absolutePath} /sdcard/Download/fit-ui/$name.png").use {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes()
        }
    }

    @Test fun reportIncludesSnapshotsOnlyWhenRequestedAndClearRemovesThem() {
        val store = NavNotificationSnapshotStore.shared
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val pkg = "com.google.android.apps.maps"
        try {
            store.clear(); store.setEnabled(true)
            store.record(pkg, setOf(pkg)) { NavNotificationSnapshot(pkg, 9, null, null, "navigation", true, 1, 2,
                "測試道路", null, null, null, null, null, null, emptyList(), null, emptyList(), emptyList()) }
            val report = tw.fitcar.launcher.check.Report.text(ctx, emptyMap(), includeNavSnapshots = true)
            assertTrue(report.contains("navNotificationSnapshots")); assertTrue(report.contains("測試道路"))
            assertFalse(tw.fitcar.launcher.check.Report.text(ctx, emptyMap(), includeNavSnapshots = false).contains("測試道路"))
            store.clear()
            assertFalse(tw.fitcar.launcher.check.Report.text(ctx, emptyMap(), includeNavSnapshots = true).contains("navNotificationSnapshots"))
        } finally { store.clear(); store.setEnabled(false) }
    }

    @Test fun snapshotCardAt125PercentAndNarrowWidth() {
        val store = NavNotificationSnapshotStore()
        var exports = 0
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(600.dp, 560.dp))) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.25f)) {
                    FitTheme(DayPalette) {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            NavNotificationSnapshotCard({ exports++ }, store)
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("尚未記錄到導航通知").assertExists()
        compose.onNodeWithText("複製快照 JSON").performScrollTo().assertIsNotEnabled()
        compose.onNode(isToggleable()).performScrollTo().assertIsOff().performClick().assertIsOn()
        val pkg = "com.google.android.apps.maps"
        compose.runOnIdle {
            store.record(pkg, setOf(pkg)) { NavNotificationSnapshot(pkg, 1, null, null, "navigation", true, 1, 2,
                "測試", null, null, null, null, null, null, emptyList(), null, emptyList(), emptyList()) }
        }
        compose.onNodeWithText("已暫存 1 筆").performScrollTo().assertIsDisplayed()
        screenshot("nav-snapshot-card-top-125")
        listOf("導航通知原始文字快照\n（僅供除錯）", "記錄已綁定導航 App 的原始通知", "複製快照 JSON", "匯出／併入診斷報告", "清除暫存").forEach { label ->
            val node = compose.onNodeWithText(label, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue(layouts.isNotEmpty())
            val box = node.fetchSemanticsNode().boundsInRoot
            assertFalse("文字裁切：$label，bounds=$box，layout=${layouts.map { listOf(it.size, it.lineCount, it.didOverflowWidth, it.didOverflowHeight) }}",
                layouts.any { box.height + 1f < it.size.height || box.width + 1f < it.size.width || it.hasVisualOverflow || (0 until it.lineCount).any(it::isLineEllipsized) })
        }
        screenshot("nav-snapshot-card-actions-125")
        compose.onNodeWithText("匯出／併入診斷報告").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, exports) }
        compose.onNodeWithText("清除暫存").performScrollTo().performClick()
        compose.onNodeWithText("尚未記錄到導航通知").performScrollTo().assertIsDisplayed()
    }
}
