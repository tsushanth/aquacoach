package com.factory.aquacoach.notification

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentDrinkSkipTest {

    private val now = 10_000_000L
    private val minute = 60_000L

    @Test
    fun noDrinkToday_doesNotSkip() {
        assertFalse(shouldSkipForRecentDrink(null, now, 90))
    }

    @Test
    fun drinkWithinInterval_skips() {
        assertTrue(shouldSkipForRecentDrink(now - 5 * minute, now, 90))
        assertTrue(shouldSkipForRecentDrink(now - 89 * minute, now, 90))
    }

    @Test
    fun drinkExactlyOneIntervalAgo_doesNotSkip() {
        assertFalse(shouldSkipForRecentDrink(now - 90 * minute, now, 90))
    }

    @Test
    fun drinkOlderThanInterval_doesNotSkip() {
        assertFalse(shouldSkipForRecentDrink(now - 120 * minute, now, 90))
    }
}
