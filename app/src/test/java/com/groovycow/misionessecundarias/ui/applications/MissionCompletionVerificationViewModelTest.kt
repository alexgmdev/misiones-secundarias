package com.groovycow.misionessecundarias.ui.applications

import com.groovycow.misionessecundarias.domain.repository.MissionCompletionVerificationRepository
import com.groovycow.misionessecundarias.domain.usecase.VerifyMissionCompletionUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class MissionCompletionVerificationViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<MissionCompletionVerificationRepository>()
    private val viewModel = MissionCompletionVerificationViewModel(VerifyMissionCompletionUseCase(repository))

    @Test
    fun submitsTheSelectedMissionAndClearsCodeOnSuccess() {
        coEvery { repository.verifyParticipation("mission", "CALI-TEST") } returns true
        viewModel.open("mission")
        viewModel.changeCode(" CALI-TEST ")

        viewModel.submit()

        assertTrue(viewModel.uiState.value.isVerified)
        assertEquals("", viewModel.uiState.value.code)
        assertFalse(viewModel.uiState.value.isSubmitting)
        coVerify(exactly = 1) { repository.verifyParticipation("mission", "CALI-TEST") }
    }

    @Test
    fun rejectionAllowsCorrection() {
        coEvery { repository.verifyParticipation("mission", "wrong") } returns false
        viewModel.open("mission")
        viewModel.changeCode("wrong")

        viewModel.submit()

        assertEquals(VerificationError.REJECTED, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isVerified)
        viewModel.changeCode("next")
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun networkErrorKeepsCodeForRetry() {
        coEvery { repository.verifyParticipation("mission", "CALI-TEST") } throws IOException()
        viewModel.open("mission")
        viewModel.changeCode("CALI-TEST")

        viewModel.submit()

        assertEquals(VerificationError.REQUEST_FAILED, viewModel.uiState.value.error)
        assertEquals("CALI-TEST", viewModel.uiState.value.code)
        coEvery { repository.verifyParticipation("mission", "CALI-TEST") } returns true
        viewModel.submit()
        assertTrue(viewModel.uiState.value.isVerified)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun duplicateSubmitSendsOneRequest() {
        val response = CompletableDeferred<Boolean>()
        coEvery { repository.verifyParticipation("mission", "CALI-TEST") } coAnswers { response.await() }
        viewModel.open("mission")
        viewModel.changeCode("CALI-TEST")

        viewModel.submit()
        viewModel.submit()

        assertTrue(viewModel.uiState.value.isSubmitting)
        coVerify(exactly = 1) { repository.verifyParticipation("mission", "CALI-TEST") }
        response.complete(true)
    }

    @Test
    fun blankCodeDoesNotCallRepository() {
        viewModel.open("mission")
        viewModel.changeCode(" ")

        viewModel.submit()

        coVerify(exactly = 0) { repository.verifyParticipation(any(), any()) }
    }

    @Test
    fun openingAnotherMissionClearsPreviousResult() {
        coEvery { repository.verifyParticipation("first", "CALI-TEST") } returns true
        viewModel.open("first")
        viewModel.changeCode("CALI-TEST")
        viewModel.submit()
        viewModel.dismiss()

        viewModel.open("second")

        assertEquals("second", viewModel.uiState.value.missionId)
        assertFalse(viewModel.uiState.value.isVerified)
        assertEquals("", viewModel.uiState.value.code)
    }

    @Test
    fun leavingScreenCancelsTheRequestAndClearsTheCode() {
        val response = CompletableDeferred<Boolean>()
        coEvery { repository.verifyParticipation("mission", "CALI-TEST") } coAnswers { response.await() }
        viewModel.open("mission")
        viewModel.changeCode("CALI-TEST")
        viewModel.submit()

        viewModel.clear()
        response.complete(true)

        assertEquals(MissionCompletionVerificationUiState(), viewModel.uiState.value)
    }
}
