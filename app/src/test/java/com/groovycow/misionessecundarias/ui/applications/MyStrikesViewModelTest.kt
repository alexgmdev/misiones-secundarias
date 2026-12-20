package com.groovycow.misionessecundarias.ui.applications

import com.groovycow.misionessecundarias.domain.model.MissionStrikeAppeal
import com.groovycow.misionessecundarias.domain.model.OwnMissionStrike
import com.groovycow.misionessecundarias.domain.repository.MissionStrikeRepository
import com.groovycow.misionessecundarias.domain.usecase.GetOwnMissionStrikesUseCase
import com.groovycow.misionessecundarias.domain.usecase.SubmitMissionStrikeAppealUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class MyStrikesViewModelTest {
    private val repository = mockk<MissionStrikeRepository>()
    private val viewModel =
        MyStrikesViewModel(GetOwnMissionStrikesUseCase(repository), SubmitMissionStrikeAppealUseCase(repository))
    private val strike = OwnMissionStrike("strike", "Misión de prueba", "Llegada posterior", "2026-11-29T20:00:00Z")
    private val appeal = MissionStrikeAppeal("Motivo original", "2026-11-29T21:00:00Z")

    @Test
    fun loadsOwnStrikesAndExistingAppeal() =
        runTest {
            coEvery { repository.getOwnStrikes() } returns listOf(strike.copy(appeal = appeal))

            viewModel.load()

            assertEquals(appeal, viewModel.uiState.value.strikes.single().appeal)
        }

    @Test
    fun successfulSubmissionShowsTheStoredAppealAndLeavesTheStrikeIntact() =
        runTest {
            coEvery { repository.getOwnStrikes() } returnsMany listOf(listOf(strike), listOf(strike.copy(appeal = appeal)))
            coEvery { repository.submitAppeal(strike.id, "Reintento") } returns true
            viewModel.load()

            assertTrue(viewModel.submit(strike.id, " Reintento "))

            assertEquals(strike.copy(appeal = appeal), viewModel.uiState.value.strikes.single())
            assertFalse(viewModel.submit(strike.id, "Otro motivo"))
            coVerify(exactly = 1) { repository.submitAppeal(any(), any()) }
        }

    @Test
    fun rejectsBlankJustificationAndAnUnknownStrikeBeforeSending() =
        runTest {
            coEvery { repository.getOwnStrikes() } returns listOf(strike)
            viewModel.load()

            assertFalse(viewModel.submit(strike.id, " \t"))
            assertFalse(viewModel.submit("another-strike", "Motivo"))
            coVerify(exactly = 0) { repository.submitAppeal(any(), any()) }
        }

    @Test
    fun rejectionKeepsTheOriginalStrikeAndAllowsRetry() =
        runTest {
            coEvery { repository.getOwnStrikes() } returns listOf(strike)
            coEvery { repository.submitAppeal(strike.id, "Motivo") } returns false
            viewModel.load()

            assertFalse(viewModel.submit(strike.id, "Motivo"))

            assertNotNull(viewModel.uiState.value.submissionError)
            assertNull(viewModel.uiState.value.submittingStrikeId)
            assertEquals(strike, viewModel.uiState.value.strikes.single())
        }

    @Test
    fun failedNetworkRequestCanBeRetried() =
        runTest {
            coEvery { repository.getOwnStrikes() } returns listOf(strike)
            coEvery { repository.submitAppeal(strike.id, "Motivo") } throws IOException()
            viewModel.load()

            assertFalse(viewModel.submit(strike.id, "Motivo"))
            assertNotNull(viewModel.uiState.value.submissionError)

            coEvery { repository.submitAppeal(strike.id, "Motivo") } returns true
            assertTrue(viewModel.submit(strike.id, "Motivo"))
            assertNull(viewModel.uiState.value.submissionError)
        }

    @Test
    fun blocksTwoRequestsForTheSameStrikeWhileOneIsInProgress() =
        runTest {
            val response = CompletableDeferred<Boolean>()
            coEvery { repository.getOwnStrikes() } returns listOf(strike)
            coEvery { repository.submitAppeal(strike.id, "Motivo") } coAnswers { response.await() }
            viewModel.load()

            val first =
                async(start = CoroutineStart.UNDISPATCHED) {
                    viewModel.submit(strike.id, "Motivo")
                }
            assertFalse(viewModel.submit(strike.id, "Motivo"))
            response.complete(true)

            assertTrue(first.await())
            coVerify(exactly = 1) { repository.submitAppeal(any(), any()) }
        }

    @Test
    fun aRefreshFailureAfterSuccessDoesNotInventTextOrAllowAnotherSubmission() =
        runTest {
            coEvery { repository.getOwnStrikes() } returns listOf(strike)
            coEvery { repository.submitAppeal(strike.id, "Motivo") } returns true
            viewModel.load()
            coEvery { repository.getOwnStrikes() } throws IOException()

            assertTrue(viewModel.submit(strike.id, "Motivo"))

            assertTrue(viewModel.uiState.value.hasLoadError)
            assertTrue(strike.id in viewModel.uiState.value.confirmedStrikeIds)
            assertNull(viewModel.uiState.value.strikes.single().appeal)
            assertFalse(viewModel.submit(strike.id, "Otro texto"))
        }
}
