package com.groovycow.misionessecundarias.ui.admin

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import com.groovycow.misionessecundarias.domain.usecase.GetPublicationMetricsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class PublicationMetricsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val useCase = mockk<GetPublicationMetricsUseCase>()
    private val metrics = PublicationMetrics(23L, 10L, 30L, 7L)

    @Test
    fun exposesLoadingThenAllFourTotals() {
        val pending = CompletableDeferred<Result<PublicationMetrics>>()
        coEvery { useCase() } coAnswers { pending.await() }

        val viewModel = PublicationMetricsViewModel(useCase)
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.Loading, viewModel.uiState.value)
        pending.complete(Result.success(metrics))
        assertEquals(PublicationMetricsUiState.Success(metrics), viewModel.uiState.value)
    }

    @Test
    fun zeroCountsAreAValidSuccess() {
        val empty = PublicationMetrics(0L, 0L, 0L, 0L)
        coEvery { useCase() } returns Result.success(empty)

        val viewModel = PublicationMetricsViewModel(useCase)
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.Success(empty), viewModel.uiState.value)
    }

    @Test
    fun accessDeniedHasItsOwnState() {
        coEvery { useCase() } returns Result.failure(AdminValidationException(AdminError.AccessDenied))

        val viewModel = PublicationMetricsViewModel(useCase)
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.AccessDenied, viewModel.uiState.value)
    }

    @Test
    fun missingSessionRemainsDistinguishableFromANetworkFailure() {
        coEvery { useCase() } returns Result.failure(AdminValidationException(AdminError.SessionRequired))

        val viewModel = PublicationMetricsViewModel(useCase)
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.Error(AdminError.SessionRequired), viewModel.uiState.value)
    }

    @Test
    fun wrappedNetworkFailureAllowsRetry() {
        coEvery { useCase() } returns Result.failure(IllegalStateException("query failed", IOException("offline")))

        val viewModel = PublicationMetricsViewModel(useCase)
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

        val viewModel = PublicationMetricsViewModel(useCase)
        viewModel.loadMetrics()

        assertEquals(PublicationMetricsUiState.Error(AdminError.ServerError), viewModel.uiState.value)
    }

    @Test
    fun ignoresOverlappingLoadsAndCanRefreshAfterSuccess() {
        val pending = CompletableDeferred<Result<PublicationMetrics>>()
        coEvery { useCase() } coAnswers { pending.await() }
        val viewModel = PublicationMetricsViewModel(useCase)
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
        val viewModel = PublicationMetricsViewModel(useCase)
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
    fun leavingClearsPreviouslyLoadedTotals() {
        coEvery { useCase() } returns Result.success(metrics)
        val viewModel = PublicationMetricsViewModel(useCase)
        viewModel.loadMetrics()

        viewModel.clearMetrics()

        assertEquals(PublicationMetricsUiState.Loading, viewModel.uiState.value)
    }
}
