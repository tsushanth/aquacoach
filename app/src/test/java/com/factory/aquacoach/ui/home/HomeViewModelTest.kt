package com.factory.aquacoach.ui.home

import app.cash.turbine.test
import com.factory.aquacoach.data.billing.PremiumManager
import com.factory.aquacoach.data.billing.PremiumState
import com.factory.aquacoach.data.local.WaterEntryEntity
import com.factory.aquacoach.data.preferences.AppSettings
import com.factory.aquacoach.data.preferences.MeasurementUnit
import com.factory.aquacoach.data.preferences.SettingsRepository
import com.factory.aquacoach.data.repository.WaterRepository
import com.factory.aquacoach.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var waterRepository: WaterRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var premiumManager: PremiumManager

    @Before
    fun setup() {
        waterRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        premiumManager = mockk(relaxed = true)
    }

    private fun createViewModel() = HomeViewModel(waterRepository, settingsRepository, premiumManager)

    @Test
    fun `initial state is default before any collector subscribes`() = runTest {
        every { waterRepository.observeEntriesForDay(any()) } returns flowOf(emptyList())
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState())

        val viewModel = createViewModel()

        assertEquals(HomeUiState(), viewModel.uiState.value)
    }

    @Test
    fun `state reflects entries, settings and premium status once loaded`() = runTest {
        val entries = listOf(
            WaterEntryEntity(id = 1, amountMl = 250, timestampEpochMillis = 1_000L, dayKey = "2026-08-29"),
            WaterEntryEntity(id = 2, amountMl = 300, timestampEpochMillis = 2_000L, dayKey = "2026-08-29")
        )
        every { waterRepository.observeEntriesForDay(any()) } returns flowOf(entries)
        every { settingsRepository.settings } returns flowOf(AppSettings(dailyGoalMl = 2500, unit = MeasurementUnit.OZ))
        every { premiumManager.premiumState } returns flowOf(PremiumState(isPremium = true, isAdsRemoved = true))

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val loaded = awaitItem()
            assertEquals(550, loaded.todayTotalMl)
            assertEquals(2500, loaded.goalMl)
            assertEquals(MeasurementUnit.OZ, loaded.unit)
            assertEquals(entries, loaded.entries)
            assertEquals(false, loaded.isLoading)
            assertEquals(true, loaded.isPremium)
            assertEquals(true, loaded.isAdsRemoved)
        }
    }

    @Test
    fun `refreshDay after midnight switches to the new day's entries and total`() = runTest {
        val dayOne = listOf(WaterEntryEntity(id = 1, amountMl = 500, timestampEpochMillis = 1_000L, dayKey = "2026-12-07"))
        val dayTwo = listOf(WaterEntryEntity(id = 2, amountMl = 200, timestampEpochMillis = 2_000L, dayKey = "2026-12-08"))
        every { waterRepository.observeEntriesForDay("2026-12-07") } returns flowOf(dayOne)
        every { waterRepository.observeEntriesForDay("2026-12-08") } returns flowOf(dayTwo)
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState())
        var date = LocalDate.of(2026, 12, 7)
        val viewModel = HomeViewModel(waterRepository, settingsRepository, premiumManager) { date }

        viewModel.uiState.test {
            var state = awaitItem()
            while (state.entries != dayOne) state = awaitItem()
            assertEquals(500, state.todayTotalMl)

            date = LocalDate.of(2026, 12, 8)
            viewModel.refreshDay()

            state = awaitItem()
            while (state.entries != dayTwo) state = awaitItem()
            assertEquals(200, state.todayTotalMl)
            assertEquals(date, viewModel.currentDay.value)
        }
    }

    @Test
    fun `notification prompt is pending until answered and denial turns reminders off`() = runTest {
        every { settingsRepository.settings } returns flowOf(AppSettings(remindersEnabled = true))
        every { settingsRepository.notificationPromptShown } returns flowOf(false)
        val viewModel = createViewModel()

        viewModel.notificationPromptPending.test {
            var pending = awaitItem()
            while (!pending) pending = awaitItem()
            assertEquals(true, pending)
        }

        viewModel.onNotificationPromptAnswered(granted = false)
        advanceUntilIdle()

        coVerify(exactly = 1) { settingsRepository.setNotificationPromptShown(true) }
        coVerify(exactly = 1) { settingsRepository.setRemindersEnabled(false) }
    }

    @Test
    fun `granting the notification prompt keeps reminders on`() = runTest {
        val viewModel = createViewModel()

        viewModel.onNotificationPromptAnswered(granted = true)
        advanceUntilIdle()

        coVerify(exactly = 1) { settingsRepository.setNotificationPromptShown(true) }
        coVerify(exactly = 0) { settingsRepository.setRemindersEnabled(any()) }
    }

    @Test
    fun `addWater delegates to repository with given amount`() = runTest {
        every { waterRepository.observeEntriesForDay(any()) } returns flowOf(emptyList())
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState())
        coEvery { waterRepository.addEntry(any()) } returns Unit
        val viewModel = createViewModel()

        viewModel.addWater(350)
        advanceUntilIdle()

        coVerify(exactly = 1) { waterRepository.addEntry(350) }
    }

    @Test
    fun `deleteEntry deletes by id and emits the deleted entry`() = runTest {
        every { waterRepository.observeEntriesForDay(any()) } returns flowOf(emptyList())
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState())
        coEvery { waterRepository.deleteEntry(any()) } returns Unit
        val viewModel = createViewModel()
        val entry = WaterEntryEntity(id = 7, amountMl = 250, timestampEpochMillis = 1_000L, dayKey = "2026-08-29")

        viewModel.deletedEntries.test {
            viewModel.deleteEntry(entry)
            assertEquals(entry, awaitItem())
        }

        coVerify(exactly = 1) { waterRepository.deleteEntry(7L) }
    }

    @Test
    fun `undoDelete re-inserts the same entity`() = runTest {
        every { waterRepository.observeEntriesForDay(any()) } returns flowOf(emptyList())
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState())
        coEvery { waterRepository.restoreEntry(any()) } returns Unit
        val viewModel = createViewModel()
        val entry = WaterEntryEntity(id = 7, amountMl = 250, timestampEpochMillis = 1_000L, dayKey = "2026-08-29")

        viewModel.undoDelete(entry)
        advanceUntilIdle()

        coVerify(exactly = 1) { waterRepository.restoreEntry(entry) }
    }

    @Test
    fun `undoDelete after the day rolls over restores the entry to its original day`() = runTest {
        val deleted = WaterEntryEntity(id = 1, amountMl = 500, timestampEpochMillis = 1_000L, dayKey = "2026-12-07")
        val dayTwo = listOf(WaterEntryEntity(id = 2, amountMl = 200, timestampEpochMillis = 2_000L, dayKey = "2026-12-08"))
        every { waterRepository.observeEntriesForDay("2026-12-07") } returns flowOf(listOf(deleted))
        every { waterRepository.observeEntriesForDay("2026-12-08") } returns flowOf(dayTwo)
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState())
        coEvery { waterRepository.deleteEntry(any()) } returns Unit
        coEvery { waterRepository.restoreEntry(any()) } returns Unit
        var date = LocalDate.of(2026, 12, 7)
        val viewModel = HomeViewModel(waterRepository, settingsRepository, premiumManager) { date }

        viewModel.uiState.test {
            var state = awaitItem()
            while (state.entries != listOf(deleted)) state = awaitItem()

            // Delete on day one, then the clock passes midnight before the user taps Undo.
            viewModel.deleteEntry(deleted)
            runCurrent()
            coVerify(exactly = 1) { waterRepository.deleteEntry(1L) }
            date = LocalDate.of(2026, 12, 8)
            viewModel.refreshDay()
            while (state.entries != dayTwo) state = awaitItem()
            assertEquals(200, state.todayTotalMl)

            viewModel.undoDelete(deleted)
            // runCurrent, not advanceUntilIdle: the midnight timer would keep advancing virtual time.
            runCurrent()

            // The entry goes back unchanged (same id, same dayKey), so day one is not lost
            // and today's total is not polluted by it.
            coVerify(exactly = 1) { waterRepository.restoreEntry(deleted) }
            assertEquals("2026-12-07", deleted.dayKey)
            assertEquals(dayTwo, viewModel.uiState.value.entries)
            assertEquals(date, viewModel.currentDay.value)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
