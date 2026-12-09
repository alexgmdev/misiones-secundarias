package com.groovycow.misionessecundarias.ui.admin

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.MissionActivityDay
import com.groovycow.misionessecundarias.domain.model.MissionCategoryShare
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import com.groovycow.misionessecundarias.domain.usecase.GetMissionActivityUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionCategoryDistributionUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicationMetricsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

class PublicationMetricsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val useCase = mockk<GetPublicationMetricsUseCase>()
    private val metrics = PublicationMetrics(23L, 10L, 30L, 7L)
    private val getActivity = mockk<GetMissionActivityUseCase>()
    private val getCategories = mockk<GetMissionCategoryDistributionUseCase>()
    private val currentMonth = YearMonth.of(2026, 11)
    private val clock = Clock.fixed(Instant.parse("2026-12-01T02:00:00Z"), ZoneId.of("America/Bogota"))

    private fun newViewModel() = PublicationMetricsViewModel(useCase, getActivity, getCategories, clock)

    @Test
    fun exposesLoadingThenAllFourTotals() {
        val pending = CompletableDeferred<Result<PublicationMetrics>>()
        coEvery { useCase() } coAnswers { pending.await() }

        val viewModel = newViewModel()
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.Loading, viewModel.uiState.value)
        pending.complete(Result.success(metrics))
        assertEquals(PublicationMetricsUiState.Success(metrics), viewModel.uiState.value)
    }

    @Test
    fun zeroCountsAreAValidSuccess() {
        val empty = PublicationMetrics(0L, 0L, 0L, 0L)
        coEvery { useCase() } returns Result.success(empty)

        val viewModel = newViewModel()
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.Success(empty), viewModel.uiState.value)
    }

    @Test
    fun accessDeniedHasItsOwnState() {
        coEvery { useCase() } returns Result.failure(AdminValidationException(AdminError.AccessDenied))

        val viewModel = newViewModel()
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.AccessDenied, viewModel.uiState.value)
    }

    @Test
    fun missingSessionRemainsDistinguishableFromANetworkFailure() {
        coEvery { useCase() } returns Result.failure(AdminValidationException(AdminError.SessionRequired))

        val viewModel = newViewModel()
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.Error(AdminError.SessionRequired), viewModel.uiState.value)
    }

    @Test
    fun wrappedNetworkFailureAllowsRetry() {
        coEvery { useCase() } returns Result.failure(IllegalStateException("query failed", IOException("offline")))

        val viewModel = newViewModel()
        viewModel.loadMetrics()
        assertEquals(PublicationMetricsUiState.Error(AdminError.NoConnection), viewModel.uiState.value)

        coEvery { useCase() } returns Result.success(metrics)
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.Success(metrics), viewModel.uiState.value)
        coVerify(exactly = 2) { useCase() }
    }

    @Test
    fun unexpectedExceptionBecomesServerError() {
        coEvery { useCase() } returns Result.failure(IllegalStateException("invalid response"))

        val viewModel = newViewModel()
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.Error(AdminError.ServerError), viewModel.uiState.value)
    }

    @Test
    fun ignoresOverlappingLoadsAndCanRefreshAfterSuccess() {
        val pending = CompletableDeferred<Result<PublicationMetrics>>()
        coEvery { useCase() } coAnswers { pending.await() }
        val viewModel = newViewModel()
        viewModel.loadMetrics()

        viewModel.loadMetrics()
        coVerify(exactly = 1) { useCase() }

        pending.complete(Result.success(metrics))

        val refreshed = metrics.copy(receivedReports = 8L)
        coEvery { useCase() } returns Result.success(refreshed)
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.Success(refreshed), viewModel.uiState.value)
        coVerify(exactly = 2) { useCase() }
    }

    @Test
    fun leavingCancelsPendingLoadAndReenteringChecksAccessAgain() {
        val pending = CompletableDeferred<Result<PublicationMetrics>>()
        coEvery { useCase() } coAnswers { pending.await() }
        val viewModel = newViewModel()
        viewModel.loadMetrics()

        viewModel.clearMetrics()
        pending.complete(Result.success(metrics))

        assertEquals(PublicationMetricsUiState.Loading, viewModel.uiState.value)

        coEvery { useCase() } returns Result.failure(AdminValidationException(AdminError.AccessDenied))
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.AccessDenied, viewModel.uiState.value)
        coVerify(exactly = 2) { useCase() }
    }

    @Test
    fun activityStartsInTheCurrentBogotaMonth() {
        val days = daysIn(currentMonth)
        coEvery { getActivity(currentMonth) } returns Result.success(days)
        val viewModel = newViewModel()

        viewModel.loadActivity()

        assertEquals(MissionActivityUiState.Success(currentMonth, days), viewModel.activity.value)
    }

    @Test
    fun newerMonthWinsWhenEarlierRequestCompletesLate() {
        val pending = CompletableDeferred<Result<List<MissionActivityDay>>>()
        coEvery { getActivity(currentMonth) } coAnswers { pending.await() }
        val nextMonth = currentMonth.plusMonths(1)
        val nextDays = daysIn(nextMonth)
        coEvery { getActivity(nextMonth) } returns Result.success(nextDays)
        val viewModel = newViewModel()

        viewModel.loadActivity()
        assertEquals(MissionActivityUiState.Loading(currentMonth), viewModel.activity.value)
        viewModel.loadActivity()
        viewModel.moveActivityMonth(1)
        pending.complete(Result.success(daysIn(currentMonth)))

        assertEquals(MissionActivityUiState.Success(nextMonth, nextDays), viewModel.activity.value)
        coVerify(exactly = 1) { getActivity(currentMonth) }
    }

    @Test
    fun chartErrorPreservesCardsAndRetryKeepsTheSelectedMonth() {
        val previousMonth = currentMonth.minusMonths(1)
        val days = daysIn(previousMonth)
        coEvery { useCase() } returns Result.success(metrics)
        coEvery { getActivity(previousMonth) } returns Result.failure(IOException("offline"))
        val viewModel = newViewModel()

        viewModel.loadMetrics()
        viewModel.moveActivityMonth(-1)

        assertEquals(PublicationMetricsUiState.Success(metrics), viewModel.uiState.value)
        assertEquals(MissionActivityUiState.Error(previousMonth, AdminError.NoConnection), viewModel.activity.value)
        coEvery { getActivity(previousMonth) } returns Result.success(days)
        viewModel.loadActivity()

        assertEquals(MissionActivityUiState.Success(previousMonth, days), viewModel.activity.value)
    }

    @Test
    fun clearingMetricsCancelsTheChartAndResetsMonthOnReentry() {
        val previousMonth = currentMonth.minusMonths(1)
        val pending = CompletableDeferred<Result<List<MissionActivityDay>>>()
        coEvery { getActivity(previousMonth) } coAnswers { pending.await() }
        val days = daysIn(currentMonth)
        coEvery { getActivity(currentMonth) } returns Result.success(days)
        val viewModel = newViewModel()

        viewModel.moveActivityMonth(-1)
        viewModel.clearMetrics()
        pending.complete(Result.success(daysIn(previousMonth)))

        assertNull(viewModel.activity.value)
        viewModel.loadActivity()
        assertEquals(MissionActivityUiState.Success(currentMonth, days), viewModel.activity.value)
    }

    @Test
    fun categoryLoadExposesLoadingAndIgnoresAnOverlappingRequest() {
        val pending = CompletableDeferred<Result<List<MissionCategoryShare>>>()
        val shares = listOf(MissionCategoryShare("Social", 4, 1.0))
        coEvery { getCategories() } coAnswers { pending.await() }
        val viewModel = newViewModel()

        viewModel.loadCategoryDistribution()
        viewModel.loadCategoryDistribution()

        assertEquals(MissionCategoryUiState.Loading, viewModel.categoryDistribution.value)
        coVerify(exactly = 1) { getCategories() }
        pending.complete(Result.success(shares))
        assertEquals(MissionCategoryUiState.Success(shares), viewModel.categoryDistribution.value)
    }

    @Test
    fun categoryFailureAndRetryPreserveCardsAndSelectedMonth() {
        val previousMonth = currentMonth.minusMonths(1)
        val monthlyDays = daysIn(previousMonth)
        coEvery { useCase() } returns Result.success(metrics)
        coEvery { getActivity(previousMonth) } returns Result.success(monthlyDays)
        coEvery { getCategories() } returns Result.failure(IOException("offline"))
        val viewModel = newViewModel()

        viewModel.loadMetrics()
        viewModel.moveActivityMonth(-1)
        viewModel.loadCategoryDistribution()

        assertEquals(MissionCategoryUiState.Error(AdminError.NoConnection), viewModel.categoryDistribution.value)
        coEvery { getCategories() } returns Result.success(emptyList())
        viewModel.loadCategoryDistribution()

        assertEquals(MissionCategoryUiState.Success(emptyList()), viewModel.categoryDistribution.value)
        assertEquals(PublicationMetricsUiState.Success(metrics), viewModel.uiState.value)
        assertEquals(MissionActivityUiState.Success(previousMonth, monthlyDays), viewModel.activity.value)
    }

    @Test
    fun clearingMetricsCancelsCategoryQueryAndLoadsAgainOnReentry() {
        val pending = CompletableDeferred<Result<List<MissionCategoryShare>>>()
        coEvery { getCategories() } coAnswers { pending.await() }
        val viewModel = newViewModel()
        viewModel.loadCategoryDistribution()

        viewModel.clearMetrics()
        pending.complete(Result.success(listOf(MissionCategoryShare("Social", 4, 1.0))))

        assertEquals(MissionCategoryUiState.Loading, viewModel.categoryDistribution.value)
        coEvery { getCategories() } returns Result.failure(AdminValidationException(AdminError.AccessDenied))
        viewModel.loadCategoryDistribution()
        assertEquals(MissionCategoryUiState.Error(AdminError.AccessDenied), viewModel.categoryDistribution.value)
    }

    private fun daysIn(month: YearMonth): List<MissionActivityDay> =
        (1..month.lengthOfMonth()).map { MissionActivityDay(month.atDay(it), 0, 0) }

    @Test
    fun leavingClearsPreviouslyLoadedTotals() {
        coEvery { useCase() } returns Result.success(metrics)
        val viewModel = newViewModel()
        viewModel.loadMetrics()

        viewModel.clearMetrics()

        assertEquals(PublicationMetricsUiState.Loading, viewModel.uiState.value)
    }
}
