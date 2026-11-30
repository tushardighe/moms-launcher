package app.momslauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GreetingTest {
    @Test fun boundaries() {
        assertEquals(GreetingPeriod.Morning, greetingPeriod(0))
        assertEquals(GreetingPeriod.Morning, greetingPeriod(11))
        assertEquals(GreetingPeriod.Afternoon, greetingPeriod(12))
        assertEquals(GreetingPeriod.Afternoon, greetingPeriod(16))
        assertEquals(GreetingPeriod.Evening, greetingPeriod(17))
        assertEquals(GreetingPeriod.Evening, greetingPeriod(23))
    }
}

class LaunchDebouncerTest {

    private var now = 10_000L
    private val debouncer = LaunchDebouncer(clock = { now })

    @Test fun firstTapPasses() {
        assertTrue(debouncer.tryAcquire())
    }

    @Test fun secondTapWithin700msIgnored() {
        assertTrue(debouncer.tryAcquire())
        now += 120
        assertFalse(debouncer.tryAcquire())
        now += 579 // 699 ms after the launch
        assertFalse(debouncer.tryAcquire())
    }

    @Test fun tapAt700msPasses() {
        assertTrue(debouncer.tryAcquire())
        now += 700
        assertTrue(debouncer.tryAcquire())
    }

    @Test fun ignoredTapsDoNotExtendTheWindow() {
        assertTrue(debouncer.tryAcquire())
        now += 600
        assertFalse(debouncer.tryAcquire())
        now += 100 // 700 ms after the accepted tap, 100 ms after the ignored one
        assertTrue(debouncer.tryAcquire())
    }

    @Test fun firstTapPassesEvenAtClockZero() {
        val atZero = LaunchDebouncer(clock = { 0L })
        assertTrue(atZero.tryAcquire())
        assertFalse(atZero.tryAcquire())
    }
}
