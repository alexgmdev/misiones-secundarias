package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.repository.ArrivalConfirmationRepository
import com.groovycow.misionessecundarias.domain.repository.PendingArrivalConfirmation
import com.groovycow.misionessecundarias.domain.usecase.ConfirmArrivalUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPendingArrivalConfirmationsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ArrivalConfirmationViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<ArrivalConfirmationRepository>()
    private val viewModel =
        ArrivalConfirmationViewModel(
            GetPendingArrivalConfirmationsUseCase(repository),
            ConfirmArrivalUseCase(repository),
        )
    private val request = PendingArrivalConfirmation("application-b", "Ana")

    @Test
    fun refreshShowsNewArrivalAfterAnEmptyResponse() =
        runTest {
            coEvery { repository.getPendingConfirmations("mission") } returnsMany listOf(emptyList(), listOf(request))

            viewModel.refresh("mission")
            assertTrue(viewModel.uiState.value.pending.isEmpty())

            viewModel.refresh("mission")
            assertEquals(listOf(request), viewModel.uiState.value.pending)
            assertFalse(viewModel.uiState.value.isLoading)
        }

    @Test
    fun failedRefreshClearsErrorOnNextSuccess() =
        runTest {
            coEvery { repository.getPendingConfirmations("mission") } throws IOException()
            viewModel.refresh("mission")
            assertTrue(viewModel.uiState.value.hasLoadError)

            coEvery { repository.getPendingConfirmations("mission") } returns listOf(request)
            viewModel.refresh("mission")

            assertFalse(viewModel.uiState.value.hasLoadError)
            assertEquals(listOf(request), viewModel.uiState.value.pending)
        }

    @Test
    fun successfulConfirmationRemovesOnlyTheConfirmedArrival() =
        runTest {
            val other = PendingArrivalConfirmation("application-c", "Luis")
            coEvery { repository.getPendingConfirmations("mission") } returns listOf(request, other)
            coEvery { repository.confirmArrival("mission", request.applicationId) } returns true
            viewModel.refresh("mission")

            viewModel.confirm("mission", request.applicationId)

            assertEquals(listOf(other), viewModel.uiState.value.pending)
            assertEquals("Ana", viewModel.uiState.value.confirmedParticipant)
            assertNull(viewModel.uiState.value.confirmingId)
        }

    @Test
    fun serverRejectionDoesNotMarkArrivalConfirmed() =
        runTest {
            coEvery { repository.getPendingConfirmations("mission") } returns listOf(request)
            coEvery { repository.confirmArrival("mission", request.applicationId) } returns false
            viewModel.refresh("mission")

            viewModel.confirm("mission", request.applicationId)

            assertEquals(listOf(request), viewModel.uiState.value.pending)
            assertNotNull(viewModel.uiState.value.confirmationError)
            assertNull(viewModel.uiState.value.confirmedParticipant)
        }

    @Test
    fun confirmationCanBeRetriedAfterNetworkFailure() =
        runTest {
            coEvery { repository.getPendingConfirmations("mission") } returns listOf(request)
            coEvery { repository.confirmArrival("mission", request.applicationId) } throws IOException()
            viewModel.refresh("mission")
            viewModel.confirm("mission", request.applicationId)
            assertNotNull(viewModel.uiState.value.confirmationError)

            coEvery { repository.confirmArrival("mission", request.applicationId) } returns true
            viewModel.confirm("mission", request.applicationId)

            assertNull(viewModel.uiState.value.confirmationError)
            assertTrue(viewModel.uiState.value.pending.isEmpty())
        }

    @Test
    fun duplicateClickDuringConfirmationSendsOnlyOneRequest() =
        runTest {
            val response = CompletableDeferred<Boolean>()
            coEvery { repository.getPendingConfirmations("mission") } returns listOf(request)
            coEvery { repository.confirmArrival("mission", request.applicationId) } coAnswers { response.await() }
            viewModel.refresh("mission")

            viewModel.confirm("mission", request.applicationId)
            viewModel.confirm("mission", request.applicationId)

            assertEquals(request.applicationId, viewModel.uiState.value.confirmingId)
            coVerify(exactly = 1) { repository.confirmArrival("mission", request.applicationId) }
            response.complete(true)
        }

    @Test
    fun changingMissionClearsPreviousRequests() =
        runTest {
            coEvery { repository.getPendingConfirmations("first") } returns listOf(request)
            coEvery { repository.getPendingConfirmations("second") } returns emptyList()
            viewModel.refresh("first")
            viewModel.refresh("second")

            viewModel.confirm("first", request.applicationId)

            assertEquals("second", viewModel.uiState.value.missionId)
            assertTrue(viewModel.uiState.value.pending.isEmpty())
            coVerify(exactly = 0) { repository.confirmArrival(any(), any()) }
        }

    @Test
    fun reopeningSameMissionDiscardsStaleArrivalsBeforeLoading() =
        runTest {
            coEvery { repository.getPendingConfirmations("mission") } returns listOf(request)
            viewModel.refresh("mission")
            coEvery { repository.getPendingConfirmations("mission") } coAnswers {
                assertTrue(viewModel.uiState.value.pending.isEmpty())
                emptyList()
            }

            viewModel.refresh("mission", reset = true)

            assertTrue(viewModel.uiState.value.pending.isEmpty())
        }

    @Test
    fun refreshClearsErrorWhenFailedArrivalIsNoLongerPending() =
        runTest {
            val other = PendingArrivalConfirmation("application-c", "Luis")
            coEvery { repository.getPendingConfirmations("mission") } returns listOf(request, other)
            coEvery { repository.confirmArrival("mission", request.applicationId) } throws IOException()
            viewModel.refresh("mission")
            viewModel.confirm("mission", request.applicationId)
            assertEquals(request.applicationId, viewModel.uiState.value.failedApplicationId)

            coEvery { repository.getPendingConfirmations("mission") } returns listOf(other)
            viewModel.refresh("mission")

            assertEquals(listOf(other), viewModel.uiState.value.pending)
            assertNull(viewModel.uiState.value.confirmationError)
            assertNull(viewModel.uiState.value.failedApplicationId)
        }
}
