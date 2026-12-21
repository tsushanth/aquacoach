package com.factory.aquacoach.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.factory.aquacoach.data.billing.PremiumManager
import com.factory.aquacoach.data.local.DailyTotalRow
import com.factory.aquacoach.data.preferences.MeasurementUnit
import com.factory.aquacoach.data.preferences.SettingsRepository
import com.factory.aquacoach.data.repository.WaterRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

const val FREE_HISTORY_DAYS = 7

data class HistoryUiState(
    val dailyTotals: List<DailyTotalRow> = emptyList(),
    val goalMl: Int = 2000,
    val unit: MeasurementUnit = MeasurementUnit.ML,
    val isLoading: Boolean = true,
    val isPremium: Boolean = false,
    val hasMoreHistory: Boolean = false
)

class HistoryViewModel(
    waterRepository: WaterRepository,
    settingsRepository: SettingsRepository,
    premiumManager: PremiumManager,
    private val today: () -> LocalDate = LocalDate::now
) : ViewModel() {

    val uiState: StateFlow<HistoryUiState> = combine(
        waterRepository.observeDailyTotals(MAX_HISTORY_DAYS),
        settingsRepository.settings,
        premiumManager.premiumState
    ) { totals, settings, premium ->
        val calendarDays = fillMissingDays(totals, today())
        HistoryUiState(
            dailyTotals = if (premium.isPremium) calendarDays else calendarDays.take(FREE_HISTORY_DAYS),
            goalMl = settings.dailyGoalMl,
            unit = settings.unit,
            isLoading = false,
            isPremium = premium.isPremium,
            hasMoreHistory = !premium.isPremium && calendarDays.size > FREE_HISTORY_DAYS
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HistoryUiState())
}

private const val MAX_HISTORY_DAYS = 30

/**
 * Expands logged totals into a continuous, newest-first run of calendar days from [today]
 * back to the oldest logged day (at most [MAX_HISTORY_DAYS] days), filling gaps with 0.
 */
internal fun fillMissingDays(totals: List<DailyTotalRow>, today: LocalDate): List<DailyTotalRow> {
    if (totals.isEmpty()) return emptyList()
    val byKey = totals.associate { it.dayKey to it.totalMl }
    // ISO-8601 day keys sort chronologically as strings.
    val newestLogged = LocalDate.parse(totals.maxOf { it.dayKey })
    val oldestLogged = LocalDate.parse(totals.minOf { it.dayKey })
    val newest = if (newestLogged.isAfter(today)) newestLogged else today
    val span = ChronoUnit.DAYS.between(oldestLogged, newest) + 1
    return (0 until minOf(span, MAX_HISTORY_DAYS.toLong())).map { offset ->
        val key = newest.minusDays(offset).format(DateTimeFormatter.ISO_LOCAL_DATE)
        DailyTotalRow(key, byKey[key] ?: 0)
    }
}
