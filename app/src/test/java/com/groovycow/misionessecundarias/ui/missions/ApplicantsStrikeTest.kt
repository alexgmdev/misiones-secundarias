package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.model.MissionStrikeCandidate
import com.groovycow.misionessecundarias.domain.repository.MissionStrikeRepository
import com.groovycow.misionessecundarias.domain.usecase.AssignMissionLatenessStrikeUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionStrikeCandidatesUseCase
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

class ApplicantsStrikeTest {
    private val repository = mockk<MissionStrikeRepository>()
    private val viewModel =
        ApplicantsViewModel(
            mockk(),
            mockk(),
            GetMissionStrikeCandidatesUseCase(repository),
            AssignMissionLatenessStrikeUseCase(repository),
        )
    private val eligible = MissionStrikeCandidate("application", eligible = true)

    @Test
    fun successfulAssignmentDisablesAnotherStrike() =
        runTest {
            coEvery { repository.getCandidates("mission") } returns listOf(eligible)
            coEvery { repository.assignStrike("mission", "application", "Llegó tarde") } returns "strike"
            viewModel.loadStrikeCandidates("mission")

            assertTrue(viewModel.assignStrike("mission", "application", " Llegó tarde "))
            assertFalse(viewModel.assignStrike("mission", "application", "Otro motivo"))

            val saved = viewModel.strikeState.value.candidates.getValue("application")
            assertEquals("strike", saved.strikeId)
            assertFalse(saved.eligible)
            coVerify(exactly = 1) { repository.assignStrike(any(), any(), any()) }
        }

    @Test
    fun blocksBlankReasonsIneligibleCandidatesAndOtherMissions() =
        runTest {
            val unavailable = MissionStrikeCandidate("no-arrival", eligible = false)
            coEvery { repository.getCandidates("mission") } returns listOf(eligible, unavailable)
            viewModel.loadStrikeCandidates("mission")

            assertFalse(viewModel.assignStrike("mission", "application", " \t"))
            assertFalse(viewModel.assignStrike("mission", "no-arrival", "Motivo"))
            assertFalse(viewModel.assignStrike("different", "application", "Motivo"))
            coVerify(exactly = 0) { repository.assignStrike(any(), any(), any()) }
        }

    @Test
    fun rejectedAssignmentDoesNotShowAGuardedStrike() =
        runTest {
            coEvery { repository.getCandidates("mission") } returns listOf(eligible)
            coEvery { repository.assignStrike("mission", "application", "Motivo") } returns null
            viewModel.loadStrikeCandidates("mission")

            assertFalse(viewModel.assignStrike("mission", "application", "Motivo"))
            assertNull(viewModel.strikeState.value.candidates.getValue("application").strikeId)
            assertNotNull(viewModel.strikeState.value.assignmentError)
            assertNull(viewModel.strikeState.value.assigningApplicationId)
        }

    @Test
    fun networkFailureCanBeRetried() =
        runTest {
            coEvery { repository.getCandidates("mission") } returns listOf(eligible)
            coEvery { repository.assignStrike("mission", "application", "Motivo") } throws IOException()
            viewModel.loadStrikeCandidates("mission")

            assertFalse(viewModel.assignStrike("mission", "application", "Motivo"))
            assertNotNull(viewModel.strikeState.value.assignmentError)

            coEvery { repository.assignStrike("mission", "application", "Motivo") } returns "strike"
            assertTrue(viewModel.assignStrike("mission", "application", "Motivo"))
            assertNull(viewModel.strikeState.value.assignmentError)
        }

    @Test
    fun duplicateSubmissionWhileWaitingSendsOneRequest() =
        runTest {
            val response = CompletableDeferred<String?>()
            coEvery { repository.getCandidates("mission") } returns listOf(eligible)
            coEvery { repository.assignStrike("mission", "application", "Motivo") } coAnswers { response.await() }
            viewModel.loadStrikeCandidates("mission")

            val assignment =
                async(start = CoroutineStart.UNDISPATCHED) {
                    viewModel.assignStrike("mission", "application", "Motivo")
                }
            assertEquals("application", viewModel.strikeState.value.assigningApplicationId)
            assertFalse(viewModel.assignStrike("mission", "application", "Motivo"))

            response.complete("strike")
            assertTrue(assignment.await())
            coVerify(exactly = 1) { repository.assignStrike(any(), any(), any()) }
        }

    @Test
    fun reloadingShowsAnExistingStrikeAndClearsTheLoadError() =
        runTest {
            coEvery { repository.getCandidates("mission") } throws IOException()
            viewModel.loadStrikeCandidates("mission")
            assertTrue(viewModel.strikeState.value.hasLoadError)

            val recorded = eligible.copy(strikeId = "strike", eligible = false)
            coEvery { repository.getCandidates("mission") } returns listOf(recorded)
            viewModel.loadStrikeCandidates("mission")

            assertFalse(viewModel.strikeState.value.hasLoadError)
            assertEquals(recorded, viewModel.strikeState.value.candidates["application"])
        }
}
