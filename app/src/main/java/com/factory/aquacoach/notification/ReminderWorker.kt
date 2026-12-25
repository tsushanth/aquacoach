package com.factory.aquacoach.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.factory.aquacoach.data.local.AppDatabase
import com.factory.aquacoach.data.preferences.MeasurementUnit
import com.factory.aquacoach.data.preferences.SettingsRepository
import com.factory.aquacoach.data.repository.WaterRepository
import com.factory.aquacoach.ui.components.UnitFormat
import java.time.LocalTime
import kotlinx.coroutines.flow.first

internal fun buildReminderMessage(todayTotalMl: Int, goalMl: Int, unit: MeasurementUnit): String {
    val current = UnitFormat.display(todayTotalMl, unit)
    val goal = UnitFormat.display(goalMl, unit)
    val remaining = UnitFormat.display(goalMl - todayTotalMl, unit)
    return "You're at $current of $goal today. $remaining to go — take a sip!"
}

/**
 * True when a drink was logged less than half of [intervalMinutes] before [nowMillis].
 *
 * The window is half the interval rather than the full interval: a drink logged shortly
 * after a reminder would otherwise always fall inside the window at the next periodic run
 * (about one interval later), skipping it and doubling the wait.
 */
internal fun shouldSkipForRecentDrink(lastMillis: Long?, nowMillis: Long, intervalMinutes: Int): Boolean {
    if (lastMillis == null) return false
    return nowMillis - lastMillis < intervalMinutes * 60_000L / 2
}

class ReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settingsRepository = SettingsRepository(applicationContext)
        val settings = settingsRepository.settings.first()

        if (!settings.remindersEnabled) return Result.success()

        val now = LocalTime.now()
        if (isInQuietHours(now, settings.quietHoursStartHour, settings.quietHoursEndHour)) {
            return Result.success()
        }

        val waterRepository = WaterRepository(AppDatabase.getInstance(applicationContext).waterEntryDao())
        val todayTotal = waterRepository.todayTotalMl()
        if (todayTotal >= settings.dailyGoalMl) return Result.success()

        val lastMillis = waterRepository.lastEntryTimestampToday()
        if (shouldSkipForRecentDrink(lastMillis, System.currentTimeMillis(), settings.reminderIntervalMinutes)) {
            return Result.success()
        }

        val message = buildReminderMessage(todayTotal, settings.dailyGoalMl, settings.unit)
        NotificationHelper.showReminderNotification(applicationContext, message)

        return Result.success()
    }

    private fun isInQuietHours(now: LocalTime, startHour: Int, endHour: Int): Boolean {
        val start = LocalTime.of(startHour, 0)
        val end = LocalTime.of(endHour, 0)
        return if (start <= end) {
            now >= start && now < end
        } else {
            now >= start || now < end
        }
    }
}
