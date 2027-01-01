package com.factory.aquacoach.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.factory.aquacoach.data.billing.PremiumManager
import com.factory.aquacoach.data.local.WaterEntryEntity
import com.factory.aquacoach.data.preferences.MeasurementUnit
import com.factory.aquacoach.data.preferences.SettingsRepository
import com.factory.aquacoach.data.repository.WaterRepository
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val todayTotalMl: Int = 0,
    val goalMl: Int = 2000,
    val unit: MeasurementUnit = MeasurementUnit.ML,
    val entries: List<WaterEntryEntity> = emptyList(),
    val isLoading: Boolean = true,
    val isPremium: Boolean = false,
    val isAdsRemoved: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val waterRepository: WaterRepository,
    private val settingsRepository: SettingsRepository,
    private val premiumManager: PremiumManager,
    private val today: () -> LocalDate = LocalDate::now
) : ViewModel() {

    private val _currentDay = MutableStateFlow(today())
    val currentDay: StateFlow<LocalDate> = _currentDay.asStateFlow()

    // Wakes at each local midnight and refreshes the day. It only runs while uiState
    // has subscribers, inside viewModelScope, so it is cancelled with the ViewModel.
    private val midnightTimer = flow<LocalDate> {
        while (true) {
            val nextMidnight = today().plusDays(1).atStartOfDay()
            delay(Duration.between(LocalDateTime.now(), nextMidnight).toMillis().coerceAtLeast(1_000L))
            refreshDay()
        }
    }

    private val _deletedEntries = MutableSharedFlow<WaterEntryEntity>(extraBufferCapacity = 1)

    /** Emits each entry right after it is deleted, so the UI can offer Undo. */
    val deletedEntries: SharedFlow<WaterEntryEntity> = _deletedEntries.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        merge(_currentDay, midnightTimer).flatMapLatest { day ->
            waterRepository.observeEntriesForDay(day.format(DateTimeFormatter.ISO_LOCAL_DATE))
        },
        settingsRepository.settings,
        premiumManager.premiumState
    ) { entries, settings, premium ->
        HomeUiState(
            todayTotalMl = entries.sumOf { it.amountMl },
            goalMl = settings.dailyGoalMl,
            unit = settings.unit,
            entries = entries,
            isLoading = false,
            isPremium = premium.isPremium,
            isAdsRemoved = premium.isAdsRemoved
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    /** True while reminders are on and the one-time notification prompt has not been answered. */
    val notificationPromptPending: StateFlow<Boolean> = combine(
        settingsRepository.settings,
        settingsRepository.notificationPromptShown
    ) { settings, shown -> settings.remindersEnabled && !shown }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** Records the answer so the prompt never shows again; a denial turns reminders off. */
    fun onNotificationPromptAnswered(granted: Boolean) {
        viewModelScope.launch {
            settingsRepository.setNotificationPromptShown(true)
            if (!granted) settingsRepository.setRemindersEnabled(false)
        }
    }

    /** Re-reads the current date; call on resume so sleep or time zone changes are picked up. */
    fun refreshDay() {
        _currentDay.value = today()
    }

    fun addWater(amountMl: Int) {
        viewModelScope.launch { waterRepository.addEntry(amountMl) }
    }

    fun deleteEntry(entry: WaterEntryEntity) {
        viewModelScope.launch {
            waterRepository.deleteEntry(entry.id)
            _deletedEntries.emit(entry)
        }
    }

    fun undoDelete(entry: WaterEntryEntity) {
        viewModelScope.launch { waterRepository.restoreEntry(entry) }
    }
}
