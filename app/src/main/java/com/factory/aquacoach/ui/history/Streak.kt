package com.factory.aquacoach.ui.history

import com.factory.aquacoach.data.local.DailyTotalRow
import java.time.LocalDate

/**
 * Counts consecutive days, ending today, whose total met [goalMl]. If today's goal is not met
 * yet, counting starts from yesterday so an in-progress day doesn't reset the streak. A day with
 * no entries breaks the streak.
 *
 * Past days are judged against the current goal. The streak is capped by the number of days in
 * [totals] (the History screen queries the last 30 logged days).
 */
fun computeStreak(totals: List<DailyTotalRow>, goalMl: Int, today: LocalDate): Int {
    val totalsByDay = totals.associate { it.dayKey to it.totalMl }
    fun met(day: LocalDate): Boolean {
        val total = totalsByDay[day.toString()] ?: return false
        return total >= goalMl
    }

    var day = if (met(today)) today else today.minusDays(1)
    var streak = 0
    while (met(day)) {
        streak++
        day = day.minusDays(1)
    }
    return streak
}
