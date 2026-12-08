package com.factory.aquacoach.ui.history

import com.factory.aquacoach.data.local.DailyTotalRow
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakTest {

    private val today = LocalDate.of(2026, 12, 8)
    private val goal = 2000

    private fun row(daysAgo: Long, totalMl: Int) =
        DailyTotalRow(today.minusDays(daysAgo).toString(), totalMl)

    @Test
    fun `empty list has no streak`() {
        assertEquals(0, computeStreak(emptyList(), goal, today))
    }

    @Test
    fun `counts consecutive met days including today`() {
        val totals = listOf(row(0, 2000), row(1, 2500), row(2, 2100))
        assertEquals(3, computeStreak(totals, goal, today))
    }

    @Test
    fun `today not yet met does not break streak`() {
        val totals = listOf(row(0, 500), row(1, 2000), row(2, 2000))
        assertEquals(2, computeStreak(totals, goal, today))
    }

    @Test
    fun `missing day breaks streak`() {
        val totals = listOf(row(0, 2000), row(1, 2000), row(3, 2000), row(4, 2000))
        assertEquals(2, computeStreak(totals, goal, today))
    }

    @Test
    fun `day below goal breaks streak`() {
        val totals = listOf(row(1, 2000), row(2, 1999), row(3, 2000))
        assertEquals(1, computeStreak(totals, goal, today))
    }

    @Test
    fun `no entry yesterday and today unmet means zero`() {
        val totals = listOf(row(2, 3000), row(3, 3000))
        assertEquals(0, computeStreak(totals, goal, today))
    }
}
