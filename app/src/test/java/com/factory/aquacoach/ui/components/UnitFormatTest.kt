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
}
