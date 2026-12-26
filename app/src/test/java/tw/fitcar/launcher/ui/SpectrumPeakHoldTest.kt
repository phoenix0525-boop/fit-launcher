package tw.fitcar.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpectrumPeakHoldTest {
    @Test fun holdsThenDecaysWithoutInventingLevels() {
        val hold = SpectrumPeakHold(2, 2)
        assertEquals(listOf(1f, 0f), hold.advance(listOf(1f, 0f)))
        assertEquals(listOf(1f, 0f), hold.advance(listOf(0f, 0f)))
        assertEquals(listOf(1f, 0f), hold.advance(listOf(0f, 0f)))
        val decayed = hold.advance(listOf(0f, 0f))
        assertTrue(decayed[0] in 0f..0.99f)
        assertEquals(0f, decayed[1], 0.001f)
    }
}
