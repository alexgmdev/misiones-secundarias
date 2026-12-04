package com.groovycow.misionessecundarias.ui.safety

import com.groovycow.misionessecundarias.domain.model.PanicAlertResult
import com.groovycow.misionessecundarias.domain.usecase.SendPanicAlertUseCase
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

class PanicViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sendPanicAlert = mockk<SendPanicAlertUseCase>()

    private fun viewModel() = PanicViewModel(sendPanicAlert)

    @Test
    fun requestShowsConfirmationDialog() {
        val vm = viewModel()

        vm.request("m-1")

        assertTrue(vm.uiState.value.showConfirm)
        assertEquals("¿Enviar alerta de emergencia?", PANIC_CONFIRM_TITLE)
    }

    @Test
    fun dismissDoesNotSend() {
        val vm = viewModel()
        vm.request("m-1")

        vm.dismiss()

        assertFalse(vm.uiState.value.showConfirm)
        coVerify(exactly = 0) { sendPanicAlert(any()) }
    }

    @Test
    fun confirmSendsOnceAndShowsSuccess() {
        coEvery { sendPanicAlert("m-1") } returns Result.success(PanicAlertResult(true))
        val vm = viewModel()
        vm.request("m-1")

        vm.confirm()
        vm.confirm()

        val state = vm.uiState.value
        assertEquals("Alerta enviada. Moderación fue notificada.", state.message)
        assertFalse(state.isError)
        assertFalse(state.showConfirm)
        assertFalse(state.isSending)
        coVerify(exactly = 1) { sendPanicAlert("m-1") }
    }

    @Test
    fun confirmIgnoredWhileSending() {
        val gate = CompletableDeferred<Result<PanicAlertResult>>()
        coEvery { sendPanicAlert("m-1") } coAnswers { gate.await() }
        val vm = viewModel()
        vm.request("m-1")

        vm.confirm()
        assertTrue(vm.uiState.value.isSending)
        vm.confirm()

        coVerify(exactly = 1) { sendPanicAlert("m-1") }
        gate.complete(Result.success(PanicAlertResult(false)))
    }

    @Test
    fun networkFailureShowsErrorWithRetry() {
        coEvery { sendPanicAlert("m-1") } returns Result.failure(IOException("sin red"))
        val vm = viewModel()
        vm.request("m-1")

        vm.confirm()

        val state = vm.uiState.value
        assertEquals("No se pudo enviar la alerta", state.message)
        assertTrue(state.isError)
        assertTrue(state.canRetry)
    }

    @Test
    fun retryResendsWithoutReconfirming() {
        coEvery { sendPanicAlert("m-1") } returnsMany
            listOf(Result.failure(IOException("sin red")), Result.success(PanicAlertResult(true)))
        val vm = viewModel()
        vm.request("m-1")
        vm.confirm()

        vm.retry()

        val state = vm.uiState.value
        assertEquals("Alerta enviada. Moderación fue notificada.", state.message)
        assertFalse(state.isError)
        assertFalse(state.canRetry)
        assertFalse(state.showConfirm)
        coVerify(exactly = 2) { sendPanicAlert("m-1") }
    }

    @Test
    fun businessErrorShowsServerMessageWithoutRetry() {
        coEvery { sendPanicAlert("m-1") } returns Result.failure(IllegalStateException("La misión no está en progreso"))
        val vm = viewModel()
        vm.request("m-1")

        vm.confirm()

        val state = vm.uiState.value
        assertEquals("La misión no está en progreso", state.message)
        assertTrue(state.isError)
        assertFalse(state.canRetry)
    }

    @Test
    fun dismissMessageClearsFeedback() {
        coEvery { sendPanicAlert("m-1") } returns Result.success(PanicAlertResult(false))
        val vm = viewModel()
        vm.request("m-1")
        vm.confirm()

        vm.dismissMessage()

        assertNull(vm.uiState.value.message)
    }
}
