package tw.fitcar.launcher.ui

import android.content.ComponentName
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import tw.fitcar.launcher.data.AppEntry
import tw.fitcar.launcher.media.MediaUiState
import tw.fitcar.launcher.system.GpsState

class DriveFocusLayoutTest {
    @get:Rule val compose = createComposeRule()
    @OptIn(ExperimentalTestApi::class)
    @Test fun cockpitFocusKeepsMapAndPassengerAppAccessAt125Percent() {
        val gps = mutableStateOf(GpsState())
        var mounts = 0
        var disposals = 0
        var apps = 0
        var home = 0
        val actions = HomeActions({ apps++ }, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, goHome = { home++ })
        val navigator = AppEntry("導航", ComponentName("test.nav", "Main"), null)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(1333.dp, 800.dp))) {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 1.25f)) {
                    FitTheme(DayPalette) {
                        HomeScreen(navigator, "全螢幕", false, null, null, MediaUiState(permissionGranted = true),
                            gps.value, emptyList(), actions, hasHome = true, initiallyAutoFocus = true,
                            mapContent = { _, m ->
                                DisposableEffect(Unit) { mounts++; onDispose { disposals++ } }
                                Box(m.testTag("focus-map")) { Text("定位底圖") }
                            })
                    }
                }
            }
        }
        val before = compose.onNodeWithTag("focus-map").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        compose.runOnIdle {
            gps.value = GpsState(permission = true, providerEnabled = true, speedKmh = 30f,
                fixElapsed = SystemClock.elapsedRealtime(), latitude = 25.0, longitude = 121.5, accuracyM = 5f)
        }
        compose.onNodeWithText("退出極簡").assertIsDisplayed()
        val after = compose.onNodeWithTag("focus-map").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(before.left, after.left, 1f); assertEquals(before.width, after.width, 1f)
        compose.onNodeWithText("所有 App").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("目的地").performClick()
        compose.onNodeWithContentDescription("導航到 回家").assertIsDisplayed().assertHeightIsAtLeast(72.dp).performClick()
        compose.onNodeWithText("退出極簡").performClick()
        compose.runOnIdle { assertEquals(1, apps); assertEquals(1, home); assertEquals(1, mounts); assertEquals(0, disposals) }
    }
}
