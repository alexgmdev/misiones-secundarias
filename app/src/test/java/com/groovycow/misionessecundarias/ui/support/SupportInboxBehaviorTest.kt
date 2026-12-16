package com.groovycow.misionessecundarias.ui.support

import com.groovycow.misionessecundarias.domain.repository.SupportTicketRepository
import com.groovycow.misionessecundarias.domain.usecase.SubmitSupportTicketUseCase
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

class SupportInboxBehaviorTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = mockk<SupportTicketRepository>()
    private val submit = SubmitSupportTicketUseCase(repo)
    private val vm = SupportInboxViewModel(submit)

    @Test
    fun submissionTrimsFieldsAndPreventsDuplicatesUntilReset() {
        val gate = CompletableDeferred<Result<String>>()
        coEvery { repo.submitTicket("Queja", "Asunto", "Mensaje válido") } coAnswers { gate.await() }
        vm.updateCategory("Queja")
        vm.updateSubject(" Asunto ")
        vm.updateMessage(" Mensaje válido ")
        vm.submit()
        vm.submit()
        assertTrue(vm.uiState.value.isSubmitting)
        gate.complete(Result.success("R1"))
        vm.submit()
        assertEquals("R1", vm.uiState.value.radicado)
        assertFalse(vm.uiState.value.isSubmitting)
        coVerify(exactly = 1) { repo.submitTicket(any(), any(), any()) }
        vm.newTicket()
        assertEquals(SupportInboxUiState(), vm.uiState.value)
    }

    @Test
    fun invalidInputsAreRejectedBeforeSending() {
        runTest {
            assertTrue(submit("Otro", "Asunto", "Mensaje válido").exceptionOrNull() is IllegalArgumentException)
            listOf("a".repeat(4), "a".repeat(121)).forEach {
                assertTrue(submit("Consulta", it, "Mensaje válido").isFailure)
            }
            listOf("a".repeat(9), "a".repeat(2001)).forEach {
                assertTrue(submit("Consulta", "Asunto", it).isFailure)
            }
            coVerify(exactly = 0) { repo.submitTicket(any(), any(), any()) }
        }
    }

    @Test
    fun inputLimitsAndFailedSubmissionKeepDraft() {
        vm.submit()
        assertNotNull(vm.uiState.value.error)
        vm.updateSubject("a".repeat(121))
        vm.updateMessage("b".repeat(2001))
        assertNull(vm.uiState.value.error)
        coEvery { repo.submitTicket(any(), any(), any()) } returns Result.failure(IOException())
        vm.submit()
        assertEquals("No fue posible enviar la solicitud.", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isSubmitting)
        assertEquals(120, vm.uiState.value.subject.length)
        assertEquals(2000, vm.uiState.value.message.length)
    }
}
