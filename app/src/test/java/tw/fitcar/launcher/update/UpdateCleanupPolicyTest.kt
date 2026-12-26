package tw.fitcar.launcher.update

import org.junit.Assert.*
import org.junit.Test

class UpdateCleanupPolicyTest {
    @Test fun onlyRemovesOldApks() {
        val now = 1000L * 24 * 60 * 60 * 100
        val old = now - 8L * 24 * 60 * 60 * 1000
        assertTrue(expiredUpdateApk("candidate.apk", old, now))
        assertTrue(expiredUpdateApk("candidate.part.apk", old, now))
        assertFalse(expiredUpdateApk("candidate.apk", now, now))
        assertFalse(expiredUpdateApk("notes.txt", old, now))
        assertFalse(expiredUpdateApk("future.apk", now + 10, now))
        assertFalse(expiredUpdateApk("unknown.apk", 0, now))
    }
}
