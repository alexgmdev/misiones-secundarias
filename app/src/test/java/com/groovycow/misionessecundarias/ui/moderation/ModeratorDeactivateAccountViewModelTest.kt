package com.groovycow.misionessecundarias.ui.moderation

import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import com.groovycow.misionessecundarias.domain.usecase.ModeratorDeactivateUserUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ModeratorDeactivateAccountViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<ModerationRepository>()
    private val viewModel = ModeratorDeactivateAccountViewModel("report-1", ModeratorDeactivateUserUseCase(repository))

    @Test
    fun emptyReasonShowsTheRequiredMessageWithoutCallingTheBackend() {
        viewModel.deactivate("  ")

        assertEquals("El motivo es obligatorio", viewModel.uiState.value.message)
        assertTrue(viewModel.uiState.value.hasError)
        coVerify(exactly = 0) { repository.deactivateReportedUser(any(), any()) }
    }

    @Test
    fun successShowsAccountDeactivated() {
        coEvery { repository.deactivateReportedUser("report-1", "Acoso reiterado") } returns true

        viewModel.deactivate("Acoso reiterado")

        assertTrue(viewModel.uiState.value.isDeactivated)
        assertEquals("Cuenta desactivada", viewModel.uiState.value.message)
        assertFalse(viewModel.uiState.value.hasError)
    }

    @Test
    fun nonModeratorMessageIsPropagated() {
        coEvery { repository.deactivateReportedUser(any(), any()) } throws IllegalStateException("Solo moderación puede desactivar cuentas")

        viewModel.deactivate("motivo")

        assertEquals("Solo moderación puede desactivar cuentas", viewModel.uiState.value.message)
        assertTrue(viewModel.uiState.value.hasError)
        assertFalse(viewModel.uiState.value.isDeactivated)
    }

    @Test
    fun networkFailureShowsNoConnection() {
        coEvery { repository.deactivateReportedUser(any(), any()) } throws IOException("sin red")

        viewModel.deactivate("motivo")

        assertEquals("Sin conexión. Intenta de nuevo", viewModel.uiState.value.message)
    }

    @Test
    fun unexpectedFailureShowsTheGenericMessage() {
        coEvery { repository.deactivateReportedUser(any(), any()) } throws RuntimeException("boom")

        viewModel.deactivate("motivo")

        assertEquals("No fue posible desactivar la cuenta. Intenta de nuevo.", viewModel.uiState.value.message)
    }

    @Test
    fun secondTapWhileLoadingIsIgnoredAndRepeatAfterSuccessToo() {
        val gate = CompletableDeferred<Boolean>()
        coEvery { repository.deactivateReportedUser(any(), any()) } coAnswers { gate.await() }

        viewModel.deactivate("motivo")
        viewModel.deactivate("motivo")
        gate.complete(true)
        viewModel.deactivate("motivo")

        coVerify(exactly = 1) { repository.deactivateReportedUser(any(), any()) }
    }
}
