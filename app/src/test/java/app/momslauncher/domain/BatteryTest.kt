package app.momslauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryTest {

    private fun advice(percent: Int, plugged: Boolean = false, full: Boolean = false) =
        BatteryStatus(percent, plugged, full).advice

    @Test fun unpluggedAdviceFollowsTheLevel() {
        assertEquals(BatteryAdvice.Normal, advice(100))
        assertEquals(BatteryAdvice.Normal, advice(31))
        assertEquals(BatteryAdvice.Low, advice(30))
        assertEquals(BatteryAdvice.Low, advice(16))
        assertEquals(BatteryAdvice.VeryLow, advice(15))
        assertEquals(BatteryAdvice.VeryLow, advice(0))
    }

    @Test fun pluggedInNeverAsksToCharge() {
        assertEquals(BatteryAdvice.Charging, advice(5, plugged = true))
        assertEquals(BatteryAdvice.Charging, advice(99, plugged = true))
        assertEquals(BatteryAdvice.Full, advice(100, plugged = true))
        // Some tablets stop below 100 to protect the battery and report "full" there.
        assertEquals(BatteryAdvice.Full, advice(80, plugged = true, full = true))
        // "Full" just after unplugging is an ordinary reading.
        assertEquals(BatteryAdvice.Normal, advice(100, plugged = false, full = true))
    }

    @Test fun rawValuesBecomeAPercentage() {
        assertEquals(BatteryStatus(50, plugged = false, full = false), BatteryStatus.of(100, 200, plugged = false, full = false))
        assertEquals(100, BatteryStatus.of(250, 200, plugged = true, full = true)?.percent)
        assertNull(BatteryStatus.of(-1, 100, plugged = false, full = false))
        assertNull(BatteryStatus.of(50, 0, plugged = false, full = false))
    }
}
