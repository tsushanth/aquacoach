package com.factory.aquacoach.ui.history

import app.cash.turbine.test
import com.factory.aquacoach.data.billing.PremiumManager
import com.factory.aquacoach.data.billing.PremiumState
import com.factory.aquacoach.data.local.DailyTotalRow
import com.factory.aquacoach.data.preferences.AppSettings
import com.factory.aquacoach.data.preferences.SettingsRepository
import com.factory.aquacoach.data.repository.WaterRepository
import com.factory.aquacoach.util.MainDispatcherRule
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class HistoryViewModelTest {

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

    private val today = LocalDate.of(2026, 8, 20)

    private fun createViewModel() =
        HistoryViewModel(waterRepository, settingsRepository, premiumManager, today = { today })

    private fun key(daysAgo: Long) = today.minusDays(daysAgo).toString()

    /** Consecutive logged days ending today, newest first (as the DAO returns them). */
    private fun dailyTotals(days: Int) = (0 until days).map { DailyTotalRow(key(it.toLong()), 1000 + it) }

    @Test
    fun `days with no entries between logged days appear as zero`() = runTest {
        // Logged on "day 1" (3 days ago) and "day 4" (today); days 2 and 3 are missing.
        every { waterRepository.observeDailyTotals(PREMIUM_HISTORY_DAYS) } returns
            flowOf(listOf(DailyTotalRow(key(0), 1500), DailyTotalRow(key(3), 900)))
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState(isPremium = true))

        createViewModel().uiState.test {
            assertEquals(
                listOf(
                    DailyTotalRow(key(0), 1500),
                    DailyTotalRow(key(1), 0),
                    DailyTotalRow(key(2), 0),
                    DailyTotalRow(key(3), 900)
                ),
                awaitItem().dailyTotals
            )
        }
    }

    @Test
    fun `today appears with zero before the first log of the day`() = runTest {
        every { waterRepository.observeDailyTotals(FREE_HISTORY_DAYS + 1) } returns
            flowOf(listOf(DailyTotalRow(key(1), 800)))
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState(isPremium = false))

        createViewModel().uiState.test {
            assertEquals(
                listOf(DailyTotalRow(key(0), 0), DailyTotalRow(key(1), 800)),
                awaitItem().dailyTotals
            )
        }
    }

    @Test
    fun `free tier shows last calendar days and flags older logged data`() = runTest {
        every { waterRepository.observeDailyTotals(FREE_HISTORY_DAYS + 1) } returns
            flowOf(listOf(DailyTotalRow(key(0), 1000), DailyTotalRow(key(10), 1200)))
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState(isPremium = false))

        createViewModel().uiState.test {
            val loaded = awaitItem()
            assertEquals((0 until FREE_HISTORY_DAYS).map { key(it.toLong()) }, loaded.dailyTotals.map { it.dayKey })
            assertEquals(listOf(1000) + List(FREE_HISTORY_DAYS - 1) { 0 }, loaded.dailyTotals.map { it.totalMl })
            assertEquals(true, loaded.hasMoreHistory)
        }
    }

    @Test
    fun `history is capped at PREMIUM_HISTORY_DAYS calendar days`() {
        val filled = fillMissingDays(listOf(DailyTotalRow(key(0), 1), DailyTotalRow(key(400), 2)), today)
        assertEquals(PREMIUM_HISTORY_DAYS, filled.size)
        assertEquals(key(PREMIUM_HISTORY_DAYS - 1L), filled.last().dayKey)
    }

    @Test
    fun `no history yields no rows`() {
        assertEquals(emptyList<DailyTotalRow>(), fillMissingDays(emptyList(), today))
    }

    @Test
    fun `initial state is default before any collector subscribes`() = runTest {
        every { waterRepository.observeDailyTotals(any()) } returns flowOf(emptyList())
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState())

        val viewModel = createViewModel()

        assertEquals(HistoryUiState(), viewModel.uiState.value)
    }

    @Test
    fun `free users see only the most recent FREE_HISTORY_DAYS entries`() = runTest {
        val totals = dailyTotals(FREE_HISTORY_DAYS + 1)
        every { waterRepository.observeDailyTotals(FREE_HISTORY_DAYS + 1) } returns flowOf(totals)
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState(isPremium = false))

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val loaded = awaitItem()
            assertEquals(FREE_HISTORY_DAYS, loaded.dailyTotals.size)
            assertEquals(totals.take(FREE_HISTORY_DAYS), loaded.dailyTotals)
            assertEquals(false, loaded.isPremium)
            assertEquals(true, loaded.hasMoreHistory)
        }
    }

    @Test
    fun `premium users see full history and hasMoreHistory is false`() = runTest {
        val totals = dailyTotals(10)
        every { waterRepository.observeDailyTotals(PREMIUM_HISTORY_DAYS) } returns flowOf(totals)
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState(isPremium = true))

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val loaded = awaitItem()
            assertEquals(10, loaded.dailyTotals.size)
            assertEquals(totals, loaded.dailyTotals)
            assertEquals(true, loaded.isPremium)
            assertEquals(false, loaded.hasMoreHistory)
        }
    }

    @Test
    fun `hasMoreHistory is false for free users when history is within the free limit`() = runTest {
        val totals = dailyTotals(FREE_HISTORY_DAYS)
        every { waterRepository.observeDailyTotals(FREE_HISTORY_DAYS + 1) } returns flowOf(totals)
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState(isPremium = false))

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val loaded = awaitItem()
            assertEquals(false, loaded.hasMoreHistory)
            assertEquals(FREE_HISTORY_DAYS, loaded.dailyTotals.size)
        }
    }

    @Test
    fun `premium users with 45 logged days see all 45 rows`() = runTest {
        val totals = dailyTotals(45)
        every { waterRepository.observeDailyTotals(PREMIUM_HISTORY_DAYS) } returns flowOf(totals)
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState(isPremium = true))

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val loaded = awaitItem()
            assertEquals(45, loaded.dailyTotals.size)
            assertEquals(totals, loaded.dailyTotals)
            assertEquals(false, loaded.hasMoreHistory)
        }
        verify(exactly = 0) { waterRepository.observeDailyTotals(FREE_HISTORY_DAYS + 1) }
    }

    @Test
    fun `free users with 45 logged days see 7 rows and the unlock card`() = runTest {
        val totals = dailyTotals(45)
        every { waterRepository.observeDailyTotals(FREE_HISTORY_DAYS + 1) } returns
            flowOf(totals.take(FREE_HISTORY_DAYS + 1))
        every { settingsRepository.settings } returns flowOf(AppSettings())
        every { premiumManager.premiumState } returns flowOf(PremiumState(isPremium = false))

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val loaded = awaitItem()
            assertEquals(7, loaded.dailyTotals.size)
            assertEquals(totals.take(FREE_HISTORY_DAYS), loaded.dailyTotals)
            assertEquals(false, loaded.isPremium)
            assertEquals(true, loaded.hasMoreHistory)
        }
        verify(exactly = 0) { waterRepository.observeDailyTotals(PREMIUM_HISTORY_DAYS) }
    }

    @Test
    fun `history query limit depends on premium state`() {
        assertEquals(FREE_HISTORY_DAYS + 1, historyQueryLimit(isPremium = false))
        assertEquals(PREMIUM_HISTORY_DAYS, historyQueryLimit(isPremium = true))
    }
}
