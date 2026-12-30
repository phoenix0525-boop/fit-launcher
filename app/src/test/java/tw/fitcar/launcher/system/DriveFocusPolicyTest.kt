package tw.fitcar.launcher.system

import org.junit.Assert.*
import org.junit.Test

class DriveFocusPolicyTest {
    @Test fun autoEntersWhileDrivingAndLeavesWhenParked() {
        val s = DriveFocusState()
        assertFalse(DriveFocusPolicy.visible(s, driving = false))
        assertTrue(DriveFocusPolicy.visible(s, driving = true))
    }

    @Test fun manualStaysUntilExitEvenWhenParked() {
        val s = DriveFocusPolicy.enterManual(DriveFocusState(autoArmed = false))
        assertTrue(DriveFocusPolicy.visible(s, driving = false))
        assertTrue(DriveFocusPolicy.visible(s, driving = true))
        assertFalse(DriveFocusPolicy.visible(DriveFocusPolicy.exit(s, driving = false), driving = false))
    }

    @Test fun exitWhileDrivingSuppressesOnlyThisTrip() {
        var s = DriveFocusState()
        assertTrue(DriveFocusPolicy.visible(s, driving = true))
        s = DriveFocusPolicy.exit(s, driving = true)
        assertFalse(DriveFocusPolicy.visible(s, driving = true))
        // 停車清除抑制，下一趟行駛自動再進入
        s = DriveFocusPolicy.onDrivingChanged(s, driving = false)
        assertTrue(DriveFocusPolicy.visible(s, driving = true))
    }

    @Test fun autoOffNeverAutoEnters() {
        val s = DriveFocusPolicy.toggleAuto(DriveFocusState())
        assertFalse(s.autoArmed)
        assertFalse(DriveFocusPolicy.visible(s, driving = true))
    }

    @Test fun manualEnterClearsSuppression() {
        var s = DriveFocusPolicy.exit(DriveFocusState(), driving = true)
        s = DriveFocusPolicy.enterManual(s)
        assertTrue(DriveFocusPolicy.visible(s, driving = true))
    }
}
