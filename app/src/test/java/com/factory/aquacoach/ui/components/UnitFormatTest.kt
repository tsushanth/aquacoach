package com.factory.aquacoach.ui.components

import com.factory.aquacoach.data.preferences.MeasurementUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitFormatTest {

    @Test
    fun mlQuickAddAmountsAreUnchanged() {
        val amounts = UnitFormat.quickAddAmountsMl(MeasurementUnit.ML)
        assertEquals(listOf(100, 250, 350, 500), amounts)
        assertEquals(
            listOf("100 ml", "250 ml", "350 ml", "500 ml"),
            amounts.map { UnitFormat.display(it, MeasurementUnit.ML) }
        )
    }

    @Test
    fun ozQuickAddAmountsDisplayAsRoundOunces() {
        val amounts = UnitFormat.quickAddAmountsMl(MeasurementUnit.OZ)
        assertEquals(listOf(237, 355, 473, 591), amounts)
        assertEquals(
            listOf("8.0 oz", "12.0 oz", "16.0 oz", "20.0 oz"),
            amounts.map { UnitFormat.display(it, MeasurementUnit.OZ) }
        )
    }

    @Test
    fun roundGoalOzSnapsToNearestEvenOunce() {
        assertEquals(64, UnitFormat.roundGoalOz(1893))
        assertEquals(68, UnitFormat.roundGoalOz(2000))
        assertEquals(84, UnitFormat.roundGoalOz(2500))
    }

    @Test
    fun roundGoalOzClampsToPickerRange() {
        assertEquals(16, UnitFormat.roundGoalOz(100))
        assertEquals(170, UnitFormat.roundGoalOz(6000))
    }

    @Test
    fun sixtyFourOunceGoalStoresAbout1893MlAndDisplaysRound() {
        val ml = UnitFormat.ozToMl(64f)
        assertEquals(1893, ml)
        assertEquals("64.0 oz", UnitFormat.display(ml, MeasurementUnit.OZ))
    }

    @Test
    fun everyOzGoalStepRoundTripsWithoutDrift() {
        for (oz in UnitFormat.GOAL_OZ_MIN..UnitFormat.GOAL_OZ_MAX step UnitFormat.GOAL_OZ_STEP) {
            val ml = UnitFormat.ozToMl(oz.toFloat())
            assertEquals(oz, UnitFormat.roundGoalOz(ml))
            assertEquals(String.format(java.util.Locale.US, "%d.0 oz", oz), UnitFormat.display(ml, MeasurementUnit.OZ))
        }
    }
}
