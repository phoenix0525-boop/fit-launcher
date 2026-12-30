package tw.fitcar.launcher.data
import org.junit.Assert.*
import org.junit.Test
class SettingsBackupTest {
    private val sample = mapOf("fit_launcher" to mapOf<String, Any>("shortcut_pages" to 3, "bind_music" to "com.example.music/.Main", "home_address" to "測試路1號", "manual_brightness" to 30), "theme_appearance" to mapOf("clarity" to "airy"))
    @Test fun roundTripAndUnknownFields() {
        val json = SettingsBackup.encode(sample, "0.4.15", "2026-10-27T00:00:00Z")
        assertEquals(sample, SettingsBackup.decode(json).groups)
        assertEquals(sample, SettingsBackup.decode(json.replace("\"schemaVersion\":1", "\"future\":123,\"schemaVersion\":1")).groups)
    }
    @Test fun secretsAndConsentNeverExportOrRestore() {
        val json = SettingsBackup.encode(sample + mapOf("weather" to mapOf("key" to "SECRET"), "desktop_lyrics" to mapOf("lrclib" to true)), "0.4.15", "now")
        listOf("SECRET", "lrclib", "weather", "password", "IMEI").forEach { assertFalse(json.contains(it)) }
        assertFalse(SettingsBackup.decode(json).groups.containsKey("desktop_lyrics"))
    }
    @Test fun malformedAndOutOfRangeRejected() {
        listOf("bad", "{}", "{\"schemaVersion\":99,\"groups\":{}}", "{\"schemaVersion\":1,\"groups\":{\"fit_launcher\":{\"shortcut_pages\":7}}}", "{\"schemaVersion\":1,\"groups\":{\"fit_launcher\":{\"manual_brightness\":1.5}}}").forEach {
            assertTrue(it, runCatching { SettingsBackup.decode(it) }.isFailure)
        }
    }
    @Test fun emptyKnownGroupCanRestoreDefaultsButEmptyEnvelopeIsRejected() {
        assertEquals(emptyMap<String,Any>(),SettingsBackup.decode("{\"schemaVersion\":1,\"groups\":{\"fit_launcher\":{}}}").groups["fit_launcher"])
        assertTrue(runCatching { SettingsBackup.decode("{\"schemaVersion\":1,\"groups\":{}}") }.isFailure)
    }
    @Test fun favoritesAndSleepRoundTripWithLimits() {
        val m = mapOf("fit_launcher" to mapOf<String, Any>("fav_1_label" to "岳父母家", "fav_1_address" to "台北市信義路1號", "fav_3_address" to "高雄市", "sleep_minutes" to 10))
        assertEquals(m, SettingsBackup.decode(SettingsBackup.encode(m, "0.4.41", "now")).groups)
        listOf("{\"schemaVersion\":1,\"groups\":{\"fit_launcher\":{\"sleep_minutes\":7}}}",
            "{\"schemaVersion\":1,\"groups\":{\"fit_launcher\":{\"fav_1_address\":3}}}").forEach {
            assertTrue(it, runCatching { SettingsBackup.decode(it) }.isFailure)
        }
        // 第 4 組不在白名單，不匯出
        assertFalse(SettingsBackup.encode(mapOf("fit_launcher" to mapOf<String, Any>("fav_4_address" to "x", "sleep_minutes" to 0)), "t", "now").contains("fav_4"))
    }
    @Test fun legacySchemaZeroCompatible() {
        assertEquals(sample, SettingsBackup.decode(SettingsBackup.encode(sample, "old", "now").replace("\"schemaVersion\":1", "\"schemaVersion\":0")).groups)
    }
    @Test fun everyThemeIdExportsAndManualOverrideIsDropped() {
        tw.fitcar.launcher.ui.AccentTheme.entries.forEach { a ->
            tw.fitcar.launcher.ui.VisualStyle.entries.forEach { v ->
                val m = mapOf("fit_launcher" to mapOf<String, Any>("accent_theme" to a.id, "visual_style" to v.id))
                assertEquals(m, SettingsBackup.decode(SettingsBackup.encode(m, "t", "now")).groups)
            }
        }
        val withOverride = mapOf("fit_launcher" to mapOf<String, Any>("manual_override" to true, "shortcut_pages" to 2))
        assertFalse(SettingsBackup.encode(withOverride, "t", "now").contains("manual_override"))
    }
    @Test fun splitTargetRoundTripsAndRejectsUnknownSides() {
        listOf("left","right").forEach { side ->
            val m=mapOf("fit_launcher" to mapOf<String,Any>("split_navigation_side" to side))
            assertEquals(m,SettingsBackup.decode(SettingsBackup.encode(m,"t","now")).groups)
        }
        assertTrue(runCatching { SettingsBackup.encode(mapOf("fit_launcher" to mapOf("split_navigation_side" to "top")),"t","now") }.isFailure)
    }
    @Test fun newFocusPreferenceAndLegacyMissingKeys() {
        val m = mapOf("map_preferences" to mapOf<String,Any>("auto_zoom" to false, "auto_drive_focus" to false))
        assertEquals(m, SettingsBackup.decode(SettingsBackup.encode(m, "0.4.44", "now")).groups)
        assertTrue(SettingsBackup.preserveWhenAbsent("fit_launcher", "start_desktop_on_boot"))
        assertTrue(SettingsBackup.preserveWhenAbsent("map_preferences", "auto_drive_focus"))
        assertFalse(SettingsBackup.preserveWhenAbsent("map_preferences", "auto_zoom"))
    }
    @Test fun startupPreferenceRoundTripsButRequestHistoryIsExcluded() {
        assertFalse(LauncherState().startOnBoot)
        val values = mapOf("fit_launcher" to mapOf<String,Any>("start_desktop_on_boot" to true, "startup_request_token" to "not-exported"))
        val text = SettingsBackup.encode(values,"test","now")
        assertFalse(text.contains("startup_request_token"))
        assertEquals(true,SettingsBackup.decode(text).groups["fit_launcher"]?.get("start_desktop_on_boot"))
    }
}
