package tw.fitcar.launcher.ui

import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import tw.fitcar.launcher.data.AppEntry
import tw.fitcar.launcher.data.ThemeChoice
import tw.fitcar.launcher.media.MediaUiState
import tw.fitcar.launcher.nav.FavoritePlace
import tw.fitcar.launcher.system.GpsState

/** 0.4.41：快速設定抽屜、常用目的地、睡眠畫面在 1024×600、125% 字級下可見且可操作。 */
class HomeExtrasLayoutTest {
    @get:Rule val compose = createComposeRule()

    private fun home(actions: HomeActions, favorites: List<FavoritePlace> = emptyList(), night: Boolean = false, stationaryAllowed: Boolean = true) {
        val nav = AppEntry("導航", ComponentName("test.nav", "Main"), null)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(1024.dp, 600.dp))) {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 1.25f)) {
                    FitTheme(paletteFor(if (night) ThemeChoice.NIGHT else ThemeChoice.DAY)) {
                        HomeScreen(nav = nav, navModeLabel = "全螢幕", splitResult = null, music = null, shield = null,
                            media = MediaUiState(permissionGranted = true), gps = GpsState(), slots = List(8) { SlotView(null, null) },
                            actions = actions, favorites = favorites, stationaryActionsAllowed = stationaryAllowed,
                            stationaryActionsAllowedNow = { stationaryAllowed },
                            mapContent = { _, m -> Box(m.background(Color(0xFF303743))) })
                    }
                }
            }
        }
    }

    @Test fun pullDownOpensQuickSettingsAndCloses() {
        var slept = false
        home(HomeActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {},
            setBrightness = {}, openSystemSettings = {}, sleepNow = { slept = true }))
        compose.onNodeWithContentDescription("狀態列，往下拉開啟快速設定").performTouchInput { swipeDown() }
        compose.onNodeWithText("快速設定").assertIsDisplayed()
        compose.onNodeWithText("Wi-Fi").assertIsDisplayed()
        compose.onNodeWithText("藍牙").assertIsDisplayed()
        compose.onNodeWithText("音量").assertIsDisplayed()
        compose.onNodeWithContentDescription("系統背光").assertIsDisplayed()
        compose.onNodeWithText("睡眠畫面").performClick()
        compose.runOnIdle { assertEquals(true, slept) }
        compose.onNodeWithText("快速設定").assertDoesNotExist()
    }

    @Test fun shortTapOnStatusBarDoesNotOpenDrawer() {
        home(HomeActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}))
        compose.onNodeWithContentDescription("狀態列，往下拉開啟快速設定").performTouchInput { click() }
        compose.onNodeWithText("快速設定").assertDoesNotExist()
    }

    @Test fun noRecentStationaryProofHidesQuickSettingsGesture() {
        home(HomeActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}), stationaryAllowed = false)
        compose.onNodeWithContentDescription("狀態列，往下拉開啟快速設定").assertDoesNotExist()
        compose.onNodeWithText("快速設定").assertDoesNotExist()
    }

    @Test fun parkingHistoryIsUnavailableWithoutReliableStationaryProof() {
        home(HomeActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}), stationaryAllowed = false)
        compose.onNodeWithText("更多").performClick()
        compose.onNodeWithText("停車後可查看歷史停車位置").assertIsDisplayed()
        compose.onNodeWithText("上次停車位置").assertDoesNotExist()
        compose.onNodeWithText("複製座標").assertDoesNotExist()
    }

    @Test fun parkedDriverCanAccessParkingHistory() {
        home(HomeActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}))
        compose.onNodeWithText("更多").performClick()
        compose.onNodeWithText("上次停車位置").assertIsDisplayed()
        compose.onNodeWithText("停車後可查看歷史停車位置").assertDoesNotExist()
    }

    @Test fun favoritesAppearInMoreAndNavigate() {
        var target: String? = null
        home(HomeActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, goPlace = { target = it.address }),
            favorites = listOf(FavoritePlace("岳父母家", "台北市信義路1號")), night = true)
        compose.onNodeWithText("更多").performClick()
        compose.onNodeWithContentDescription("導航到 岳父母家").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("台北市信義路1號", target) }
    }

    @Test fun sleepScreenShowsLargeClockAndWakeHint() {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(1024.dp, 600.dp))) {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 1.25f)) {
                    FitTheme(paletteFor(ThemeChoice.NIGHT)) { SleepScreen() }
                }
            }
        }
        compose.onNodeWithContentDescription("睡眠畫面，點一下喚醒").assertIsDisplayed()
        compose.onNodeWithText("點一下螢幕喚醒").assertIsDisplayed()
    }
}
