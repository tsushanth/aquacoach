package com.factory.aquacoach.notification

import com.factory.aquacoach.data.preferences.MeasurementUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderMessageTest {

    @Test
    fun mlMessageUsesMillilitres() {
        assertEquals(
            "You're at 800 ml of 2000 ml today. 1200 ml to go — take a sip!",
            buildReminderMessage(800, 2000, MeasurementUnit.ML)
        )
    }

    @Test
    fun ozMessageUsesOuncesOnly() {
        val message = buildReminderMessage(800, 2000, MeasurementUnit.OZ)
        assertEquals(
            "You're at 27.1 oz of 67.6 oz today. 40.6 oz to go — take a sip!",
            message
        )
        assertFalse(message.contains("ml"))
    }

    private val minute = 60_000L
    private val now = 1_000_000_000L

    @Test
    fun noDrinkTodayDoesNotSkip() {
        assertFalse(shouldSkipForRecentDrink(null, now, 90))
    }

    @Test
    fun drinkWellInsideHalfIntervalSkips() {
        assertTrue(shouldSkipForRecentDrink(now - 10 * minute, now, 90))
    }

    @Test
    fun drinkJustAfterPreviousReminderDoesNotSkipNextOne() {
        // Reminder at T, drink at T+5min, next run at about T+90min.
        assertFalse(shouldSkipForRecentDrink(now - 85 * minute, now, 90))
    }

    @Test
    fun drinkExactlyHalfIntervalAgoDoesNotSkip() {
        assertFalse(shouldSkipForRecentDrink(now - 45 * minute, now, 90))
        assertTrue(shouldSkipForRecentDrink(now - 45 * minute + 1, now, 90))
    }
}
