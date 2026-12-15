package com.factory.aquacoach.ui.components

import com.factory.aquacoach.data.preferences.MeasurementUnit
import java.util.Locale

object UnitFormat {
    private const val ML_PER_OZ = 29.5735f

    fun display(amountMl: Int, unit: MeasurementUnit): String = when (unit) {
        MeasurementUnit.ML -> "$amountMl ml"
        MeasurementUnit.OZ -> String.format(Locale.US, "%.1f oz", amountMl / ML_PER_OZ)
    }

    fun ozToMl(oz: Float): Int = (oz * ML_PER_OZ).let { Math.round(it) }

    private val QUICK_ADD_ML = listOf(100, 250, 350, 500)
    private val QUICK_ADD_OZ = listOf(8f, 12f, 16f, 20f).map(::ozToMl)

    /** Quick-add amounts in ml, sized to round numbers in the user's chosen unit. */
    fun quickAddAmountsMl(unit: MeasurementUnit): List<Int> = when (unit) {
        MeasurementUnit.ML -> QUICK_ADD_ML
        MeasurementUnit.OZ -> QUICK_ADD_OZ
    }
}
